package krawler;

/** The kinds of tile a cave is made of, and the rules each one follows. */
final class Tile {
    /** Width and height of a tile, in pixels. */
    static final int SIZE = 16;

    static final byte AIR = 0;
    /** Soft earth: the bulk of every cave. */
    static final byte DIRT = 1;
    /** Harder looking stone; bombs still break it. */
    static final byte STONE = 2;
    /** The unbreakable frame around a stage. */
    static final byte BEDROCK = 3;
    /** Dirt with a gold vein: breaking it drops gold. */
    static final byte GOLD = 4;
    /** Dirt with a gem stuck in it. */
    static final byte GEM = 5;
    /** Ladders in the mines, vines in the jungle, icicle poles on the ice. Climbable, not solid. */
    static final byte LADDER = 6;
    /** Not solid; falling onto them is deadly. */
    static final byte SPIKES = 7;
    /** A stone face that shoots one arrow to its left or right when something passes. */
    static final byte TRAP_LEFT = 8;
    static final byte TRAP_RIGHT = 9;
    /** An arrow trap that has already fired. */
    static final byte TRAP_SPENT = 10;

    static boolean solid(byte t) {
        return t == DIRT || t == STONE || t == BEDROCK || t == GOLD || t == GEM || t >= TRAP_LEFT;
    }

    static boolean breakable(byte t) {
        return t != AIR && t != BEDROCK;
    }

    static boolean trap(byte t) {
        return t == TRAP_LEFT || t == TRAP_RIGHT;
    }

    private Tile() {}
}
