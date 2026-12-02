package krawler;

import static krawler.Painter.css;
import static krawler.Painter.rect;

import org.teavm.jso.canvas.CanvasImageSource;
import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.html.HTMLCanvasElement;

/** Draws every screen on a tiny 384 x 216 canvas that the page scales up. */
final class Renderer {
    static final int W = 384, H = 216;
    private static final int T = Tile.SIZE;
    /** The light map is drawn at half size and scaled up, so it falls off in chunky steps. */
    private static final int LIGHT_SCALE = 2;

    // Cat poses, in the order the frames are painted.
    private static final int STAND = 0, WALK_A = 1, WALK_B = 2, JUMP = 3, CROUCH = 4, CLIMB = 5, HANG = 6, LIE = 7;
    private static final String[][] CAT_POSES = {
        Art.CAT_STAND, Art.CAT_WALK_A, Art.CAT_WALK_B, Art.CAT_JUMP, Art.CAT_CROUCH, Art.CAT_CLIMB,
        Art.CAT_HANG, Art.CAT_LIE,
    };

    private final CanvasRenderingContext2D g;
    private final HTMLCanvasElement light;
    private final CanvasRenderingContext2D lg;
    /** [cat][pose] -> right, left, white right, white left. */
    private final HTMLCanvasElement[][][] cats = new HTMLCanvasElement[2][CAT_POSES.length][];
    private final HTMLCanvasElement[] mouseA, mouseB, snakeA, snakeB, batA, batB, batSleep, spiderA, spiderB,
            frogSit, frogJump, gold, bigGold, pot, crate, yarn, yarnBag, ropePile, arrow, rock, heart, skull,
            coin, torch;
    private final HTMLCanvasElement[][] gems = new HTMLCanvasElement[3][];
    private final HTMLCanvasElement heartEmpty;

    private Terrain terrain;
    private Terrain titleCave;
    private double camX, camY;
    private World cameraWorld;
    private double time;

    Renderer(CanvasRenderingContext2D g) {
        this.g = g;
        Painter.keepPixelsSharp(g);
        light = Painter.canvas(W / LIGHT_SCALE, H / LIGHT_SCALE);
        lg = Painter.context(light);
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
        heart = Painter.sprite(Art.HEART, Painter.FIXED);
        skull = Painter.sprite(Art.SKULL, Painter.FIXED);
        coin = Painter.sprite(Art.COIN, Painter.FIXED);
        torch = Painter.sprite(Art.TORCH, Painter.FIXED);
        heartEmpty = Painter.paint(Art.HEART, (c, x, y) -> c == '.' ? -1 : 0x3a2a34, false, false);
        int[][] gemColors = {{0x44d878, 0x1e7a44}, {0x5a9cff, 0x2448a8}, {0xff5a6a, 0x9a1e30}};
        for (int i = 0; i < 3; i++) {
            int[] gc = gemColors[i];
            gems[i] = Painter.sprite(Art.GEM, (c, x, y) -> c == 'C' ? gc[0] : c == 'c' ? gc[1] : Art.color(c));
        }
    }

    // ---------------------------------------------------------------- frames

    void draw(Game game, double dt) {
        time += dt;
        switch (game.screen) {
            case TITLE -> drawTitle();
            case SELECT -> drawSelect(game);
            case PLAY -> {
                drawWorld(game.world, dt);
                drawHud(game.world);
                if (game.paused) {
                    drawPause();
                }
            }
            case CLEARED -> {
                drawWorld(game.world, dt);
                drawHud(game.world);
                drawCleared(game);
            }
            case DEAD -> {
                drawWorld(game.world, dt);
                drawHud(game.world);
                drawDead(game);
            }
            case WON -> {
                drawWorld(game.world, dt);
                drawWon(game);
            }
        }
    }

    // ---------------------------------------------------------------- the cave

    private void drawWorld(World world, double dt) {
        Level level = world.level;
        if (terrain == null || terrain.level != level) {
            terrain = new Terrain(level);
        }
        terrain.refresh();
        moveCamera(world, dt);
        double shakeX = (Math.random() - 0.5) * 2 * world.shake, shakeY = (Math.random() - 0.5) * 2 * world.shake;
        int cx = (int) Math.round(camX + shakeX), cy = (int) Math.round(camY + shakeY);

        rect(g, 0x000000, 0, 0, W, H);
        blit(terrain.back, cx, cy);
        for (int[] t : terrain.torches) {
            drawTorch(t[0] - cx, t[1] - cy);
        }
        drawDoor(level.entryX * T - cx, level.entryY * T - cy, false, level.theme);
        drawDoor(level.exitX * T - cx, level.exitY * T - cy, true, level.theme);
        blit(terrain.tiles, cx, cy);
        drawRopes(level, cx, cy);
        for (Entity e : world.entities) {
            drawEntity(world, e, cx, cy);
        }
        drawCat(world.player, world.run.cat, cx, cy);
        for (Particle p : world.particles) {
            double fade = p.life / p.maxLife;
            g.setGlobalAlpha(Math.min(1, fade * 2));
            rect(g, p.color, Math.round(p.x - cx), Math.round(p.y - cy), p.size, p.size);
        }
        g.setGlobalAlpha(1);
        drawLight(world, cx, cy);
        for (World.Text t : world.texts) {
            g.setGlobalAlpha(Math.min(1, t.life * 2));
            PixelFont.centered(g, t.text, (int) (t.x - cx), (int) (t.y - cy) - 8, 1, css(t.color));
        }
        g.setGlobalAlpha(1);
        if (world.player.flash > 0 && !world.player.dead()) {
            g.setGlobalAlpha(world.player.flash * 0.6);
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

    /** A wooden door set in a stone arch, two tiles tall; the exit glows a little. */
    private void drawDoor(int x, int y, boolean exit, Theme theme) {
        int top = y - T;
        int frame = Painter.mix(theme.stone, 0, 0.25);
        rect(g, frame, x - 2, top - 2, T + 4, 2 * T + 2);
        rect(g, theme.stoneLight, x - 2, top - 2, T + 4, 1);
        rect(g, 0x0b0a10, x + 1, top + 1, T - 2, 2 * T - 1);
        if (exit) {
            // An open door with warm light spilling out.
            double pulse = 0.5 + 0.5 * Math.sin(time * 3);
            rect(g, Painter.mix(0x5a3010, 0xa86020, pulse), x + 3, top + 4, T - 6, 2 * T - 4);
            rect(g, 0x6e4220, x + 1, top + 1, 2, 2 * T - 1);
            PixelFont.centered(g, "EXIT", x + T / 2, top - 11, 1, "#ffd24a");
        } else {
            rect(g, 0x6e4220, x + 2, top + 2, T - 4, 2 * T - 2);
            for (int i = 0; i < 3; i++) {
                rect(g, 0x4a2a14, x + 2 + i * 4, top + 2, 1, 2 * T - 2);
            }
            rect(g, 0xffd24a, x + T - 6, top + T, 2, 2);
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
        double fast = e.anim * 10;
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
            default -> {
                // A rope on its way up.
                rect(g, 0xd8b47a, Math.round(e.x - cx), Math.round(e.y - cy), 3, 10);
                return;
            }
        }
        HTMLCanvasElement image = art[(e.facing < 0 ? 1 : 0) + (e.flash > 0 ? 2 : 0)];
        int iw = image.getWidth(), ih = image.getHeight();
        double sx = e.centerX() - iw / 2.0, sy = hanging ? e.y : e.bottom() - ih;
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

    private void drawLight(World world, int cx, int cy) {
        double darkness = world.level.theme.darkness;
        lg.setGlobalCompositeOperation("source-over");
        lg.clearRect(0, 0, W, H);
        lg.setFillStyle("rgba(3,2,8," + darkness + ")");
        lg.fillRect(0, 0, W, H);
        lg.setGlobalCompositeOperation("destination-out");
        Player p = world.player;
        double flicker = Math.sin(time * 9) * 2 + Math.sin(time * 23) * 1;
        lightAt(p.centerX() - cx, p.centerY() - cy, 92 + flicker);
        Level level = world.level;
        lightAt(level.entryX * T + 8 - cx, level.entryY * T - cy, 46 + flicker);
        lightAt(level.exitX * T + 8 - cx, level.exitY * T - cy, 56 + flicker);
        for (int[] t : terrain.torches) {
            lightAt(t[0] - cx, t[1] - cy, 58 + flicker);
        }
        for (Entity e : world.entities) {
            if (e.kind == Entity.Kind.BOMB) {
                lightAt(e.centerX() - cx, e.centerY() - cy, 26 + flicker * 2);
            } else if (e.kind == Entity.Kind.GEM) {
                lightAt(e.centerX() - cx, e.centerY() - cy, 14);
            }
        }
        for (double[] f : world.flashes) {
            lightAt(f[0] - cx, f[1] - cy, f[2] * (0.4 + f[3] / f[4]));
        }
        lg.setGlobalCompositeOperation("source-over");
        g.drawImage(light, 0, 0, W, H);
    }

    /** Clears darkness in rings that get clearer toward the middle. */
    private void lightAt(double x, double y, double radius) {
        if (x < -radius || y < -radius || x > W + radius || y > H + radius) {
            return;
        }
        double lx = x / LIGHT_SCALE, ly = y / LIGHT_SCALE, r = radius / LIGHT_SCALE;
        lg.setFillStyle("rgba(0,0,0,0.3)");
        for (int ring = 0; ring < 4; ring++) {
            lg.beginPath();
            lg.arc(lx, ly, r * (1 - ring * 0.2), 0, Math.PI * 2);
            lg.fill();
        }
    }

    // ---------------------------------------------------------------- heads-up display

    private void drawHud(World world) {
        Run run = world.run;
        rect(g, 0x0b0a10, 0, 0, W, 17);
        g.setGlobalAlpha(0.5);
        rect(g, 0x0b0a10, 0, 17, W, 1);
        g.setGlobalAlpha(1);
        // The cat's face, two pixels per pixel.
        HTMLCanvasElement face = cats[run.cat.ordinal()][STAND][0];
        g.drawImage(face, 8, 0, 8, 7, 3, 2, 16, 14);
        PixelFont.shadowed(g, run.cat.name, 22, 2, 1, "#f3ede4");
        int x = 22;
        for (int i = 0; i < run.maxHearts; i++) {
            g.drawImage(i < run.hearts ? heart[0] : heartEmpty, x + i * 8, 10);
        }
        x = 22 + Math.max(run.maxHearts * 8, PixelFont.width(run.cat.name, 1)) + 8;
        g.drawImage(yarn[0], x, 5);
        PixelFont.shadowed(g, String.valueOf(run.bombs), x + 11, 6, 1, "#ff8fb0");
        x += 26;
        g.drawImage(ropePile[0], x, 5);
        PixelFont.shadowed(g, String.valueOf(run.ropes), x + 11, 6, 1, "#e0c890");
        x += 26;
        g.drawImage(coin[0], x, 6);
        PixelFont.shadowed(g, String.valueOf(run.gold), x + 9, 6, 1, "#ffd24a");

        String stage = run.stageName() + " " + world.level.theme.title;
        PixelFont.shadowed(g, stage, W - 4 - PixelFont.width(stage, 1), 2, 1, "#c8c0b4");
        String clock = Run.clock(run.time);
        PixelFont.shadowed(g, clock, W - 4 - PixelFont.width(clock, 1), 10, 1, "#8a8478");
        String seed = "SEED " + run.seedText();
        g.setGlobalAlpha(0.7);
        PixelFont.shadowed(g, seed, W - 3 - PixelFont.width(seed, 1), H - 9, 1, "#8a8478");
        g.setGlobalAlpha(1);
    }

    private void panel(int x, int y, int w, int h) {
        g.setGlobalAlpha(0.88);
        rect(g, 0x0b0a10, x, y, w, h);
        g.setGlobalAlpha(1);
        rect(g, 0x5a4a3a, x, y, w, 1);
        rect(g, 0x5a4a3a, x, y + h - 1, w, 1);
        rect(g, 0x5a4a3a, x, y, 1, h);
        rect(g, 0x5a4a3a, x + w - 1, y, 1, h);
    }

    private void drawPause() {
        panel(W / 2 - 90, 60, 180, 84);
        PixelFont.centered(g, "PAUSED", W / 2, 70, 2, "#ffd24a");
        PixelFont.centered(g, "ESC / ENTER   KEEP GOING", W / 2, 96, 1, "#f3ede4");
        PixelFont.centered(g, "R             NEW RUN", W / 2, 108, 1, "#f3ede4");
        PixelFont.centered(g, "T             CHANGE CAT", W / 2, 120, 1, "#f3ede4");
    }

    private void drawCleared(Game game) {
        Run run = game.run;
        panel(W / 2 - 100, 46, 200, 112);
        int done = run.stage - 1;
        PixelFont.centered(g, Run.stageName(done) + " CLEARED!", W / 2, 56, 2, "#ffd24a");
        PixelFont.centered(g, "GOLD FOUND  " + (run.gold - run.stageGold), W / 2, 82, 1, "#f3ede4");
        PixelFont.centered(g, "STAGE TIME  " + Run.clock(run.time - run.stageTime), W / 2, 94, 1, "#f3ede4");
        PixelFont.centered(g, "TOTAL GOLD  " + run.gold, W / 2, 106, 1, "#f3ede4");
        Theme next = Theme.forStage(run.stage);
        String note = "NEXT: " + run.stageName() + " " + next.title;
        PixelFont.centered(g, note, W / 2, 122, 1, next != Theme.forStage(done) ? "#8fdc5a" : "#c8c0b4");
        if ((int) (time * 2) % 2 == 0) {
            PixelFont.centered(g, "PRESS JUMP", W / 2, 140, 1, "#8a8478");
        }
    }

    private void drawDead(Game game) {
        Run run = game.run;
        double appear = Math.min(1, game.screenTime * 3);
        g.setGlobalAlpha(appear);
        panel(W / 2 - 110, 36, 220, 140);
        g.drawImage(skull[0], W / 2 - 4, 44);
        PixelFont.centered(g, run.cat.name + " IS OUT OF LIVES", W / 2, 56, 1, "#ff8a8a");
        PixelFont.centered(g, "KILLED BY " + run.cause, W / 2, 70, 1, "#f3ede4");
        String depth = run.stageName() + " " + Theme.forStage(run.stage).title;
        int y = 88;
        String[][] rows = {
            {"DEPTH", depth}, {"GOLD", String.valueOf(run.gold)}, {"TIME", Run.clock(run.time)},
            {"KILLS", String.valueOf(run.kills)}, {"SEED", run.seedText()},
        };
        for (String[] row : rows) {
            PixelFont.shadowed(g, row[0], W / 2 - 90, y, 1, "#8a8478");
            PixelFont.shadowed(g, row[1], W / 2 + 90 - PixelFont.width(row[1], 1), y, 1, "#ffd24a");
            y += 11;
        }
        PixelFont.centered(g, "JUMP OR R: NEW RUN NOW", W / 2, y + 6, 1, (int) (time * 2) % 2 == 0 ? "#f3ede4" : "#c8c0b4");
        PixelFont.centered(g, "T: CHANGE CAT", W / 2, y + 18, 1, "#8a8478");
        g.setGlobalAlpha(1);
    }

    private void drawWon(Game game) {
        Run run = game.run;
        panel(W / 2 - 110, 40, 220, 130);
        PixelFont.centered(g, "YOU ESCAPED!", W / 2, 52, 2, "#ffd24a");
        PixelFont.centered(g, run.cat.name + " MADE IT OUT OF THE CAVES", W / 2, 76, 1, "#f3ede4");
        PixelFont.centered(g, "GOLD  " + run.gold, W / 2, 96, 1, "#ffd24a");
        PixelFont.centered(g, "TIME  " + Run.clock(run.time), W / 2, 108, 1, "#f3ede4");
        PixelFont.centered(g, "KILLS " + run.kills, W / 2, 120, 1, "#f3ede4");
        PixelFont.centered(g, "SEED  " + run.seedText(), W / 2, 132, 1, "#8a8478");
        PixelFont.centered(g, "PRESS JUMP", W / 2, 152, 1, "#c8c0b4");
    }

    // ---------------------------------------------------------------- title and cat select

    /** A real cave drifting past behind the title. */
    private void cave() {
        if (titleCave == null) {
            titleCave = new Terrain(LevelGen.generate(2024, 0));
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

    private void drawTitle() {
        cave();
        String title = "KITTY KRAWLER";
        int tw = PixelFont.width(title, 4);
        PixelFont.draw(g, title, W / 2 - tw / 2 + 2, 20, 4, "#3a1a10");
        PixelFont.draw(g, title, W / 2 - tw / 2, 18, 4, "#ffd24a");
        PixelFont.draw(g, title, W / 2 - tw / 2, 18, 4, "#ffd24a");
        PixelFont.centered(g, "A CAVE RUN WITH PUMA AND CLAUDE", W / 2, 52, 1, "#e0c890");
        boolean hop = (int) (time * 2) % 2 == 0;
        drawBig(CatType.PUMA, hop ? STAND : WALK_A, 34, 70 + (hop ? 0 : -2), 3, false);
        drawBig(CatType.CLAUDE, hop ? WALK_A : STAND, W - 34 - 48, 70 + (hop ? -2 : 0), 3, true);
        PixelFont.centered(g, "PUMA", 58, 112, 1, "#e0c890");
        PixelFont.centered(g, "CLAUDE", W - 58, 112, 1, "#ff9a3c");

        String[][] keys = {
            {"MOVE", "ARROWS / WASD"}, {"JUMP", "Z / K / SPACE"}, {"CLAW", "X / J"},
            {"YARN BOMB", "C / L"}, {"ROPE", "V / I"}, {"DOOR, CLIMB", "UP"},
            {"LOOK", "HOLD UP / DOWN"}, {"PAUSE", "ESC"}, {"NEW RUN", "R"},
        };
        int y = 70;
        for (String[] k : keys) {
            PixelFont.shadowed(g, k[0], W / 2 - 78, y, 1, "#8a8478");
            PixelFont.shadowed(g, k[1], W / 2 + 78 - PixelFont.width(k[1], 1), y, 1, "#f3ede4");
            y += 10;
        }
        PixelFont.centered(g, "GAMEPAD: A JUMP  X CLAW  B BOMB  Y ROPE", W / 2, y + 4, 1, "#8a8478");
        if ((int) (time * 2) % 2 == 0) {
            PixelFont.centered(g, "PRESS JUMP TO START", W / 2, H - 16, 1, "#ffd24a");
        }
    }

    private void drawSelect(Game game) {
        cave();
        PixelFont.centered(g, "CHOOSE YOUR CAT", W / 2, 12, 2, "#ffd24a");
        CatType[] all = CatType.values();
        for (int i = 0; i < all.length; i++) {
            CatType cat = all[i];
            boolean chosen = game.choice == i;
            int px = i == 0 ? 24 : W / 2 + 8, pw = W / 2 - 32, py = 36, ph = 150;
            panel(px, py, pw, ph);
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
            stat("HEARTS", cat.hearts, 6, px + 10, sy, pw - 20);
            stat("SPEED", (int) Math.round((cat.speed - 60) / 8), 6, px + 10, sy + 10, pw - 20);
            stat("JUMP", (int) Math.round((cat.jumpHeight - 28) / 4), 6, px + 10, sy + 20, pw - 20);
            stat("CLAWS", cat.claw * 3, 6, px + 10, sy + 30, pw - 20);
        }
        PixelFont.centered(g, "LEFT / RIGHT TO CHOOSE   JUMP TO DIVE IN", W / 2, H - 14, 1,
                (int) (time * 2) % 2 == 0 ? "#f3ede4" : "#c8c0b4");
    }

    private void stat(String name, int value, int max, int x, int y, int w) {
        PixelFont.shadowed(g, name, x, y, 1, "#8a8478");
        int bx = x + w - max * 8;
        for (int i = 0; i < max; i++) {
            rect(g, i < value ? 0xffd24a : 0x3a3440, bx + i * 8, y + 1, 6, 5);
        }
    }

    /** The image the HUD and title use for a cat, for anything else that wants it. */
    CanvasImageSource catImage(CatType cat) {
        return cats[cat.ordinal()][STAND][0];
    }
}
