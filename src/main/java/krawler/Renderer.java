package krawler;

import static krawler.Painter.css;
import static krawler.Painter.rect;

import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.html.HTMLCanvasElement;

/** Draws every screen on a tiny 384 x 216 canvas that the page scales up. */
final class Renderer {
    static final int W = 384, H = 216;
    private static final int T = Tile.SIZE;
    /** The light map is drawn at half size and scaled up, so it falls off in chunky steps. */
    private static final int LIGHT_SCALE = 2;
    /** The light stamp's radius, in light map pixels. */
    private static final int STAMP = 64;
    /** How bright the cave wall behind is, against the tiles in front. */
    private static final double BACK_LIGHT = 0.55;

    // Cat poses, in the order the frames are painted.
    private static final int STAND = 0, WALK_A = 1, WALK_B = 2, JUMP = 3, CROUCH = 4, CLIMB = 5, HANG = 6, LIE = 7;
    private static final String[][] CAT_POSES = {
        Art.CAT_STAND, Art.CAT_WALK_A, Art.CAT_WALK_B, Art.CAT_JUMP, Art.CAT_CROUCH, Art.CAT_CLIMB,
        Art.CAT_HANG, Art.CAT_LIE,
    };

    private final CanvasRenderingContext2D g;
    /** The light maps, normal and fast, and the one in use this frame. */
    private final HTMLCanvasElement light, lightFast;
    private final CanvasRenderingContext2D lightG, lightFastG;
    private CanvasRenderingContext2D lg;
    private int lightScale = LIGHT_SCALE;
    private final HTMLCanvasElement lightStamp = lightStamp();
    private double darkAlpha = -1;
    private String darkStyle;
    /** [cat][pose] -> right, left, white right, white left. */
    private final HTMLCanvasElement[][][] cats = new HTMLCanvasElement[2][CAT_POSES.length][];
    private final HTMLCanvasElement[] mouseA, mouseB, snakeA, snakeB, batA, batB, batSleep, spiderA, spiderB,
            frogSit, frogJump, gold, bigGold, pot, crate, yarn, yarnBag, ropePile, arrow, rock, skull,
            coin, torch;
    private final HTMLCanvasElement[][] gems = new HTMLCanvasElement[3][];
    private final HTMLCanvasElement[] chest, chestOpen, bigChest, bigChestOpen, goldChest, goldChestOpen, luckyCat,
            ratA, ratB, toadSit, toadJump, frostA, frostB, dogA, dogB, dogBark;
    final Hud hud;

    private Terrain terrain;
    private Terrain titleCave;
    private double camX, camY;
    private World cameraWorld;
    private double time;
    /** The bindings, for the keys named in hints. */
    private Bindings keys;
    private Settings settings = new Settings();

    Renderer(CanvasRenderingContext2D g) {
        this.g = g;
        Painter.keepPixelsSharp(g);
        light = Painter.canvas(W / LIGHT_SCALE, H / LIGHT_SCALE);
        lightFast = Painter.canvas(W / LIGHT_SCALE / 2, H / LIGHT_SCALE / 2);
        // Smooth, so the light stamp keeps its soft ring edges at every size.
        lightG = (CanvasRenderingContext2D) light.getContext("2d");
        lightFastG = (CanvasRenderingContext2D) lightFast.getContext("2d");
        lg = lightG;
        for (CatType cat : CatType.values()) {
            for (int pose = 0; pose < CAT_POSES.length; pose++) {
                cats[cat.ordinal()][pose] = Painter.sprite(CAT_POSES[pose], (c, x, y) -> Coat.color(cat, c, x, y));
            }
        }
        mouseA = Painter.sprite(Art.MOUSE_A, Painter.FIXED);
        mouseB = Painter.sprite(Art.MOUSE_B, Painter.FIXED);
        snakeA = Painter.sprite(Art.SNAKE_A, Painter.FIXED);
        snakeB = Painter.sprite(Art.SNAKE_B, Painter.FIXED);
        batA = Painter.sprite(Art.BAT_A, Painter.FIXED);
        batB = Painter.sprite(Art.BAT_B, Painter.FIXED);
        batSleep = Painter.sprite(Art.BAT_SLEEP, Painter.FIXED);
        spiderA = Painter.sprite(Art.SPIDER_A, Painter.FIXED);
        spiderB = Painter.sprite(Art.SPIDER_B, Painter.FIXED);
        frogSit = Painter.sprite(Art.FROG_SIT, Painter.FIXED);
        frogJump = Painter.sprite(Art.FROG_JUMP, Painter.FIXED);
        gold = Painter.sprite(Art.GOLD, Painter.FIXED);
        bigGold = Painter.sprite(Art.BIG_GOLD, Painter.FIXED);
        pot = Painter.sprite(Art.POT, Painter.FIXED);
        crate = Painter.sprite(Art.CRATE, Painter.FIXED);
        yarn = Painter.sprite(Art.YARN, Painter.FIXED);
        yarnBag = Painter.sprite(Art.YARN_BAG, Painter.FIXED);
        ropePile = Painter.sprite(Art.ROPE_PILE, Painter.FIXED);
        arrow = Painter.sprite(Art.ARROW, Painter.FIXED);
        rock = Painter.sprite(Art.ROCK, Painter.FIXED);
        skull = Painter.sprite(Art.SKULL, Painter.FIXED);
        coin = Painter.sprite(Art.COIN, Painter.FIXED);
        torch = Painter.sprite(Art.TORCH, Painter.FIXED);
        chest = Painter.sprite(Art.CHEST, Painter.FIXED);
        chestOpen = Painter.sprite(Art.CHEST_OPEN, Painter.FIXED);
        bigChest = Painter.sprite(Art.BIG_CHEST, Painter.FIXED);
        bigChestOpen = Painter.sprite(Art.BIG_CHEST_OPEN, Painter.FIXED);
        goldChest = Painter.sprite(Art.GOLD_CHEST, Painter.FIXED);
        goldChestOpen = Painter.sprite(Art.GOLD_CHEST_OPEN, Painter.FIXED);
        luckyCat = Painter.sprite(Art.LUCKY_CAT, Painter.FIXED);
        // The cat flap bosses are their biome's creatures grown huge, in their own colors.
        Painter.Colors rat = (c, x, y) -> c == 'G' ? 0x6a6272 : c == 'g' ? 0x3a3442 : c == 'K' ? 0xff3a3a : Art.color(c);
        ratA = Painter.sprite(Art.MOUSE_A, rat);
        ratB = Painter.sprite(Art.MOUSE_B, rat);
        Painter.Colors toad = (c, x, y) -> c == 'U' ? 0x7a8a3a : c == 'u' ? 0x34401a : c == 'Y' ? 0xd8c070 : Art.color(c);
        toadSit = Painter.sprite(Art.FROG_SIT, toad);
        toadJump = Painter.sprite(Art.FROG_JUMP, toad);
        Painter.Colors frost = (c, x, y) -> c == 'P' ? 0x9cd0ec : c == 'p' ? 0xe8f6ff : c == 'R' ? 0x2a5ad8 : Art.color(c);
        frostA = Painter.sprite(Art.BAT_A, frost);
        frostB = Painter.sprite(Art.BAT_B, frost);
        Painter.Colors dog = (c, x, y) -> c == 'B' ? 0xc8904e : c == 'b' ? 0x6a4020 : c == 'T' ? 0xf0d8b0 : Art.color(c);
        dogA = Painter.sprite(Art.DOG_A, dog);
        dogB = Painter.sprite(Art.DOG_B, dog);
        dogBark = Painter.sprite(Art.DOG_BARK, dog);
        hud = new Hud(g, new HTMLCanvasElement[] {cats[0][STAND][0], cats[1][STAND][0]}, yarn[0], ropePile[0], coin[0],
                skull[0]);
        int[][] gemColors = {{0x44d878, 0x1e7a44}, {0x5a9cff, 0x2448a8}, {0xff5a6a, 0x9a1e30}};
        for (int i = 0; i < 3; i++) {
            int[] gc = gemColors[i];
            gems[i] = Painter.sprite(Art.GEM, (c, x, y) -> c == 'C' ? gc[0] : c == 'c' ? gc[1] : Art.color(c));
        }
    }

    // ---------------------------------------------------------------- frames

    /** Frames drawn per second lately, for the counter, or negative when not known yet. */
    double fps = -1;

    void draw(Game game, double dt) {
        time += dt;
        hud.tick(dt);
        keys = game.bindings;
        settings = game.settings;
        switch (game.screen) {
            case TITLE -> drawTitle(game);
            case CONTROLS -> {
                behind(game, game.controlsFrom);
                hud.drawControls(game.controls);
            }
            case SETTINGS -> {
                behind(game, game.settingsFrom);
                hud.drawSettings(game.settingsMenu, game.bindings, game.settingsFrom == Game.Screen.PLAY);
            }
            case SELECT -> drawSelect(game);
            case PLAY -> {
                drawWorld(game.world, dt);
                hud.drawPlay(game.world, true);
                if (game.paused) {
                    hud.drawPause(game);
                }
            }
            case CLEARED -> {
                drawWorld(game.world, dt);
                hud.drawPlay(game.world, false);
                hud.drawCleared(game);
            }
            case DEAD -> {
                drawWorld(game.world, dt);
                hud.drawSummary(game, false);
            }
            case WON -> {
                drawWorld(game.world, dt);
                hud.drawSummary(game, true);
            }
        }
        hud.drawNotice();
        if (settings.showFps && fps >= 0) {
            hud.drawFps((int) Math.round(fps));
        }
    }

    /** What a menu opened over shows behind it: the paused cave, or the title's drifting cave. */
    private void behind(Game game, Game.Screen from) {
        if (from == Game.Screen.PLAY) {
            drawWorld(game.world, 0);
            hud.drawPlay(game.world, true);
        } else {
            cave();
        }
    }

    // ---------------------------------------------------------------- the cave

    private void drawWorld(World world, double dt) {
        Level level = world.level;
        if (terrain == null || terrain.level != level) {
            terrain = new Terrain(level, BACK_LIGHT);
        }
        terrain.refresh();
        moveCamera(world, dt);
        double shakeX = (Math.random() - 0.5) * 2 * world.shake, shakeY = (Math.random() - 0.5) * 2 * world.shake;
        int cx = (int) Math.round(camX + shakeX), cy = (int) Math.round(camY + shakeY);

        if (cx < 0 || cy < 0 || cx + W > terrain.back.getWidth() || cy + H > terrain.back.getHeight()) {
            // Shaken past the edge of the level: black where there is no cave.
            rect(g, 0x000000, 0, 0, W, H);
        }
        blit(terrain.back, cx, cy);
        for (int[] t : terrain.torches) {
            drawTorch(t[0] - cx, t[1] - cy);
        }
        drawDoor(level.entryX * T - cx, level.entryY * T - cy, level.theme);
        if (world.flap != null) {
            drawFlap(world, level.exitX * T - cx, level.exitY * T - cy);
        }
        blit(terrain.tiles, cx, cy);
        drawRopes(level, cx, cy);
        for (Entity e : world.entities) {
            drawEntity(world, e, cx, cy);
        }
        drawCat(world.player, world.run.cat, cx, cy);
        // Fast quality draws every other speck: half the work, much the same look.
        boolean fast = settings.fast;
        for (Particle p : world.particles) {
            double x = p.x - cx, y = p.y - cy;
            if (fast && !p.everyOther || x < -4 || y < -4 || x > W || y > H) {
                continue;
            }
            double fade = p.life / p.maxLife;
            g.setGlobalAlpha(Math.min(1, fade * 2));
            rect(g, p.color, Math.round(x), Math.round(y), p.size, p.size);
        }
        g.setGlobalAlpha(1);
        drawLight(world, cx, cy);
        if (world.flap != null && world.flap.charging()) {
            drawZone(world, cx, cy);
        }
        drawZaps(world, cx, cy);
        drawPrompts(world, cx, cy);
        for (World.Text t : world.texts) {
            g.setGlobalAlpha(Math.min(1, t.life * 2));
            PixelFont.centered(g, t.text, (int) (t.x - cx), (int) (t.y - cy) - 8, 1, css(t.color));
        }
        g.setGlobalAlpha(1);
        if (world.player.flash > 0 && !world.player.dead()) {
            g.setGlobalAlpha(world.player.flash * 0.4);
            rect(g, 0xc0102a, 0, 0, W, H);
            g.setGlobalAlpha(1);
        }
    }

    /** Copies the part of a level-sized canvas under the camera. */
    private void blit(HTMLCanvasElement source, int cx, int cy) {
        int sx = Math.max(0, cx), sy = Math.max(0, cy);
        int w = Math.min(W - (sx - cx), source.getWidth() - sx), h = Math.min(H - (sy - cy), source.getHeight() - sy);
        if (w > 0 && h > 0) {
            g.drawImage(source, sx, sy, w, h, sx - cx, sy - cy, w, h);
        }
    }

    private void moveCamera(World world, double dt) {
        Player p = world.player;
        double tx = p.centerX() - W / 2.0;
        double ty = p.centerY() - H / 2.0 + p.look * 72;
        if (cameraWorld != world) {
            cameraWorld = world;
            camX = tx;
            camY = ty;
        }
        double k = 1 - Math.exp(-dt * 9);
        double ky = 1 - Math.exp(-dt * (p.look != 0 ? 3 : 7));
        camX += (tx - camX) * k;
        camY += (ty - camY) * ky;
        camX = Math.max(0, Math.min(world.level.w * T - W, camX));
        camY = Math.max(0, Math.min(world.level.h * T - H, camY));
    }

    private void drawTorch(int x, int y) {
        if (x < -10 || y < -10 || x > W + 10 || y > H + 10) {
            return;
        }
        g.drawImage(torch[0], x - 2, y - 2);
        int flicker = (int) (time * 12 + x) % 3;
        rect(g, 0xff9a3c, x - 1 + (flicker == 0 ? 1 : 0), y - 4 - flicker, 2, 2);
        rect(g, 0xfff2a0, x, y - 3, 1, 1);
    }

    /** The way in: a shut wooden door set in a stone arch, two tiles tall. */
    private void drawDoor(int x, int y, Theme theme) {
        int top = y - T;
        int frame = Painter.mix(theme.stone, 0, 0.25);
        rect(g, frame, x - 2, top - 2, T + 4, 2 * T + 2);
        rect(g, theme.stoneLight, x - 2, top - 2, T + 4, 1);
        rect(g, 0x0b0a10, x + 1, top + 1, T - 2, 2 * T - 1);
        rect(g, 0x6e4220, x + 2, top + 2, T - 4, 2 * T - 2);
        for (int i = 0; i < 3; i++) {
            rect(g, 0x4a2a14, x + 2 + i * 4, top + 2, 1, 2 * T - 2);
        }
        rect(g, 0xffd24a, x + T - 6, top + T, 2, 2);
    }

    /**
     * The cat flap: a round-topped stone arch with a little swinging flap low down. Asleep it
     * glows faintly; charging, its rim pulses gold; open, the flap swings up on warm light.
     */
    private void drawFlap(World world, int x, int y) {
        Objective flap = world.flap;
        int top = y - T;
        int stone = Painter.mix(world.level.theme.stone, 0, 0.15);
        int rim = flap.open() ? 0x8fdc5a : flap.charging() ? Painter.mix(0xb88a1e, 0xffd24a, 0.5 + 0.5 * Math.sin(time * 6))
                : Painter.mix(0x6a5a8a, 0xa08ad0, 0.5 + 0.5 * Math.sin(time * 2));
        rect(g, stone, x - 3, top + 2, T + 6, 2 * T - 2);
        rect(g, stone, x - 1, top - 1, T + 2, 4);
        rect(g, rim, x - 1, top + 1, T + 2, 1);
        rect(g, rim, x - 3, top + 3, 2, 2 * T - 3);
        rect(g, rim, x + T + 1, top + 3, 2, 2 * T - 3);
        rect(g, 0x0b0a10, x + 1, top + 3, T - 2, 2 * T - 3);
        // A paw print carved over the flap.
        int paw = flap.open() ? 0xc8f0a0 : rim;
        rect(g, paw, x + 6, top + 8, 4, 3);
        rect(g, paw, x + 4, top + 5, 2, 2);
        rect(g, paw, x + 7, top + 4, 2, 2);
        rect(g, paw, x + 10, top + 5, 2, 2);
        int fy = y + 2, fh = T - 3;
        if (flap.open()) {
            double pulse = 0.5 + 0.5 * Math.sin(time * 4);
            rect(g, Painter.mix(0xffb84a, 0xfff2a0, pulse), x + 3, fy, T - 6, fh);
            rect(g, 0x8a6a3e, x + 2, fy - 4, T - 4, 3);
        } else {
            double swing = flap.charging() ? Math.sin(time * 9) * 1 : 0;
            rect(g, 0x8a6a3e, x + 2, fy, T - 4, fh);
            rect(g, 0xb08a5a, x + 3, fy + 1 + (int) Math.round(swing), T - 6, 2);
            rect(g, 0x5a3a1e, x + 2, fy, T - 4, 1);
        }
        if (flap.charging()) {
            String percent = (int) (flap.charge * 100) + "%";
            PixelFont.centered(g, percent, x + T / 2, top - 11, 1, "#ffd24a");
        }
    }

    /** The ring the cat must stay inside while the flap charges. */
    private void drawZone(World world, int cx, int cy) {
        double fx = world.flapX() - cx, fy = world.flapY() - cy;
        boolean inside = world.catNearFlap();
        int color = inside ? 0xffd24a : 0xff5a5a;
        g.setGlobalAlpha(0.85);
        int dots = 72;
        for (int i = 0; i < dots; i++) {
            if ((i + (int) (time * 8)) % 3 == 0) {
                continue;
            }
            double a = i * Math.PI * 2 / dots;
            rect(g, color, Math.round(fx + Math.cos(a) * Objective.RADIUS), Math.round(fy + Math.sin(a) * Objective.RADIUS), 2, 2);
        }
        if (!settings.fast) {
            // A faint wash over the whole ring: a big soft-edged shape to fill every frame.
            g.setGlobalAlpha(0.06);
            g.setFillStyle(css(color));
            g.beginPath();
            g.arc(fx, fy, Objective.RADIUS, 0, Math.PI * 2);
            g.fill();
        }
        g.setGlobalAlpha(1);
    }

    /** An arrow at the edge of the screen toward something out of view. */
    private void pointAt(double x, double y, int color) {
        double left = 8, right = W - 8, top = 44, bottom = H - 24;
        if (x > 0 && x < W && y > 20 && y < H) {
            return;
        }
        double mx = W / 2.0, my = H / 2.0, dx = x - mx, dy = y - my;
        double t = Math.min(dx > 0 ? (right - mx) / dx : dx < 0 ? (left - mx) / dx : 1e9,
                dy > 0 ? (bottom - my) / dy : dy < 0 ? (top - my) / dy : 1e9);
        double px = mx + dx * t, py = my + dy * t, length = Math.sqrt(dx * dx + dy * dy);
        double ux = dx / length, uy = dy / length;
        double pulse = 1 + 0.25 * Math.sin(time * 8);
        g.setFillStyle(css(color));
        g.beginPath();
        g.moveTo(px + ux * 5 * pulse, py + uy * 5 * pulse);
        g.lineTo(px - ux * 3 - uy * 4, py - uy * 3 + ux * 4);
        g.lineTo(px - ux * 3 + uy * 4, py - uy * 3 - ux * 4);
        g.closePath();
        g.fill();
    }

    /** Chain lightning: a jagged bolt between two points. */
    private void drawZaps(World world, int cx, int cy) {
        for (double[] z : world.zaps) {
            double x0 = z[0] - cx, y0 = z[1] - cy, x1 = z[2] - cx, y1 = z[3] - cy;
            double px = x0, py = y0;
            for (int i = 1; i <= 5; i++) {
                double t = i / 5.0;
                double nx = x0 + (x1 - x0) * t + (i < 5 ? (Math.random() - 0.5) * 8 : 0);
                double ny = y0 + (y1 - y0) * t + (i < 5 ? (Math.random() - 0.5) * 8 : 0);
                line(px, py, nx, ny, 0x8ad8ff);
                px = nx;
                py = ny;
            }
        }
    }

    private void line(double x0, double y0, double x1, double y1, int color) {
        int steps = (int) Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) + 1;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            rect(g, i % 3 == 0 ? 0xffffff : color, Math.round(x0 + (x1 - x0) * t), Math.round(y0 + (y1 - y0) * t), 1, 1);
        }
    }

    /** Prices over chests and what Up will do at the cat flap, when the cat is close. */
    private void drawPrompts(World world, int cx, int cy) {
        Player p = world.player;
        if (p.dead()) {
            return;
        }
        if (world.bossAlive() && world.boss.warp <= 0) {
            pointAt(world.boss.centerX() - cx, world.boss.centerY() - cy, 0xff5a5a);
        }
        if (world.flap != null && world.flap.state != Objective.State.IDLE && !world.catNearFlap()) {
            pointAt(world.flapX() - cx, world.flapY() - cy, world.flap.open() ? 0x8fdc5a : 0xffd24a);
        }
        for (Entity e : world.entities) {
            if (e instanceof Things.Chest && !((Things.Chest) e).open) {
                Things.Chest chest = (Things.Chest) e;
                double dx = e.centerX() - p.centerX(), dy = e.centerY() - p.centerY();
                if (dx * dx + dy * dy < 56 * 56) {
                    boolean afford = world.run.gold >= chest.price;
                    PixelFont.centered(g, "$" + chest.price, (int) Math.round(e.centerX() - cx), (int) Math.round(e.y - cy) - 10,
                            1, afford ? "#ffd24a" : "#ff6a6a");
                }
            }
        }
        if (world.flap != null) {
            double dx = world.flapX() - p.centerX(), dy = world.flapY() - p.centerY();
            String up = keys.label(Input.Button.UP);
            String prompt = world.flap.state == Objective.State.IDLE ? up + ": WAKE THE CAT FLAP"
                    : world.flap.open() ? up + ": GO THROUGH" : null;
            if (prompt != null && dx * dx + dy * dy < 48 * 48) {
                PixelFont.centered(g, prompt, (int) Math.round(world.flapX() - cx), (int) Math.round(world.flapY() - cy) - 30, 1,
                        "#f3ede4");
            }
        }
    }

    private void drawRopes(Level level, int cx, int cy) {
        int x0 = Math.max(0, cx / T), x1 = Math.min(level.w - 1, (cx + W) / T);
        int y0 = Math.max(0, cy / T), y1 = Math.min(level.h - 1, (cy + H) / T);
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (level.rope(x, y)) {
                    int px = x * T + 7 - cx, py = y * T - cy;
                    rect(g, 0x8a6a3e, px, py, 3, T);
                    rect(g, 0xd8b47a, px, py, 2, T);
                    for (int k = 2; k < T; k += 5) {
                        rect(g, 0x8a6a3e, px, py + k, 2, 1);
                    }
                    if (!level.rope(x, y - 1)) {
                        rect(g, 0x5a5458, px - 2, py, 6, 3);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- things and creatures

    private void drawEntity(World world, Entity e, int cx, int cy) {
        if (e.x - cx < -24 || e.x - cx > W + 24 || e.y - cy < -24 || e.y - cy > H + 24) {
            return;
        }
        HTMLCanvasElement[] art;
        boolean hanging = false;
        int scale = 1;
        double fast = e.anim * 10;
        if (e instanceof Enemy && ((Enemy) e).warp > 0) {
            // Appearing: a flickering shadow.
            g.setGlobalAlpha((int) (time * 20) % 2 == 0 ? 0.25 : 0.55);
        }
        switch (e.kind) {
            case MOUSE -> art = (int) fast % 2 == 0 ? mouseA : mouseB;
            case SNAKE -> art = (int) (e.anim * 3) % 2 == 0 ? snakeA : snakeB;
            case BAT -> {
                Creatures.Bat bat = (Creatures.Bat) e;
                art = !bat.awake ? batSleep : (int) (e.anim * 12) % 2 == 0 ? batA : batB;
                hanging = !bat.awake;
            }
            case SPIDER -> {
                Creatures.Spider spider = (Creatures.Spider) e;
                art = !spider.onGround || (int) (e.anim * 4) % 2 == 0 ? spiderA : spiderB;
                if (!spider.dropped) {
                    hanging = true;
                    rect(g, 0xb8b8c0, Math.round(e.centerX() - cx), Math.round(e.y - cy) - 4, 1, 5);
                }
            }
            case FROG -> art = e.onGround ? frogSit : frogJump;
            case ROCK -> {
                art = rock;
                hanging = true;
            }
            case ARROW -> art = arrow;
            case BOMB -> art = yarn;
            case POT -> art = pot;
            case CRATE -> art = crate;
            case GOLD -> art = gold;
            case BIG_GOLD -> art = bigGold;
            case GEM -> art = gems[((Things.Pickup) e).color];
            case BOMB_BAG -> art = yarnBag;
            case ROPE_PILE -> art = ropePile;
            case RAT_KING -> {
                art = (int) (e.anim * 8) % 2 == 0 ? ratA : ratB;
                scale = 2;
            }
            case TOAD -> {
                art = e.onGround ? toadSit : toadJump;
                scale = 2;
            }
            case FROST_BAT -> {
                art = (int) (e.anim * 8) % 2 == 0 ? frostA : frostB;
                scale = 2;
            }
            case DOG -> {
                Boss.Dog d = (Boss.Dog) e;
                art = d.move == Boss.Dog.BARK ? dogBark : Math.abs(e.vx) > 5 && (int) (e.anim * 6) % 2 == 0 ? dogB : dogA;
                scale = 2;
            }
            case CHEST -> {
                Things.Chest c = (Things.Chest) e;
                art = switch (c.type) {
                    case LARGE -> c.open ? bigChestOpen : bigChest;
                    case RARE -> c.open ? goldChestOpen : goldChest;
                    case SHRINE -> luckyCat;
                    default -> c.open ? chestOpen : chest;
                };
            }
            case ITEM -> {
                drawItem((Things.ItemDrop) e, cx, cy);
                return;
            }
            case BARK -> {
                drawBark(e, cx, cy);
                return;
            }
            default -> {
                // A rope on its way up.
                rect(g, 0xd8b47a, Math.round(e.x - cx), Math.round(e.y - cy), 3, 10);
                return;
            }
        }
        boolean winding = e instanceof Boss && ((Boss) e).windingUp();
        boolean white = e.flash > 0 || winding && (int) (time * 16) % 2 == 0;
        HTMLCanvasElement image = art[(e.facing < 0 ? 1 : 0) + (white ? 2 : 0)];
        int iw = image.getWidth() * scale, ih = image.getHeight() * scale;
        double sx = e.centerX() - iw / 2.0, sy = hanging ? e.y : e.bottom() - ih;
        if (e.kind == Entity.Kind.CHEST && ((Things.Chest) e).used < 0.3) {
            sy -= Math.sin(((Things.Chest) e).used / 0.3 * Math.PI) * 3;
        }
        if (winding) {
            sx += Math.sin(time * 70);
        }
        if (scale > 1) {
            g.drawImage(image, Math.round(sx - cx), Math.round(sy - cy), iw, ih);
            if (e.kind == Entity.Kind.RAT_KING) {
                // His crown.
                int kx = (int) Math.round(e.centerX() - cx) + (e.facing > 0 ? 4 : -10), ky = (int) Math.round(sy - cy) - 3;
                rect(g, 0xffd24a, kx, ky + 2, 7, 3);
                rect(g, 0xffd24a, kx, ky, 1, 2);
                rect(g, 0xffd24a, kx + 3, ky - 1, 1, 3);
                rect(g, 0xffd24a, kx + 6, ky, 1, 2);
                rect(g, 0xe8394a, kx + 3, ky + 3, 1, 1);
            }
            g.setGlobalAlpha(1);
            return;
        }
        if (e.kind == Entity.Kind.ROCK && ((Things.FallingRock) e).shake > 0) {
            sx += Math.sin(time * 80);
        }
        if (e.kind == Entity.Kind.BOMB) {
            Things.YarnBomb bomb = (Things.YarnBomb) e;
            boolean blink = bomb.fuse < 1.2 && (int) (bomb.fuse * (bomb.fuse < 0.5 ? 20 : 10)) % 2 == 0;
            image = art[blink ? 2 : 0];
            rect(g, 0xd8b47a, Math.round(sx + 5 - cx), Math.round(sy - 2 - cy), 1, 2);
            rect(g, (int) (time * 20) % 2 == 0 ? 0xfff2a0 : 0xff6a2a, Math.round(sx + 5 - cx), Math.round(sy - 3 - cy), 2, 1);
        }
        g.drawImage(image, Math.round(sx - cx), Math.round(sy - cy));
        g.setGlobalAlpha(1);
    }

    /** An item on the ground: its icon bobbing in a glow of its tier's color, under a beam of light. */
    private void drawItem(Things.ItemDrop drop, int cx, int cy) {
        int color = drop.item.tier.color;
        int x = (int) Math.round(drop.centerX() - cx), y = (int) Math.round(drop.bottom() - cy);
        double bob = Math.sin(drop.anim * 3) * 1.5;
        g.setGlobalAlpha(0.22);
        rect(g, color, x - 1, y - 60, 3, 52);
        g.setGlobalAlpha(0.35 + 0.15 * Math.sin(drop.anim * 5));
        rect(g, color, x - 8, (int) (y - 15 + bob), 16, 14);
        g.setGlobalAlpha(1);
        g.drawImage(hud.icon(drop.item), x - 6, (int) Math.round(y - 14 + bob));
    }

    /** The dog's bark: two rings of sound rolling along. */
    private void drawBark(Entity e, int cx, int cy) {
        int x = (int) Math.round(e.centerX() - cx), y = (int) Math.round(e.centerY() - cy);
        for (int ring = 0; ring < 2; ring++) {
            int r = 3 + ring * 3 + (int) (e.anim * 12) % 3;
            int color = ring == 0 ? 0xffffff : 0xffd24a;
            for (int i = -3; i <= 3; i++) {
                double a = i * 0.35;
                rect(g, color, x + (int) Math.round(Math.cos(a) * r) * e.facing - (e.facing < 0 ? 1 : 0),
                        y + (int) Math.round(Math.sin(a) * r * 1.3), 2, 2);
            }
        }
    }

    private void drawCat(Player p, CatType cat, int cx, int cy) {
        if (p.invuln > 0 && !p.dead() && (int) (time * 14) % 2 == 0) {
            return;
        }
        int pose;
        switch (p.state) {
            case DEAD, STUNNED -> pose = LIE;
            case HANG -> pose = HANG;
            case CLIMB -> pose = CLIMB;
            default -> {
                if (!p.onGround) {
                    pose = JUMP;
                } else if (p.crouching) {
                    pose = CROUCH;
                } else if (Math.abs(p.vx) > 12) {
                    pose = (int) (p.anim * 9) % 2 == 0 ? WALK_A : WALK_B;
                } else {
                    pose = STAND;
                }
            }
        }
        int side = p.facing < 0 ? 1 : 0;
        if (pose == CLIMB) {
            side = (int) (p.anim * 4) % 2;
        }
        HTMLCanvasElement image = cats[cat.ordinal()][pose][side + (p.flash > 0 ? 2 : 0)];
        int dx = (int) Math.round(p.centerX() - 8 - cx), dy = (int) Math.round(p.bottom() - 12 - cy);
        if (pose == HANG) {
            dy = (int) Math.round(p.y - 1 - cy);
        }
        g.drawImage(image, dx, dy);
        if (p.state == Player.State.STUNNED) {
            for (int i = 0; i < 3; i++) {
                double a = time * 6 + i * 2.1;
                rect(g, 0xffd24a, dx + 8 + Math.round(Math.cos(a) * 7), dy + 3 + Math.round(Math.sin(a) * 2), 2, 2);
            }
        }
        if (p.swipe > 0) {
            // Three claw marks raking through the air.
            double progress = 1 - p.swipe / Player.SWIPE;
            double[] box = p.clawBox();
            int bx = (int) Math.round(box[0] - cx), by = (int) Math.round(box[1] - cy);
            g.setGlobalAlpha(Math.max(0, 1 - progress));
            for (int k = 0; k < 3; k++) {
                for (int i = 0; i < 9; i++) {
                    int px = p.facing > 0 ? bx + 3 + i + k * 3 : bx + (int) box[2] - 4 - i - k * 3;
                    int py = by + 1 + i + k * 2 - (int) (progress * 3);
                    rect(g, i > 6 ? 0xffd24a : 0xffffff, px, py, 1, 1);
                }
            }
            g.setGlobalAlpha(1);
        }
    }

    // ---------------------------------------------------------------- light

    /**
     * Darkness over the cave, with light around the cat, the doorway, the flap, torches, bombs,
     * gems, items and bosses. Drawn on a small light map scaled up, so it falls off in chunky
     * steps; fast quality uses one half the size again.
     */
    private void drawLight(World world, int cx, int cy) {
        double darkness = world.level.theme.darkness * settings.darkness();
        if (darkness <= 0) {
            return;
        }
        boolean fast = settings.fast;
        lg = fast ? lightFastG : lightG;
        lightScale = fast ? LIGHT_SCALE * 2 : LIGHT_SCALE;
        lg.setGlobalCompositeOperation("copy");
        lg.setFillStyle(darkness(darkness));
        lg.fillRect(0, 0, W, H);
        lg.setGlobalCompositeOperation("destination-out");
        Player p = world.player;
        double flicker = Math.sin(time * 9) * 2 + Math.sin(time * 23) * 1;
        lightAt(p.centerX() - cx, p.centerY() - cy, (112 + flicker) * settings.lightSize());
        Level level = world.level;
        lightAt(level.entryX * T + 8 - cx, level.entryY * T - cy, 46 + flicker);
        if (world.flap != null) {
            double glow = world.flap.open() ? 84 : world.flap.charging() ? 64 + Math.sin(time * 6) * 6 : 40;
            lightAt(level.exitX * T + 8 - cx, level.exitY * T - cy, glow + flicker);
        }
        for (int[] t : terrain.torches) {
            lightAt(t[0] - cx, t[1] - cy, 58 + flicker);
        }
        for (Entity e : world.entities) {
            if (e.kind == Entity.Kind.BOMB) {
                lightAt(e.centerX() - cx, e.centerY() - cy, 26 + flicker * 2);
            } else if (e.kind == Entity.Kind.GEM) {
                lightAt(e.centerX() - cx, e.centerY() - cy, 14);
            } else if (e.kind == Entity.Kind.ITEM) {
                lightAt(e.centerX() - cx, e.centerY() - cy, 30);
            } else if (e instanceof Boss) {
                lightAt(e.centerX() - cx, e.centerY() - cy, 40);
            }
        }
        for (double[] f : world.flashes) {
            lightAt(f[0] - cx, f[1] - cy, f[2] * (0.4 + f[3] / f[4]));
        }
        lg.setGlobalCompositeOperation("source-over");
        g.drawImage(fast ? lightFast : light, 0, 0, W, H);
    }

    /** The darkness's fill style, kept so frames don't build the same string again. */
    private String darkness(double alpha) {
        if (alpha != darkAlpha) {
            darkAlpha = alpha;
            darkStyle = "rgba(3,2,8," + alpha + ")";
        }
        return darkStyle;
    }

    /** Clears darkness in rings that get clearer toward the middle: the stamp, scaled to the radius. */
    private void lightAt(double x, double y, double radius) {
        if (x < -radius || y < -radius || x > W + radius || y > H + radius) {
            return;
        }
        double lx = x / lightScale, ly = y / lightScale, r = radius / lightScale;
        lg.drawImage(lightStamp, lx - r, ly - r, r * 2, r * 2);
    }

    /**
     * One light, painted once: six discs of 24% black, each smaller than the last, so the middle
     * is darkest. Drawn "destination-out" it clears the darkness the same way six rings drawn
     * one by one used to, at a sixth of the work.
     */
    private static HTMLCanvasElement lightStamp() {
        HTMLCanvasElement stamp = Painter.canvas(STAMP * 2, STAMP * 2);
        CanvasRenderingContext2D s = (CanvasRenderingContext2D) stamp.getContext("2d");
        s.setFillStyle("rgba(0,0,0,0.24)");
        for (int ring = 0; ring < 6; ring++) {
            s.beginPath();
            s.arc(STAMP, STAMP, STAMP * (1 - ring * 0.14), 0, Math.PI * 2);
            s.fill();
        }
        return stamp;
    }

    // ---------------------------------------------------------------- title and cat select

    /** A real cave drifting past behind the title. */
    private void cave() {
        if (titleCave == null) {
            titleCave = new Terrain(LevelGen.generate(2024, 0), 1);
        }
        int span = titleCave.tiles.getWidth() - W;
        int cx = (int) (span / 2 + Math.sin(time * 0.05) * span / 2);
        int cy = 120 + (int) (Math.sin(time * 0.07) * 60);
        rect(g, 0, 0, 0, W, H);
        g.drawImage(titleCave.back, cx, cy, W, H, 0, 0, W, H);
        g.drawImage(titleCave.tiles, cx, cy, W, H, 0, 0, W, H);
        g.setGlobalAlpha(0.72);
        rect(g, 0x05040a, 0, 0, W, H);
        g.setGlobalAlpha(1);
    }

    private void drawBig(CatType cat, int pose, int x, int y, int scale, boolean left) {
        HTMLCanvasElement image = cats[cat.ordinal()][pose][left ? 1 : 0];
        g.drawImage(image, x, y, image.getWidth() * scale, image.getHeight() * scale);
    }

    private void drawTitle(Game game) {
        cave();
        String title = "KITTY KRAWLER";
        int tw = PixelFont.width(title, 4);
        PixelFont.draw(g, title, W / 2 - tw / 2 + 2, 20, 4, "#3a1a10");
        PixelFont.draw(g, title, W / 2 - tw / 2, 18, 4, "#ffd24a");
        PixelFont.centered(g, "A CAVE RUN WITH PUMA AND CLAUDE", W / 2, 52, 1, "#e0c890");
        boolean hop = (int) (time * 2) % 2 == 0;
        drawBig(CatType.PUMA, hop ? STAND : WALK_A, 34, 70 + (hop ? 0 : -2), 3, false);
        drawBig(CatType.CLAUDE, hop ? WALK_A : STAND, W - 34 - 48, 70 + (hop ? -2 : 0), 3, true);
        PixelFont.centered(g, "PUMA", 58, 112, 1, "#e0c890");
        PixelFont.centered(g, "CLAUDE", W - 58, 112, 1, "#ff9a3c");

        // The keys as they are bound now; the controls screen has the whole list.
        String[][] rows = {
            {"MOVE", keys.moveText(22)}, {"JUMP", keys.keysText(Input.Button.JUMP, 22)},
            {"CLAW", keys.keysText(Input.Button.CLAW, 22)}, {"YARN BOMB", keys.keysText(Input.Button.BOMB, 22)},
            {"ROPE", keys.keysText(Input.Button.ROPE, 22)}, {"CHEST, FLAP, CLIMB", keys.label(Input.Button.UP)},
            {"PAUSE", keys.keysText(Input.Button.START, 22)},
            {"NEW RUN, SOUND", keys.label(Input.Button.RESTART) + ", " + keys.label(Input.Button.MUTE)},
        };
        int y = 66;
        for (String[] k : rows) {
            PixelFont.shadowed(g, k[0], W / 2 - 92, y, 1, "#8a8478");
            PixelFont.shadowed(g, k[1], W / 2 + 92 - PixelFont.width(k[1], 1), y, 1, "#f3ede4");
            y += 10;
        }
        StringBuilder pad = new StringBuilder("GAMEPAD:");
        Input.Button[] shown = {Input.Button.JUMP, Input.Button.CLAW, Input.Button.BOMB, Input.Button.ROPE};
        String[] names = {"JUMP", "CLAW", "BOMB", "ROPE"};
        for (int i = 0; i < shown.length; i++) {
            String b = keys.padLabel(shown[i]);
            if (!b.isEmpty()) {
                pad.append("  ").append(b).append(' ').append(names[i]);
            }
        }
        PixelFont.centered(g, pad.toString(), W / 2, y + 2, 1, "#8a8478");

        // START, CONTROLS and SETTINGS, side by side.
        String[] choices = Game.TITLE_CHOICES;
        for (int i = 0; i < choices.length; i++) {
            int cx = W / 2 + (i - 1) * 96, cy = H - 22;
            boolean chosen = game.titleChoice == i;
            String text = chosen ? "> " + choices[i] + " <" : choices[i];
            PixelFont.centered(g, text, cx, cy, 1, chosen ? ((int) (time * 2) % 2 == 0 ? "#ffd24a" : "#fff0b0") : "#8a8478");
        }
        String hint = keys.label(Input.Button.LEFT) + " / " + keys.label(Input.Button.RIGHT) + " TO CHOOSE   "
                + keys.label(Input.Button.JUMP) + " TO GO";
        PixelFont.centered(g, hint, W / 2, H - 10, 1, "#5a5448");
    }

    private void drawSelect(Game game) {
        cave();
        PixelFont.centered(g, "CHOOSE YOUR CAT", W / 2, 12, 2, "#ffd24a");
        CatType[] all = CatType.values();
        for (int i = 0; i < all.length; i++) {
            CatType cat = all[i];
            boolean chosen = game.choice == i;
            int px = i == 0 ? 24 : W / 2 + 8, pw = W / 2 - 32, py = 36, ph = 150;
            hud.panel(px, py, pw, ph, 0x5a4a3a);
            if (chosen) {
                rect(g, 0xffd24a, px, py, pw, 2);
                rect(g, 0xffd24a, px, py + ph - 2, pw, 2);
                rect(g, 0xffd24a, px, py, 2, ph);
                rect(g, 0xffd24a, px + pw - 2, py, 2, ph);
            }
            int pose = chosen ? ((int) (time * 6) % 2 == 0 ? WALK_A : WALK_B) : STAND;
            drawBig(cat, pose, px + pw / 2 - 32, py + 10, 4, false);
            int cxm = px + pw / 2;
            PixelFont.centered(g, cat.name, cxm, py + 64, 2, chosen ? "#ffd24a" : "#c8c0b4");
            PixelFont.centered(g, cat.coat, cxm, py + 82, 1, "#e0c890");
            PixelFont.centered(g, cat.blurb, cxm, py + 92, 1, "#f3ede4");
            int sy = py + 106;
            stat("HEALTH", (int) Math.round(cat.health / 25), 6, px + 10, sy, pw - 20);
            stat("SPEED", (int) Math.round((cat.speed - 60) / 8), 6, px + 10, sy + 10, pw - 20);
            stat("JUMP", (int) Math.round((cat.jumpHeight - 28) / 4), 6, px + 10, sy + 20, pw - 20);
            stat("CLAWS", (int) Math.round(cat.claw / 4), 6, px + 10, sy + 30, pw - 20);
        }
        String hint = keys.label(Input.Button.LEFT) + " / " + keys.label(Input.Button.RIGHT) + " TO CHOOSE   "
                + keys.label(Input.Button.JUMP) + " TO DIVE IN";
        PixelFont.centered(g, hint, W / 2, H - 14, 1,
                (int) (time * 2) % 2 == 0 ? "#f3ede4" : "#c8c0b4");
    }

    private void stat(String name, int value, int max, int x, int y, int w) {
        PixelFont.shadowed(g, name, x, y, 1, "#8a8478");
        int bx = x + w - max * 8;
        for (int i = 0; i < max; i++) {
            rect(g, i < value ? 0xffd24a : 0x3a3440, bx + i * 8, y + 1, 6, 5);
        }
    }
}
