package krawler;

import java.util.ArrayList;
import java.util.List;

/** One stage's tile grid: terrain, ladders, placed ropes and the two doors. */
final class Level {
    final int w, h;
    final Theme theme;
    final long seed;
    private final byte[] tiles;
    /** Ropes the cat has thrown: climbable, hanging over air. */
    private final boolean[] rope;
    /** Tile cells where the entrance door and the cat flap (the way out) stand. */
    int entryX, entryY, exitX, exitY;
    /** The final stage: one open hall where the big dog waits, and no cat flap. */
    boolean arena;
    /** What the generator wants placed when the stage starts. */
    final List<Spawn> spawns = new ArrayList<>();
    /** Tiles changed since the renderer last looked, as x + y * w. */
    final List<Integer> changed = new ArrayList<>();

    Level(int w, int h, Theme theme, long seed) {
        this.w = w;
        this.h = h;
        this.theme = theme;
        this.seed = seed;
        tiles = new byte[w * h];
        rope = new boolean[w * h];
    }

    boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < w && y < h;
    }

    /** Outside the grid counts as bedrock, so nothing ever leaves the stage. */
    byte get(int x, int y) {
        return inside(x, y) ? tiles[x + y * w] : Tile.BEDROCK;
    }

    void set(int x, int y, byte t) {
        if (inside(x, y) && tiles[x + y * w] != t) {
            tiles[x + y * w] = t;
            changed.add(x + y * w);
        }
    }

    boolean solid(int x, int y) {
        return Tile.solid(get(x, y));
    }

    boolean rope(int x, int y) {
        return inside(x, y) && rope[x + y * w];
    }

    void setRope(int x, int y, boolean on) {
        if (inside(x, y)) {
            rope[x + y * w] = on;
        }
    }

    boolean climbable(int x, int y) {
        return get(x, y) == Tile.LADDER || rope(x, y);
    }

    /** The top rung of a ladder can be stood on, like a little platform. */
    boolean ladderTop(int x, int y) {
        return get(x, y) == Tile.LADDER && get(x, y - 1) != Tile.LADDER && !solid(x, y - 1);
    }

    /** Free for a cat to stand in: not solid and not spikes. */
    boolean open(int x, int y) {
        byte t = get(x, y);
        return !Tile.solid(t) && t != Tile.SPIKES;
    }

    static int cell(double pixel) {
        return (int) Math.floor(pixel / Tile.SIZE);
    }

    boolean solidAt(double px, double py) {
        return solid(cell(px), cell(py));
    }

    boolean isExit(int x, int y) {
        return x == exitX && y == exitY;
    }
}
