package krawler;

import java.util.Random;
import org.teavm.jso.JSBody;
import org.teavm.jso.browser.Window;
import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.events.Event;
import org.teavm.jso.dom.events.KeyboardEvent;
import org.teavm.jso.dom.events.MouseEvent;
import org.teavm.jso.dom.html.HTMLCanvasElement;
import org.teavm.jso.dom.html.HTMLDocument;
import org.teavm.jso.dom.html.HTMLElement;

/** Browser entry point: keyboard and gamepad, scaling, sound, saving and the fixed-step game loop. */
public final class Main {
    private static final double STEP = FrameClock.STEP;

    private static final Game game = new Game(new Random());
    private static final Input input = new Input();
    private static final Audio audio = new Audio();
    /** Where the bindings and the settings are kept in the browser. */
    private static final String CONTROLS = "kitty-krawler.controls", SETTINGS = "kitty-krawler.settings";
    /** Keys held now, by KeyboardEvent code. */
    private static final java.util.Set<String> heldKeys = new java.util.HashSet<>();
    /** The gamepad buttons held last frame, and those to ignore until they are let go. */
    private static int lastPad, padIgnored;
    private static int savedVersion, savedSettings;
    private static final FrameClock clock = new FrameClock();
    /** Seconds since the last frame drawn. */
    private static double sinceDraw;
    private static final java.util.List<Sfx> sounds = new java.util.ArrayList<>();
    private static HTMLCanvasElement canvas;
    private static Renderer renderer;
    private static Bot bot;
    private static double lastFrame = -1;
    private static int frames;

    public static void main(String[] args) {
        HTMLDocument document = HTMLDocument.current();
        canvas = (HTMLCanvasElement) document.getElementById("game");
        canvas.setWidth(Renderer.W);
        canvas.setHeight(Renderer.H);
        renderer = new Renderer(opaqueContext(canvas));
        String seed = param("seed");
        if (seed != null) {
            game.requestedSeed = Run.parseSeed(seed);
        }
        String stage = param("stage");
        if (stage != null) {
            try {
                game.requestedStage = Integer.parseInt(stage) - 1;
            } catch (NumberFormatException e) {
                // Start at the top.
            }
        }
        String items = param("items");
        if (items != null) {
            try {
                game.requestedItems = Integer.parseInt(items);
            } catch (NumberFormatException e) {
                // No gifts.
            }
        }
        String botCat = param("bot");
        if (botCat != null) {
            bot = new Bot(botCat.equalsIgnoreCase("claude") ? CatType.CLAUDE : CatType.PUMA);
        }
        game.bindings = Bindings.parse(loadSetting(CONTROLS));
        savedVersion = game.bindings.version;
        game.settings = Settings.parse(loadSetting(SETTINGS));
        savedSettings = game.settings.version;
        resize();

        Window window = Window.current();
        window.addEventListener("resize", (Event e) -> resize());
        window.addEventListener("keydown", (KeyboardEvent e) -> key(e, true));
        window.addEventListener("keyup", (KeyboardEvent e) -> key(e, false));
        window.addEventListener("blur", (Event e) -> {
            heldKeys.clear();
            input.releaseAll();
        });
        canvas.addEventListener("mousemove", (MouseEvent e) -> {
            renderer.hud.mouseX = (int) (canvasX(canvas, e.getClientX()));
            renderer.hud.mouseY = (int) (canvasY(canvas, e.getClientY()));
        });
        canvas.addEventListener("mouseleave", (Event e) -> {
            renderer.hud.mouseX = -1;
            renderer.hud.mouseY = -1;
        });
        for (String type : new String[] {"keydown", "pointerdown", "touchend"}) {
            window.addEventListener(type, (Event e) -> audio.unlock());
        }
        Window.requestAnimationFrame(Main::frame);
    }

    /**
     * The canvas's drawing context, opaque: every frame paints all of it, so the browser need not
     * blend it with the page behind.
     */
    @JSBody(params = "c", script = "return c.getContext('2d', {alpha: false});")
    private static native CanvasRenderingContext2D opaqueContext(HTMLCanvasElement c);

    /** A value from the page address, like ?seed=ABC123, or null. */
    @JSBody(params = "name", script = "var v = new URLSearchParams(window.location.search).get(name);"
            + "return v === null ? null : v;")
    private static native String param(String name);

    /** A point on the page, in the canvas's own pixels. */
    @JSBody(params = {"c", "x"}, script = "var r = c.getBoundingClientRect(); return (x - r.left) * c.width / r.width;")
    private static native double canvasX(HTMLCanvasElement c, double x);

    @JSBody(params = {"c", "y"}, script = "var r = c.getBoundingClientRect(); return (y - r.top) * c.height / r.height;")
    private static native double canvasY(HTMLCanvasElement c, double y);

    /**
     * The gamepad buttons held on any connected pad, one bit per button in the standard layout
     * (0 to 16), then the left stick pushed left, right, up and down (bits 17 to 20).
     */
    @JSBody(script = "var pads = navigator.getGamepads ? navigator.getGamepads() : [];"
            + "var m = 0;"
            + "for (var i = 0; i < pads.length; i++) {"
            + "  var p = pads[i]; if (!p) continue;"
            + "  for (var n = 0; n < 17 && n < p.buttons.length; n++) { if (p.buttons[n].pressed) m |= 1 << n; }"
            + "  var ax = p.axes[0] || 0, ay = p.axes[1] || 0;"
            + "  if (ax < -0.4) m |= 1 << 17;"
            + "  if (ax > 0.4) m |= 1 << 18;"
            + "  if (ay < -0.5) m |= 1 << 19;"
            + "  if (ay > 0.5) m |= 1 << 20;"
            + "}"
            + "return m;")
    private static native int gamepad();

    @JSBody(params = "key", script = "try { return window.localStorage.getItem(key); } catch (e) { return null; }")
    private static native String loadSetting(String key);

    @JSBody(params = {"key", "value"}, script = "try { window.localStorage.setItem(key, value); } catch (e) {}")
    private static native void saveSetting(String key, String value);

    /** Publishes a little state for scripted tests of the page. */
    @JSBody(params = "state", script = "document.body.setAttribute('data-state', state);")
    private static native void publish(String state);

    private static void key(KeyboardEvent e, boolean down) {
        if (e.isCtrlKey() || e.isMetaKey() || e.isAltKey()) {
            return;
        }
        String code = e.getCode();
        if (game.screen == Game.Screen.CONTROLS && bot == null) {
            // The controls screen reads keys raw, so it works whatever the bindings are.
            e.preventDefault();
            if (down) {
                game.controlsKey(code, e.isRepeat());
                afterControls();
            } else {
                heldKeys.remove(code);
            }
            return;
        }
        Input.Button b = bindings().button(code);
        if (b == null) {
            return;
        }
        e.preventDefault();
        if (down) {
            // A key still held from the controls screen counts only once it is pressed again.
            if (e.isRepeat() && !heldKeys.contains(code)) {
                return;
            }
            if (!e.isRepeat() && b == Input.Button.MUTE) {
                audio.toggleMute();
            }
            heldKeys.add(code);
        } else {
            heldKeys.remove(code);
        }
        if (bot == null) {
            input.set(b, keyHeld(b));
        }
    }

    private static Bindings bindings() {
        return game.bindings;
    }

    private static boolean keyHeld(Input.Button b) {
        for (String k : bindings().keys(b)) {
            if (heldKeys.contains(k)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the gamepads hold an action's button (or, for moving, push the stick that way). */
    private static boolean padHeld(Input.Button b, int pad) {
        int bound = bindings().pad(b);
        if (bound != Bindings.NONE && (pad & (1 << bound)) != 0) {
            return true;
        }
        int stick = switch (b) {
            case LEFT -> ControlsMenu.STICK_LEFT;
            case RIGHT -> ControlsMenu.STICK_RIGHT;
            case UP -> ControlsMenu.STICK_UP;
            case DOWN -> ControlsMenu.STICK_DOWN;
            default -> -1;
        };
        return stick >= 0 && (pad & (1 << stick)) != 0;
    }

    /**
     * After the controls screen has had a key or button: saves changed bindings, and when the
     * screen has closed, forgets what is held, so the key that closed it does not act in the game.
     */
    private static void afterControls() {
        if (bindings().version != savedVersion) {
            saveSetting(CONTROLS, bindings().serialize());
            savedVersion = bindings().version;
        }
        if (game.screen != Game.Screen.CONTROLS) {
            heldKeys.clear();
            padIgnored = lastPad;
            input.releaseAll();
        }
    }

    /** Scales the picture up by whole pixels when that fills most of the window. */
    private static void resize() {
        Window window = Window.current();
        double ratio = window.getDevicePixelRatio();
        HTMLElement body = HTMLDocument.current().getBody();
        double width = body.getClientWidth() * ratio, height = body.getClientHeight() * ratio;
        double fit = Math.min(width / Renderer.W, height / Renderer.H);
        double scale = Math.floor(fit) >= fit * 0.9 && fit >= 1 ? Math.floor(fit) : fit;
        canvas.getStyle().setProperty("width", Renderer.W * scale / ratio + "px");
        canvas.getStyle().setProperty("height", Renderer.H * scale / ratio + "px");
    }

    private static void frame(double timestamp) {
        boolean first = lastFrame < 0;
        double elapsed = first ? 0 : Math.max(0, (timestamp - lastFrame) / 1000);
        lastFrame = timestamp;
        int raw = gamepad();
        int fresh = raw & ~lastPad;
        lastPad = raw;
        padIgnored &= raw;
        int pad = raw & ~padIgnored;
        if (raw != 0) {
            audio.unlock();
        }
        if (game.screen == Game.Screen.CONTROLS && bot == null) {
            input.releaseAll();
            for (int n = 0; n <= ControlsMenu.STICK_DOWN && game.screen == Game.Screen.CONTROLS; n++) {
                if ((fresh & (1 << n)) != 0) {
                    game.controlsPad(n);
                    afterControls();
                }
            }
        } else {
            int mute = bindings().pad(Input.Button.MUTE);
            if (mute != Bindings.NONE && (fresh & pad & (1 << mute)) != 0) {
                audio.toggleMute();
            }
            if (bot == null) {
                for (Input.Button b : Input.Button.values()) {
                    input.set(b, keyHeld(b) || padHeld(b, pad));
                }
            }
        }
        int steps = clock.steps(elapsed);
        for (int i = 0; i < steps; i++) {
            Input in = bot != null ? bot.step(game, STEP) : input;
            game.step(in, STEP);
            in.endStep();
        }
        game.drainSounds(sounds);
        for (Sfx s : sounds) {
            audio.play(s);
        }
        sounds.clear();
        // Nothing has moved without a step, so a screen faster than 60 frames a second draws
        // only the frames that differ.
        sinceDraw += elapsed;
        boolean draw = steps > 0 || first;
        if (draw) {
            renderer.fps = clock.fps;
            renderer.draw(game, Math.min(sinceDraw, 0.1));
            sinceDraw = 0;
        }
        clock.frame(elapsed, draw, game.screen == Game.Screen.PLAY && !game.paused && bot == null);
        if (clock.fallingBehind() && game.settings.fallBehind()) {
            renderer.hud.notice("RUNNING SLOW, SO QUALITY IS NOW FAST (SEE SETTINGS)");
        }
        if (game.settings.version != savedSettings) {
            saveSetting(SETTINGS, game.settings.serialize());
            savedSettings = game.settings.version;
        }
        if (++frames % 10 == 0) {
            publish(state());
        }
        Window.requestAnimationFrame(Main::frame);
    }

    private static String state() {
        StringBuilder s = new StringBuilder("{\"screen\":\"").append(game.screen.name()).append('"')
                .append(",\"fps\":").append((int) Math.round(clock.fps))
                .append(",\"fast\":").append(game.settings.fast)
                .append(",\"brightness\":").append(game.settings.brightness);
        if (game.run != null) {
            Run run = game.run;
            s.append(",\"cat\":\"").append(run.cat.name).append('"')
                    .append(",\"stage\":").append(run.stage)
                    .append(",\"health\":").append((int) Math.ceil(run.health))
                    .append(",\"level\":").append(run.level)
                    .append(",\"items\":").append(run.itemTotal())
                    .append(",\"kills\":").append(run.kills)
                    .append(",\"time\":").append((int) run.time)
                    .append(",\"gold\":").append(run.gold)
                    .append(",\"seed\":\"").append(run.seedText()).append('"');
            if (run.cause != null) {
                s.append(",\"cause\":\"").append(run.cause).append('"');
            }
        }
        if (game.world != null) {
            Player p = game.world.player;
            s.append(",\"x\":").append((int) p.x).append(",\"y\":").append((int) p.y)
                    .append(",\"exitX\":").append(game.world.level.exitX * Tile.SIZE)
                    .append(",\"exitY\":").append(game.world.level.exitY * Tile.SIZE)
                    .append(",\"state\":\"").append(p.state.name()).append('"');
            if (game.world.flap != null) {
                s.append(",\"flap\":\"").append(game.world.flap.state.name()).append('"')
                        .append(",\"charge\":").append((int) (game.world.flap.charge * 100));
            }
            if (game.world.boss != null) {
                s.append(",\"boss\":").append((int) Math.max(0, game.world.boss.hp));
            }
            int chests = 0;
            for (Entity e : game.world.entities) {
                if (e instanceof Things.Chest && ((Things.Chest) e).open) {
                    chests++;
                }
            }
            s.append(",\"opened\":").append(chests);
        }
        return s.append('}').toString();
    }

    private Main() {}
}
