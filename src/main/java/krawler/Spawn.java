package krawler;

/** Something the level generator wants placed in a tile when the stage starts. */
final class Spawn {
    enum Kind {
        MOUSE, SNAKE, BAT, SPIDER, FROG,
        ROCK, POT, CRATE,
        GOLD, BIG_GOLD, GEM,
        CHEST_SMALL, CHEST_LARGE, CHEST_RARE, SHRINE,
    }

    final Kind kind;
    final int tx, ty;

    Spawn(Kind kind, int tx, int ty) {
        this.kind = kind;
        this.tx = tx;
        this.ty = ty;
    }
}
