package krawler;

/** Anything that moves through the cave: a box with a position and a velocity, in pixels. */
class Body {
    double x, y, w, h;
    double vx, vy;
    boolean onGround;
    /** -1 or 1 when the last move bumped into a wall on that side, else 0. */
    int hitWall;
    boolean hitCeiling;
    /** Set while the body should fall through the tops of ladders. */
    boolean dropThrough;

    Body(double w, double h) {
        this.w = w;
        this.h = h;
    }

    double centerX() {
        return x + w / 2;
    }

    double centerY() {
        return y + h / 2;
    }

    double bottom() {
        return y + h;
    }

    boolean overlaps(Body o) {
        return overlaps(o.x, o.y, o.w, o.h);
    }

    boolean overlaps(double ox, double oy, double ow, double oh) {
        return x < ox + ow && x + w > ox && y < oy + oh && y + h > oy;
    }

    /** Puts the body's feet on the floor of a tile, centered in it. */
    void placeOnTile(int tx, int ty) {
        x = tx * Tile.SIZE + (Tile.SIZE - w) / 2;
        y = (ty + 1) * Tile.SIZE - h;
    }
}
