package krawler;

import static krawler.Painter.hash;
import static krawler.Painter.mix;
import static krawler.Painter.rect;

import java.util.ArrayList;
import java.util.List;
import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.html.HTMLCanvasElement;

/**
 * Paints a stage's tiles and the cave wall behind them into two big canvases, once, and touches
 * up just the tiles a bomb changes. Also picks where the wall torches hang.
 */
final class Terrain {
    static final int T = Tile.SIZE;

    final Level level;
    final HTMLCanvasElement tiles, back;
    private final CanvasRenderingContext2D g, bg;
    /** Torch positions in pixels: x, y of the flame. */
    final List<int[]> torches = new ArrayList<>();

    /**
     * Paints a level. The wall behind is shown at {@code backLight} of its full brightness: in the
     * caves it is darkened here, once, so frames can copy it without blending.
     */
    Terrain(Level level, double backLight) {
        this.level = level;
        tiles = Painter.canvas(level.w * T, level.h * T);
        back = Painter.canvas(level.w * T, level.h * T);
        g = Painter.context(tiles);
        bg = Painter.context(back);
        paintBack();
        if (backLight < 1) {
            bg.setGlobalAlpha(1 - backLight);
            rect(bg, 0x000000, 0, 0, level.w * T, level.h * T);
            bg.setGlobalAlpha(1);
        }
        for (int y = 0; y < level.h; y++) {
            for (int x = 0; x < level.w; x++) {
                paintTile(x, y);
            }
        }
        level.changed.clear();
        placeTorches();
    }

    /** Repaints tiles that changed, and their neighbours, whose edges depend on them. */
    void refresh() {
        if (level.changed.isEmpty()) {
            return;
        }
        List<Integer> dirty = new ArrayList<>(level.changed);
        level.changed.clear();
        boolean[] done = new boolean[level.w * level.h];
        for (int index : dirty) {
            int cx = index % level.w, cy = index / level.w;
            for (int y = cy - 1; y <= cy + 1; y++) {
                for (int x = cx - 1; x <= cx + 1; x++) {
                    if (level.inside(x, y) && !done[x + y * level.w]) {
                        done[x + y * level.w] = true;
                        paintTile(x, y);
                    }
                }
            }
        }
    }

    private void placeTorches() {
        for (int y = 2; y < level.h - 2; y++) {
            for (int x = 1; x < level.w - 1; x++) {
                boolean spot = level.get(x, y) == Tile.AIR && level.get(x, y + 1) == Tile.AIR
                        && level.solid(x, y + 2) && level.get(x, y - 1) == Tile.AIR;
                if (spot && hash(x, y, (int) level.seed) % 38 == 0) {
                    torches.add(new int[] {x * T + 8, y * T + 9});
                }
            }
        }
    }

    // ---------------------------------------------------------------- the wall behind

    private void paintBack() {
        Theme th = level.theme;
        rect(bg, th.back, 0, 0, level.w * T, level.h * T);
        // Big rough stones in the wall, offset row to row like a dry stone wall.
        for (int y = 0; y < level.h * 2; y++) {
            int off = (y % 2) * 12;
            for (int x = -1; x < level.w * 2 / 1.5; x++) {
                int px = x * 24 + off, py = y * 8;
                int h = hash(x, y, 7);
                int w = 20 + h % 4;
                int stone = mix(th.back, th.backDark, 0.15 + (h % 5) * 0.08);
                rect(bg, stone, px + 1, py + 1, w - 2, 6);
                rect(bg, th.backDark, px, py + 7, w, 1);
                rect(bg, th.backDark, px + w - 1, py, 1, 8);
                rect(bg, mix(stone, 0xffffff, 0.06), px + 1, py + 1, w - 3, 1);
            }
        }
        for (int i = 0; i < level.w * level.h / 3; i++) {
            int h = hash(i, 3, 11);
            rect(bg, th.backDark, h % (level.w * T), (h / 997) % (level.h * T), 2, 1);
        }
    }

    // ---------------------------------------------------------------- tiles

    private void paintTile(int x, int y) {
        int px = x * T, py = y * T;
        g.clearRect(px, py, T, T);
        byte t = level.get(x, y);
        Theme th = level.theme;
        switch (t) {
            case Tile.DIRT, Tile.GOLD, Tile.GEM -> {
                dirt(x, y, px, py);
                if (t == Tile.GOLD) {
                    for (int i = 0; i < 3; i++) {
                        int h = hash(x, y, 40 + i);
                        int gx = px + 3 + h % 9, gy = py + 4 + (h / 16) % 8;
                        rect(g, 0xb88a1e, gx, gy, 3, 2);
                        rect(g, 0xffd24a, gx, gy, 2, 1);
                    }
                } else if (t == Tile.GEM) {
                    int[] colors = {0x44d878, 0x4a8ef0, 0xf04a5a};
                    int color = colors[hash(x, y, 5) % 3];
                    int gx = px + 5, gy = py + 6;
                    rect(g, mix(color, 0, 0.4), gx, gy, 6, 5);
                    rect(g, color, gx + 1, gy, 4, 4);
                    rect(g, 0xffffff, gx + 1, gy + 1, 1, 1);
                }
            }
            case Tile.STONE -> stone(x, y, px, py, th.stone, th.stoneLight);
            case Tile.BEDROCK -> stone(x, y, px, py, mix(th.stone, 0x101018, 0.55), mix(th.stone, 0x101018, 0.3));
            case Tile.TRAP_LEFT, Tile.TRAP_RIGHT, Tile.TRAP_SPENT -> trap(x, y, px, py, t);
            case Tile.LADDER -> ladder(x, y, px, py);
            case Tile.SPIKES -> spikes(px, py);
            default -> { }
        }
    }

    private boolean exposed(int x, int y) {
        return !level.solid(x, y);
    }

    private void dirt(int x, int y, int px, int py) {
        int[] d = level.theme.dirt;
        rect(g, d[0], px, py, T, T);
        for (int i = 0; i < 7; i++) {
            int h = hash(x, y, i);
            rect(g, i < 4 ? d[1] : d[2], px + h % 15, py + (h / 15) % 15, 2, 1);
        }
        int h = hash(x, y, 9);
        if (h % 3 == 0) {
            // A pebble.
            int sx = px + 3 + h % 9, sy = py + 4 + (h / 9) % 8;
            rect(g, level.theme.stone, sx, sy, 3, 2);
            rect(g, level.theme.stoneLight, sx, sy, 2, 1);
        }
        edges(x, y, px, py, d[3], d[1]);
        if (exposed(x, y - 1)) {
            // Moss, grass or snow on top of open ground.
            int top = level.theme.top;
            for (int i = 0; i < T; i++) {
                int depth = 2 + hash(x * T + i, y, 3) % 3;
                rect(g, mix(top, 0, 0.35), px + i, py, 1, depth + 1);
                rect(g, top, px + i, py, 1, depth);
            }
        }
    }

    private void stone(int x, int y, int px, int py, int base, int light) {
        rect(g, base, px, py, T, T);
        int dark = mix(base, 0, 0.4);
        rect(g, dark, px, py + 7, T, 1);
        rect(g, dark, px + (y % 2 == 0 ? 7 : 3), py, 1, 7);
        rect(g, dark, px + (y % 2 == 0 ? 12 : 10), py + 8, 1, 8);
        rect(g, light, px + 1, py + 1, 5, 1);
        rect(g, light, px + 9, py + 9, 4, 1);
        edges(x, y, px, py, mix(base, 0, 0.65), dark);
        if (exposed(x, y - 1) && level.get(x, y) != Tile.BEDROCK) {
            rect(g, light, px, py, T, 1);
        }
    }

    /** Dark outlines where a solid tile meets open space. */
    private void edges(int x, int y, int px, int py, int outline, int shade) {
        if (exposed(x - 1, y)) {
            rect(g, outline, px, py, 1, T);
            rect(g, shade, px + 1, py, 1, T);
        }
        if (exposed(x + 1, y)) {
            rect(g, outline, px + T - 1, py, 1, T);
            rect(g, shade, px + T - 2, py, 1, T);
        }
        if (exposed(x, y + 1)) {
            rect(g, outline, px, py + T - 1, T, 1);
            rect(g, shade, px, py + T - 3, T, 2);
        }
        if (exposed(x, y - 1)) {
            rect(g, outline, px, py, T, 1);
        }
    }

    private void trap(int x, int y, int px, int py, byte t) {
        Theme th = level.theme;
        stone(x, y, px, py, th.stone, th.stoneLight);
        int face = mix(th.stone, 0, 0.2);
        rect(g, face, px + 2, py + 2, 12, 12);
        rect(g, mix(th.stone, 0, 0.6), px + 2, py + 13, 12, 1);
        boolean left = t == Tile.TRAP_LEFT || t == Tile.TRAP_SPENT && exposed(x - 1, y);
        // A carved face with a slot for a mouth on the side it shoots from.
        rect(g, 0x141018, px + 5, py + 4, 2, 2);
        rect(g, 0x141018, px + 9, py + 4, 2, 2);
        int mx = left ? px : px + 10;
        rect(g, 0x141018, mx, py + 7, 6, 3);
        if (t != Tile.TRAP_SPENT) {
            rect(g, 0xc8c8d0, left ? mx + 1 : mx + 3, py + 8, 2, 1);
        }
    }

    private void ladder(int x, int y, int px, int py) {
        Theme th = level.theme;
        int color = th.climb, dark = mix(th.climb, 0, 0.45);
        if (th == Theme.JUNGLE) {
            // A hanging vine with leaves.
            for (int i = 0; i < T; i++) {
                int vx = px + 7 + (int) Math.round(Math.sin((y * T + i) * 0.4) * 2);
                rect(g, dark, vx, py + i, 3, 1);
                rect(g, color, vx, py + i, 2, 1);
            }
            for (int i = 0; i < 2; i++) {
                int ly = py + 3 + i * 8;
                int side = (hash(x, y, i) % 2 == 0) ? -1 : 1;
                rect(g, color, px + 8 + side * 3 - 1, ly, 3, 2);
                rect(g, th.top, px + 8 + side * 4 - 1, ly, 2, 1);
            }
            return;
        }
        rect(g, dark, px + 2, py, 3, T);
        rect(g, dark, px + 11, py, 3, T);
        rect(g, color, px + 2, py, 2, T);
        rect(g, color, px + 11, py, 2, T);
        for (int r = 3; r < T; r += 6) {
            rect(g, dark, px + 4, py + r + 1, 8, 1);
            rect(g, color, px + 4, py + r, 8, 1);
        }
    }

    private void spikes(int px, int py) {
        for (int k = 0; k < 4; k++) {
            int sx = px + k * 4;
            for (int row = 0; row < 8; row++) {
                int half = row / 4;
                int top = py + 8 + row;
                rect(g, row < 2 ? 0xe8e0d0 : 0x9a9488, sx + 1 - half, top, 2 + half * 2, 1);
            }
            rect(g, 0x5a544c, sx, py + 15, 4, 1);
        }
    }
}
