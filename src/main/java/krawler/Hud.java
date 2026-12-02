package krawler;

import static krawler.Painter.css;
import static krawler.Painter.rect;

import java.util.ArrayList;
import java.util.List;
import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.html.HTMLCanvasElement;

/**
 * Everything drawn over the cave: the bar along the top (health, level, supplies, the clock and
 * the difficulty), the items held, the objective, the boss's health, item pickups and
 * announcements, and the pause, stage-cleared and end-of-run screens.
 */
final class Hud {
    static final int W = Renderer.W, H = Renderer.H;
    /** Item icons in the HUD: size and spacing. */
    static final int ICON = 12, SLOT = 14;

    private final CanvasRenderingContext2D g;
    private final HTMLCanvasElement face0, face1, yarn, rope, coin, skull;
    private final HTMLCanvasElement[] icons = new HTMLCanvasElement[Item.values().length];
    /** Where each item sits in the HUD this frame, for hovering: x, y, item ordinal. */
    private final List<int[]> slots = new ArrayList<>();
    /** The items row, painted when the items change: for which run, and its kinds and total then. */
    private HTMLCanvasElement strip;
    private Run stripRun;
    private int stripKinds, stripTotal;
    /** The mouse over the canvas, in game pixels, or negative when away. */
    int mouseX = -1, mouseY = -1;
    private double time;
    /** A note from the game itself, like switching to fast quality, and how long it stays. */
    private String notice;
    private double noticeTime;

    Hud(CanvasRenderingContext2D g, HTMLCanvasElement[] faces, HTMLCanvasElement yarn, HTMLCanvasElement rope,
            HTMLCanvasElement coin, HTMLCanvasElement skull) {
        this.g = g;
        face0 = faces[0];
        face1 = faces[1];
        this.yarn = yarn;
        this.rope = rope;
        this.coin = coin;
        this.skull = skull;
        for (Item item : Item.values()) {
            icons[item.ordinal()] = Painter.paint(item.icon, (c, x, y) -> Item.color(c), false, false);
        }
    }

    HTMLCanvasElement icon(Item item) {
        return icons[item.ordinal()];
    }

    // ---------------------------------------------------------------- in play

    /** Moves the HUD's own clock on, for blinking. */
    void tick(double dt) {
        time += dt;
        noticeTime -= dt;
    }

    /** Shows a note from the game for a few seconds, over every screen. */
    void notice(String text) {
        notice = text;
        noticeTime = 6;
    }

    void drawNotice() {
        if (notice == null || noticeTime <= 0) {
            return;
        }
        g.setGlobalAlpha(Math.min(1, noticeTime));
        int w = PixelFont.width(notice, 1) + 12;
        panel(W / 2 - w / 2, H - 38, w, 13, 0x8a7a3a);
        PixelFont.centered(g, notice, W / 2, H - 35, 1, "#ffd24a");
        g.setGlobalAlpha(1);
    }

    /** The frame rate, small, in the bottom left corner. */
    void drawFps(int fps) {
        String text = fps + " FPS";
        g.setGlobalAlpha(0.7);
        rect(g, 0x0b0a10, 1, H - 11, PixelFont.width(text, 1) + 5, 11);
        g.setGlobalAlpha(1);
        PixelFont.shadowed(g, text, 3, H - 9, 1, fps >= 55 ? "#8fdc5a" : fps >= 40 ? "#ffd24a" : "#ff6a6a");
    }

    /** The HUD during play; between stages only the bar and items, as the run has moved on. */
    void drawPlay(World world, boolean playing) {
        Run run = world.run;
        topBar(run);
        int bottom = items(run.collected, run, 3, 20, W - 140);
        if (!playing) {
            return;
        }
        objective(world, Math.max(bottom, 20));
        boss(world);
        banner(world);
        announcement(world);
        String seed = "SEED " + run.seedText();
        g.setGlobalAlpha(0.6);
        PixelFont.shadowed(g, seed, W - 3 - PixelFont.width(seed, 1), H - 9, 1, "#8a8478");
        g.setGlobalAlpha(1);
        tooltip(run);
    }

    private void topBar(Run run) {
        rect(g, 0x0b0a10, 0, 0, W, 18);
        g.setGlobalAlpha(0.5);
        rect(g, 0x0b0a10, 0, 18, W, 1);
        g.setGlobalAlpha(1);
        // The cat's face, two pixels per pixel.
        g.drawImage(run.cat == CatType.CLAUDE ? face0 : face1, 8, 0, 8, 7, 3, 2, 16, 14);
        String name = run.cat.name + " LV " + run.level;
        PixelFont.shadowed(g, name, 22, 2, 1, "#f3ede4");

        // Health, with the shield on top in blue, and experience as a thin line under it.
        int bx = 22, by = 10, bw = 74;
        double max = run.maxHealth() + run.maxShield();
        rect(g, 0x3a1a20, bx, by, bw, 5);
        int hw = (int) Math.round(bw * run.health / max);
        int sw = (int) Math.round(bw * run.shield / max);
        boolean low = run.health < run.maxHealth() * 0.3;
        rect(g, low && (int) (time * 4) % 2 == 0 ? 0xff5a5a : 0x5ad05a, bx, by, hw, 5);
        rect(g, 0xffffff, bx, by, hw, 1);
        if (sw > 0) {
            rect(g, 0x6ab8ff, bx + hw, by, sw, 5);
        }
        rect(g, 0x1a2a3a, bx, by + 6, bw, 1);
        rect(g, 0x8ad8ff, bx, by + 6, (int) (bw * run.xp / Run.xpToNext(run.level)), 1);
        String hp = (int) Math.ceil(run.health + run.shield) + "/" + (int) Math.round(max);
        PixelFont.shadowed(g, hp, bx + bw + 4, 9, 1, low ? "#ff8a8a" : "#c8f0c8");

        int x = 146;
        g.drawImage(yarn, x, 5);
        PixelFont.shadowed(g, String.valueOf(run.bombs), x + 11, 6, 1, "#ff8fb0");
        x += 26;
        g.drawImage(rope, x, 5);
        PixelFont.shadowed(g, String.valueOf(run.ropes), x + 11, 6, 1, "#e0c890");
        x += 26;
        g.drawImage(coin, x, 6);
        PixelFont.shadowed(g, "$" + run.gold, x + 9, 6, 1, "#ffd24a");

        difficulty(run, W - 112, 2, 108);
    }

    /**
     * The difficulty's name over a bar filling toward the next one, with the clock beside the
     * bar. The name gets the whole line, so even I'M COMING FOR YOU clears the gold.
     */
    private void difficulty(Run run, int x, int y, int w) {
        double c = run.coefficient();
        int label = Difficulty.label(c);
        String name = Difficulty.LABELS[label];
        PixelFont.shadowed(g, name, x + w - PixelFont.width(name, 1), y, 1, css(Difficulty.COLORS[label]));
        String clock = Run.clock(run.time);
        int cw = PixelFont.width(clock, 1);
        PixelFont.shadowed(g, clock, x + w - cw, y + 9, 1, "#f3ede4");
        int bw = w - cw - 4, by = y + 11;
        int next = Difficulty.COLORS[Math.min(Difficulty.COLORS.length - 1, label + 1)];
        rect(g, Painter.mix(next, 0, 0.7), x, by, bw, 4);
        rect(g, Difficulty.COLORS[label], x, by, (int) (bw * Difficulty.progress(c)), 4);
        // A tick for each label still to come keeps the bar reading as a ladder of steps.
        for (int i = 1; i < 4; i++) {
            rect(g, 0x0b0a10, x + i * bw / 4, by, 1, 4);
        }
    }

    /**
     * The items held, with how many of each; returns the y below the last row. The row is painted
     * into a canvas of its own whenever the items change, and copied whole every frame between.
     */
    private int items(List<Item> items, Run run, int x0, int y0, int width) {
        int perRow = Math.max(1, width / SLOT);
        int total = run.itemTotal();
        if (run != stripRun || items.size() != stripKinds || total != stripTotal) {
            stripRun = run;
            stripKinds = items.size();
            stripTotal = total;
            slots.clear();
            strip = null;
            if (!items.isEmpty()) {
                int rows = (items.size() - 1) / perRow + 1;
                strip = Painter.canvas(Math.min(items.size(), perRow) * SLOT + 2, rows * SLOT + 2);
                CanvasRenderingContext2D c = Painter.context(strip);
                for (int i = 0; i < items.size(); i++) {
                    Item item = items.get(i);
                    int x = (i % perRow) * SLOT, y = (i / perRow) * SLOT;
                    slot(c, item, run.count(item), x + 1, y + 1);
                    slots.add(new int[] {x0 + x, y0 + y, item.ordinal()});
                }
            }
        }
        if (strip != null) {
            g.drawImage(strip, x0 - 1, y0 - 1);
        }
        return items.isEmpty() ? y0 : y0 + ((items.size() - 1) / perRow + 1) * SLOT;
    }

    /** One item icon on a dark tile edged in its tier's color, with its count. */
    void slot(Item item, int count, int x, int y) {
        slot(g, item, count, x, y);
    }

    private void slot(CanvasRenderingContext2D g, Item item, int count, int x, int y) {
        double alpha = g.getGlobalAlpha();
        g.setGlobalAlpha(alpha * 0.75);
        rect(g, 0x0b0a10, x - 1, y - 1, ICON + 2, ICON + 2);
        g.setGlobalAlpha(alpha);
        rect(g, item.tier.color, x - 1, y + ICON, ICON + 2, 1);
        g.drawImage(icon(item), x, y);
        if (count > 1) {
            String n = String.valueOf(count);
            PixelFont.tiny(g, n, x + ICON - PixelFont.tinyWidth(n), y + ICON - 4, "#ffffff");
        }
    }

    private void objective(World world, int y) {
        Run run = world.run;
        String stage = run.stageName() + "  " + world.level.theme.title;
        PixelFont.shadowed(g, stage, W - 4 - PixelFont.width(stage, 1), y + 2, 1, "#c8c0b4");
        String goal;
        String color = "#f3ede4";
        Objective flap = world.flap;
        if (world.level.arena) {
            goal = world.won ? "YOU WON!" : "BEAT THE BIG DOG";
            color = "#ff9a7a";
        } else if (flap.state == Objective.State.IDLE) {
            goal = "FIND THE CAT FLAP";
        } else if (flap.charging()) {
            int percent = (int) (flap.charge * 100);
            if (!world.catNearFlap() && !world.player.dead()) {
                goal = "STAY NEAR THE CAT FLAP!";
                color = (int) (time * 4) % 2 == 0 ? "#ff6a6a" : "#ffb0b0";
            } else if (flap.charge >= 1 && world.bossAlive()) {
                goal = "BEAT " + world.boss.title;
                color = "#ff9a7a";
            } else {
                goal = "CHARGING CAT FLAP " + percent + "%";
                color = "#ffd24a";
            }
            int bw = 108, bx = W - 4 - bw, by = y + 20;
            rect(g, 0x2a2410, bx, by, bw, 3);
            rect(g, 0xffd24a, bx, by, (int) (bw * flap.charge), 3);
        } else {
            goal = "GO THROUGH THE CAT FLAP";
            color = (int) (time * 3) % 2 == 0 ? "#8fdc5a" : "#c8f0a0";
        }
        PixelFont.shadowed(g, goal, W - 4 - PixelFont.width(goal, 1), y + 11, 1, color);
    }

    private void boss(World world) {
        Boss b = world.boss;
        if (b == null || b.dead) {
            return;
        }
        int bw = 180, bx = W / 2 - bw / 2, by = H - 12;
        PixelFont.centered(g, b.title, W / 2, by - 10, 1, "#ff9a7a");
        rect(g, 0x0b0a10, bx - 1, by - 1, bw + 2, 7);
        rect(g, 0x4a1418, bx, by, bw, 5);
        rect(g, 0xe0403a, bx, by, (int) (bw * Math.max(0, b.hp) / b.maxHp), 5);
        rect(g, 0xff9a8a, bx, by, (int) (bw * Math.max(0, b.hp) / b.maxHp), 1);
    }

    /** The item just picked up: its icon, name and what it does. */
    private void banner(World world) {
        if (world.banner == null || world.bannerTime <= 0) {
            return;
        }
        Item item = world.banner;
        double fade = Math.min(1, world.bannerTime * 2);
        int bw = Math.max(PixelFont.width(item.effect, 1), PixelFont.width(item.title, 1)) + 46;
        int bx = W / 2 - bw / 2, by = H - (world.bossAlive() ? 60 : 44);
        g.setGlobalAlpha(fade);
        panel(bx, by, bw, 32, item.tier.color);
        g.drawImage(icon(item), bx + 6, by + 4, ICON * 2, ICON * 2);
        PixelFont.shadowed(g, item.title, bx + 38, by + 7, 1, css(item.tier.color));
        PixelFont.shadowed(g, item.effect, bx + 38, by + 18, 1, "#f3ede4");
        g.setGlobalAlpha(1);
    }

    private void announcement(World world) {
        if (world.message == null || world.messageTime <= 0) {
            return;
        }
        double fade = Math.min(1, world.messageTime * 1.5);
        g.setGlobalAlpha(fade);
        int scale = PixelFont.width(world.message, 2) < W - 16 ? 2 : 1;
        PixelFont.centered(g, world.message, W / 2, 62, scale, css(world.messageColor));
        g.setGlobalAlpha(1);
    }

    /** What an item does, when the mouse rests on it. */
    private void tooltip(Run run) {
        for (int[] s : slots) {
            if (mouseX >= s[0] - 1 && mouseX < s[0] + ICON + 1 && mouseY >= s[1] - 1 && mouseY < s[1] + ICON + 1) {
                Item item = Item.values()[s[2]];
                String head = item.title + (run.count(item) > 1 ? " X" + run.count(item) : "");
                int tw = Math.max(PixelFont.width(head, 1), PixelFont.width(item.effect, 1)) + 10;
                int tx = Math.min(W - tw - 2, s[0]), ty = s[1] + ICON + 4;
                panel(tx, ty, tw, 26, item.tier.color);
                PixelFont.shadowed(g, head, tx + 5, ty + 5, 1, css(item.tier.color));
                PixelFont.shadowed(g, item.effect, tx + 5, ty + 15, 1, "#f3ede4");
                return;
            }
        }
    }

    // ---------------------------------------------------------------- screens

    void panel(int x, int y, int w, int h, int edge) {
        double alpha = g.getGlobalAlpha();
        g.setGlobalAlpha(alpha * 0.9);
        rect(g, 0x0b0a10, x, y, w, h);
        g.setGlobalAlpha(alpha);
        rect(g, edge, x, y, w, 1);
        rect(g, edge, x, y + h - 1, w, 1);
        rect(g, edge, x, y, 1, h);
        rect(g, edge, x + w - 1, y, 1, h);
    }

    void drawPause(Game game) {
        Run run = game.run;
        Bindings keys = game.bindings;
        int rows = Math.max(1, (run.collected.size() + Game.PAUSE_COLUMNS - 1) / Game.PAUSE_COLUMNS);
        int pw = 300, ph = 116 + rows * SLOT, px = W / 2 - pw / 2, py = (H - ph) / 2 + 8;
        panel(px, py, pw, ph, 0x5a4a3a);
        PixelFont.centered(g, "PAUSED", W / 2, py + 8, 2, "#ffd24a");
        String stats = "LV " + run.level + "   DAMAGE " + Math.round(run.damage()) + "   CRIT "
                + Math.round(Math.min(1, run.stats.crit) * 100) + "%   SPEED " + Math.round(run.speed());
        PixelFont.centered(g, stats, W / 2, py + 28, 1, "#c8c0b4");
        List<Item> items = run.collected;
        int gx = W / 2 - Game.PAUSE_COLUMNS * SLOT / 2, gy = py + 42;
        if (items.isEmpty()) {
            PixelFont.centered(g, "NO ITEMS YET", W / 2, gy + 6, 1, "#8a8478");
            PixelFont.centered(g, "PRESS " + keys.label(Input.Button.UP) + " AT A CHEST TO BUY ONE", W / 2, gy + 18, 1,
                    "#8a8478");
        }
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            int x = gx + (i % Game.PAUSE_COLUMNS) * SLOT, y = gy + (i / Game.PAUSE_COLUMNS) * SLOT;
            slot(item, run.count(item), x, y);
            if (i == game.pick) {
                int k = (int) (time * 4) % 2 == 0 ? 0xffd24a : 0xffffff;
                rect(g, k, x - 2, y - 2, ICON + 4, 1);
                rect(g, k, x - 2, y + ICON + 1, ICON + 4, 1);
                rect(g, k, x - 2, y - 2, 1, ICON + 4);
                rect(g, k, x + ICON + 1, y - 2, 1, ICON + 4);
            }
        }
        if (!items.isEmpty()) {
            Item item = items.get(Math.min(game.pick, items.size() - 1));
            int iy = gy + ((items.size() - 1) / Game.PAUSE_COLUMNS + 1) * SLOT + 6;
            String head = item.title + "  X" + run.count(item) + "  " + item.tier.title;
            PixelFont.centered(g, head, W / 2, iy, 1, css(item.tier.color));
            PixelFont.centered(g, item.effect, W / 2, iy + 11, 1, "#f3ede4");
            PixelFont.centered(g, keys.moveText(30) + ": LOOK AT YOUR ITEMS", W / 2, iy + 24, 1, "#5a5448");
        }
        hints(new String[][] {
            {keys.label(Input.Button.START), "PLAY"}, {keys.label(Input.Button.JUMP), "CONTROLS"},
            {keys.label(Input.Button.CLAW), "SETTINGS"}, {keys.label(Input.Button.RESTART), "NEW RUN"}, {keys.label(Input.Button.BACK), "CAT"},
            {keys.label(Input.Button.MUTE), "SOUND"},
        }, py + ph - 14, pw - 16);
    }

    /** Key hints in a line, centered, as many as fit in the width. */
    private void hints(String[][] rows, int y, int width) {
        int gap = 12, total = -gap, count = 0;
        for (String[] row : rows) {
            int w = PixelFont.width(row[0], 1) + 5 + PixelFont.width(row[1], 1);
            if (total + gap + w > width) {
                break;
            }
            total += gap + w;
            count++;
        }
        int x = W / 2 - total / 2;
        for (int i = 0; i < count; i++) {
            String[] row = rows[i];
            PixelFont.shadowed(g, row[0], x, y, 1, "#ffd24a");
            PixelFont.shadowed(g, row[1], x + PixelFont.width(row[0], 1) + 5, y, 1, "#f3ede4");
            x += PixelFont.width(row[0], 1) + 5 + PixelFont.width(row[1], 1) + gap;
        }
    }

    void drawCleared(Game game) {
        Run run = game.run;
        Bindings keys = game.bindings;
        int done = run.stage - 1;
        panel(W / 2 - 110, 40, 220, 124, 0x5a4a3a);
        PixelFont.centered(g, Run.stageName(done) + " CLEARED!", W / 2, 50, 2, "#ffd24a");
        String[][] rows = {
            {"STAGE TIME", Run.clock(run.time - run.stageTime)}, {"GOLD FOUND", String.valueOf(run.goldEarned - run.stageGold)},
            {"LEVEL", String.valueOf(run.level)}, {"ITEMS", String.valueOf(run.itemTotal())},
        };
        int y = 74;
        for (String[] row : rows) {
            PixelFont.shadowed(g, row[0], W / 2 - 86, y, 1, "#8a8478");
            PixelFont.shadowed(g, row[1], W / 2 + 86 - PixelFont.width(row[1], 1), y, 1, "#f3ede4");
            y += 11;
        }
        Theme next = Theme.forStage(run.stage);
        PixelFont.centered(g, "NEXT: " + run.stageName() + "  " + next.title, W / 2, y + 6, 1,
                run.stage == Run.FINAL ? "#ff9a7a" : "#8fdc5a");
        int label = Difficulty.label(run.coefficient());
        PixelFont.centered(g, "DIFFICULTY: " + Difficulty.LABELS[label], W / 2, y + 18, 1, css(Difficulty.COLORS[label]));
        if ((int) (time * 2) % 2 == 0) {
            PixelFont.centered(g, "PRESS " + keys.label(Input.Button.JUMP), W / 2, y + 32, 1, "#8a8478");
        }
    }

    /** The end of a run, won or lost: how it went, and everything collected. */
    void drawSummary(Game game, boolean won) {
        Run run = game.run;
        Bindings keys = game.bindings;
        double appear = Math.min(1, game.screenTime * 3);
        g.setGlobalAlpha(appear);
        int pw = 300, ph = 196, px = W / 2 - pw / 2, py = 10;
        panel(px, py, pw, ph, won ? 0xffd24a : 0x7a3a3a);
        if (won) {
            PixelFont.centered(g, "YOU WON!", W / 2, py + 8, 2, "#ffd24a");
            PixelFont.centered(g, run.cat.name + " BEAT THE BIG DOG AND ESCAPED", W / 2, py + 28, 1, "#f3ede4");
        } else {
            g.drawImage(skull, W / 2 - 4, py + 6);
            PixelFont.centered(g, run.cat.name + "'S RUN IS OVER", W / 2, py + 17, 1, "#ff8a8a");
            PixelFont.centered(g, "KILLED BY " + run.cause, W / 2, py + 28, 1, "#f3ede4");
        }
        String[][] rows = {
            {"TIME", Run.clock(run.time)}, {"STAGE", won ? "ALL 7" : (run.stage + 1) + " " + Theme.forStage(run.stage).title},
            {"LEVEL", String.valueOf(run.level)}, {"KILLS", String.valueOf(run.kills)},
        };
        int y = py + 44;
        for (int i = 0; i < rows.length; i++) {
            int cx = i % 2 == 0 ? px + 14 : W / 2 + 8, cw = pw / 2 - 22;
            int ry = y + (i / 2) * 11;
            PixelFont.shadowed(g, rows[i][0], cx, ry, 1, "#8a8478");
            String value = rows[i][1];
            PixelFont.shadowed(g, value, cx + cw - PixelFont.width(value, 1), ry, 1, "#ffd24a");
        }
        // Gold and the difficulty share a centered line: the difficulty's name can be long.
        int label = Difficulty.label(run.coefficient());
        String[] parts = {"GOLD ", String.valueOf(run.goldEarned), "   DIFFICULTY ", Difficulty.LABELS[label]};
        String[] colors = {"#8a8478", "#ffd24a", "#8a8478", css(Difficulty.COLORS[label])};
        int lx = W / 2 - PixelFont.width(String.join("", parts), 1) / 2;
        for (int i = 0; i < parts.length; i++) {
            PixelFont.shadowed(g, parts[i], lx, y + 22, 1, colors[i]);
            lx += PixelFont.width(parts[i], 1) + 1;
        }
        y += 40;
        PixelFont.centered(g, "ITEMS (" + run.itemTotal() + ")", W / 2, y, 1, "#c8c0b4");
        List<Item> items = run.collected;
        int perRow = 18;
        int gx = W / 2 - Math.min(items.size(), perRow) * SLOT / 2;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            slot(item, run.count(item), gx + (i % perRow) * SLOT + 1, y + 11 + (i / perRow) * SLOT);
        }
        if (items.isEmpty()) {
            PixelFont.centered(g, "NONE", W / 2, y + 13, 1, "#5a5448");
        }
        PixelFont.centered(g, "SEED " + run.seedText(), W / 2, py + ph - 32, 1, "#5a5448");
        String again = keys.label(Input.Button.JUMP) + " OR " + keys.label(Input.Button.RESTART) + ": NEW RUN";
        PixelFont.centered(g, again, W / 2, py + ph - 20, 1, (int) (time * 2) % 2 == 0 ? "#f3ede4" : "#c8c0b4");
        PixelFont.centered(g, keys.label(Input.Button.BACK) + ": CHANGE CAT", W / 2, py + ph - 10, 1, "#8a8478");
        g.setGlobalAlpha(1);
    }

    // ---------------------------------------------------------------- settings

    /**
     * The settings screen: each setting with its value, and DONE. Over the paused cave it sits to
     * the left, so the cat and its light show beside it as the brightness changes.
     */
    void drawSettings(SettingsMenu menu, Bindings keys, boolean overPlay) {
        Settings settings = menu.settings;
        int pw = 196, ph = 120, px = overPlay ? 6 : W / 2 - pw / 2, py = overPlay ? 26 : 40;
        panel(px, py, pw, ph, 0x5a4a3a);
        PixelFont.centered(g, "SETTINGS", px + pw / 2, py + 6, 2, "#ffd24a");
        int y = py + 28;
        boolean blink = (int) (time * 4) % 2 == 0;
        for (int r = 0; r < SettingsMenu.ROWS.length; r++) {
            boolean here = menu.row == r;
            int rowY = y + r * 13;
            if (here) {
                rect(g, 0x3a3020, px + 4, rowY - 2, pw - 8, 11);
                outline(px + 4, rowY - 2, pw - 8, 11, blink ? 0xffd24a : 0xfff0b0);
            }
            String color = here ? "#ffffff" : "#c8c0b4";
            if (r == SettingsMenu.DONE) {
                PixelFont.centered(g, SettingsMenu.ROWS[r], px + pw / 2, rowY, 1, color);
                continue;
            }
            PixelFont.shadowed(g, SettingsMenu.ROWS[r], px + 9, rowY, 1, here ? "#ffd24a" : "#c8c0b4");
            String value = menu.value(r);
            int right = px + pw - 10;
            if (here) {
                value = "< " + value + " >";
            }
            PixelFont.shadowed(g, value, right - PixelFont.width(value, 1), rowY, 1, color);
            if (r == SettingsMenu.BRIGHTNESS) {
                // The steps, as a little bar between the name and the value.
                int bx = px + 76;
                for (int i = 0; i < Settings.BRIGHTNESS_STEPS; i++) {
                    rect(g, i <= settings.brightness ? 0xffd24a : 0x3a3440, bx + i * 5, rowY + 1, 4, 5);
                }
            }
        }
        PixelFont.centered(g, menu.help(), px + pw / 2, py + ph - 24, 1, "#8a8478");
        String hint = keys.label(Input.Button.JUMP) + ": NEXT   " + keys.label(Input.Button.START) + ": DONE";
        PixelFont.centered(g, hint, px + pw / 2, py + ph - 12, 1, "#5a5448");
    }

    // ---------------------------------------------------------------- controls

    /** The controls screen: every action with its keys and gamepad button, and the cursor. */
    void drawControls(ControlsMenu menu) {
        Bindings keys = menu.bindings;
        g.setGlobalAlpha(0.6);
        rect(g, 0x05040a, 0, 0, W, H);
        g.setGlobalAlpha(1);
        int px = 4, py = 3, pw = W - 8, ph = H - 6;
        panel(px, py, pw, ph, 0x5a4a3a);
        PixelFont.centered(g, "CONTROLS", W / 2, py + 5, 2, "#ffd24a");
        // Columns: the action, the key slots, the gamepad button.
        int nameX = px + 8, colW = 74, firstX = px + 72;
        int top = py + 24;
        for (int c = 0; c <= ControlsMenu.PAD; c++) {
            String head = c == ControlsMenu.PAD ? "GAMEPAD" : "KEY " + (c + 1);
            PixelFont.shadowed(g, head, firstX + c * colW + 3, top, 1, "#8a8478");
        }
        int rowH = 10, y0 = top + 11;
        for (int r = 0; r < ControlsMenu.ACTIONS.length; r++) {
            Input.Button b = ControlsMenu.ACTIONS[r];
            int y = y0 + r * rowH;
            boolean rowPicked = menu.row == r;
            PixelFont.shadowed(g, b.title, nameX, y + 1, 1, rowPicked ? "#ffd24a" : "#c8c0b4");
            for (int c = 0; c <= ControlsMenu.PAD; c++) {
                int x = firstX + c * colW;
                boolean here = rowPicked && menu.col == c;
                String text;
                if (here && menu.listening) {
                    text = (int) (time * 4) % 2 == 0 ? (c == ControlsMenu.PAD ? "PRESS BUTTON" : "PRESS A KEY") : "";
                } else if (c == ControlsMenu.PAD) {
                    text = keys.padLabel(b);
                } else {
                    String k = keys.key(b, c);
                    text = k == null ? "" : Bindings.keyName(k).toUpperCase();
                }
                if (here) {
                    rect(g, menu.listening ? 0x5a3a10 : 0x3a3020, x - 1, y - 1, colW - 2, rowH);
                    outline(x - 1, y - 1, colW - 2, rowH, (int) (time * 4) % 2 == 0 ? 0xffd24a : 0xfff0b0);
                }
                String color = here ? "#ffffff" : c == ControlsMenu.PAD ? "#a8c8e8" : "#f3ede4";
                PixelFont.shadowed(g, text.isEmpty() && !here ? "-" : text, x + 3, y + 1, 1,
                        text.isEmpty() ? "#3a3440" : color);
            }
        }
        // Reset and done, under the table.
        int by = y0 + ControlsMenu.LAST * rowH + 4;
        String[] buttons = {"RESET TO DEFAULTS", "DONE"};
        int[] bx = {W / 2 - 110, W / 2 + 40};
        for (int i = 0; i < buttons.length; i++) {
            int w = PixelFont.width(buttons[i], 1) + 12;
            boolean here = menu.row == ControlsMenu.LAST && menu.col == i;
            rect(g, here ? 0x3a3020 : 0x1a1820, bx[i], by, w, 11);
            outline(bx[i], by, w, 11, here ? ((int) (time * 4) % 2 == 0 ? 0xffd24a : 0xfff0b0) : 0x5a4a3a);
            PixelFont.shadowed(g, buttons[i], bx[i] + 6, by + 2, 1, here ? "#ffffff" : "#c8c0b4");
        }
        // What just happened, or what to do.
        String line;
        String color;
        if (menu.listening) {
            Input.Button b = ControlsMenu.ACTIONS[menu.row];
            int left = (int) Math.ceil(ControlsMenu.WAIT - menu.waited);
            line = menu.col == ControlsMenu.PAD ? "PRESS A GAMEPAD BUTTON FOR " + b.title + "  (" + left + ")"
                    : "PRESS A KEY FOR " + b.title + "   ESC: CANCEL  (" + left + ")";
            color = "#ffd24a";
        } else if (!menu.message.isEmpty()) {
            line = menu.message;
            color = menu.refused ? "#ff8a8a" : "#8fdc5a";
        } else {
            line = "STICK MOVES TOO.  KEYS ON TWO ACTIONS SWAP.";
            color = "#5a5448";
        }
        PixelFont.centered(g, line, W / 2, by + 15, 1, color);
        PixelFont.centered(g, "KEYBOARD: ARROWS MOVE  ENTER CHANGE  DELETE CLEAR  ESC BACK", W / 2, py + ph - 20, 1,
                "#8a8478");
        PixelFont.centered(g, "GAMEPAD: D-PAD MOVE  A CHANGE  Y CLEAR  B BACK", W / 2, py + ph - 10, 1, "#8a8478");
    }

    private void outline(int x, int y, int w, int h, int color) {
        rect(g, color, x, y, w, 1);
        rect(g, color, x, y + h - 1, w, 1);
        rect(g, color, x, y, 1, h);
        rect(g, color, x + w - 1, y, 1, h);
    }
}
