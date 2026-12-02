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

/** Browser entry point: keyboard and gamepad, scaling, sound and the fixed-step game loop. */
public final class Main {
    private static final double STEP = 1.0 / 60;

    private static final Game game = new Game(new Random());
    private static final Input input = new Input();
    private static final Audio audio = new Audio();
    private static final boolean[] keys = new boolean[Input.Button.values().length];
    private static final java.util.List<Sfx> sounds = new java.util.ArrayList<>();
    private static HTMLCanvasElement canvas;
    private static Renderer renderer;
    private static Bot bot;
    private static double lastFrame = -1;
    private static double accumulator;
    private static int frames;

    public static void main(String[] args) {
        HTMLDocument document = HTMLDocument.current();
        canvas = (HTMLCanvasElement) document.getElementById("game");
        canvas.setWidth(Renderer.W);
        canvas.setHeight(Renderer.H);
        renderer = new Renderer((CanvasRenderingContext2D) canvas.getContext("2d"));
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
        resize();

        Window window = Window.current();
        window.addEventListener("resize", (Event e) -> resize());
        window.addEventListener("keydown", (KeyboardEvent e) -> key(e, true));
        window.addEventListener("keyup", (KeyboardEvent e) -> key(e, false));
        window.addEventListener("blur", (Event e) -> {
            java.util.Arrays.fill(keys, false);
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

    /** A value from the page address, like ?seed=ABC123, or null. */
    @JSBody(params = "name", script = "var v = new URLSearchParams(window.location.search).get(name);"
            + "return v === null ? null : v;")
    private static native String param(String name);

    /** A point on the page, in the canvas's own pixels. */
    @JSBody(params = {"c", "x"}, script = "var r = c.getBoundingClientRect(); return (x - r.left) * c.width / r.width;")
    private static native double canvasX(HTMLCanvasElement c, double x);

    @JSBody(params = {"c", "y"}, script = "var r = c.getBoundingClientRect(); return (y - r.top) * c.height / r.height;")
    private static native double canvasY(HTMLCanvasElement c, double y);

    /** Which game buttons the connected gamepads hold, one bit per Input.Button. */
    @JSBody(script = "var pads = navigator.getGamepads ? navigator.getGamepads() : [];"
            + "var m = 0;"
            + "for (var i = 0; i < pads.length; i++) {"
            + "  var p = pads[i]; if (!p) continue;"
            + "  var b = function(n) { return p.buttons[n] && p.buttons[n].pressed; };"
            + "  var ax = p.axes[0] || 0, ay = p.axes[1] || 0;"
            + "  if (b(14) || ax < -0.4) m |= 1;"
            + "  if (b(15) || ax > 0.4) m |= 2;"
            + "  if (b(12) || ay < -0.5) m |= 4;"
            + "  if (b(13) || ay > 0.5) m |= 8;"
            + "  if (b(0)) m |= 16;"
            + "  if (b(2)) m |= 32;"
            + "  if (b(1)) m |= 64;"
            + "  if (b(3)) m |= 128;"
            + "  if (b(9)) m |= 256;"
            + "  if (b(8)) m |= 1024;"
            + "}"
            + "return m;")
    private static native int gamepad();

    /** Publishes a little state for scripted tests of the page. */
    @JSBody(params = "state", script = "document.body.setAttribute('data-state', state);")
    private static native void publish(String state);

    private static Input.Button button(String code) {
        return switch (code) {
            case "ArrowLeft", "KeyA" -> Input.Button.LEFT;
            case "ArrowRight", "KeyD" -> Input.Button.RIGHT;
            case "ArrowUp", "KeyW" -> Input.Button.UP;
            case "ArrowDown", "KeyS" -> Input.Button.DOWN;
            case "KeyZ", "KeyK", "Space" -> Input.Button.JUMP;
            case "KeyX", "KeyJ" -> Input.Button.CLAW;
            case "KeyC", "KeyL" -> Input.Button.BOMB;
            case "KeyV", "KeyI" -> Input.Button.ROPE;
            case "Escape", "Enter", "KeyP" -> Input.Button.START;
            case "KeyR" -> Input.Button.RESTART;
            case "KeyT", "Backspace" -> Input.Button.BACK;
            default -> null;
        };
    }

    private static void key(KeyboardEvent e, boolean down) {
        if (e.isCtrlKey() || e.isMetaKey() || e.isAltKey()) {
            return;
        }
        if (down && e.getCode().equals("KeyM")) {
            audio.toggleMute();
            return;
        }
        Input.Button b = button(e.getCode());
        if (b == null) {
            return;
        }
        e.preventDefault();
        keys[b.ordinal()] = down;
        if (bot == null) {
            input.set(b, down);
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
        double elapsed = lastFrame < 0 ? 0 : Math.min((timestamp - lastFrame) / 1000, 0.1);
        lastFrame = timestamp;
        accumulator += elapsed;
        int pad = gamepad();
        if (bot == null) {
            for (Input.Button b : Input.Button.values()) {
                input.set(b, keys[b.ordinal()] || (pad & (1 << b.ordinal())) != 0);
            }
            if (pad != 0) {
                audio.unlock();
            }
        }
        while (accumulator >= STEP) {
            Input in = bot != null ? bot.step(game, STEP) : input;
            game.step(in, STEP);
            in.endStep();
            accumulator -= STEP;
        }
        game.drainSounds(sounds);
        for (Sfx s : sounds) {
            audio.play(s);
        }
        sounds.clear();
        renderer.draw(game, elapsed);
        if (++frames % 10 == 0) {
            publish(state());
        }
        Window.requestAnimationFrame(Main::frame);
    }

    private static String state() {
        StringBuilder s = new StringBuilder("{\"screen\":\"").append(game.screen.name()).append('"');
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
