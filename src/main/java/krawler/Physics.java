package krawler;

/**
 * Moves bodies through the tile grid: one axis at a time, in small steps so nothing tunnels
 * through a wall, stopping flush against solid tiles. The tops of ladders hold up bodies coming
 * down from above unless they are dropping through.
 */
final class Physics {
    static final double GRAVITY = 1100;
    static final double MAX_FALL = 430;
    private static final double EPS = 0.001;
    private static final double MAX_STEP = 6;

    static void fall(Body b, double dt) {
        b.vy = Math.min(MAX_FALL, b.vy + GRAVITY * dt);
    }

    static void move(Level level, Body b, double dt) {
        b.hitWall = 0;
        b.hitCeiling = false;
        double dx = b.vx * dt, dy = b.vy * dt;
        int steps = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) / MAX_STEP);
        steps = Math.max(1, steps);
        boolean landed = false;
        for (int i = 0; i < steps; i++) {
            if (moveX(level, b, dx / steps)) {
                dx = 0;
            }
            int result = moveY(level, b, dy / steps);
            if (result != 0) {
                landed |= result > 0;
                dy = 0;
            }
        }
        if (b.hitWall != 0) {
            b.vx = 0;
        }
        if (landed || b.hitCeiling) {
            b.vy = 0;
        }
        b.onGround = standing(level, b);
    }

    /** Whether something holds the body up right now. */
    static boolean standing(Level level, Body b) {
        double feet = b.y + b.h;
        if (Math.abs(feet - Math.round(feet / Tile.SIZE) * Tile.SIZE) > 0.05) {
            return false;
        }
        int row = (int) Math.round(feet / Tile.SIZE);
        int left = Level.cell(b.x + EPS), right = Level.cell(b.x + b.w - EPS);
        for (int col = left; col <= right; col++) {
            if (level.solid(col, row) || !b.dropThrough && level.ladderTop(col, row)) {
                return true;
            }
        }
        return false;
    }

    /** Returns whether a wall stopped the move. */
    private static boolean moveX(Level level, Body b, double dx) {
        if (dx == 0) {
            return false;
        }
        double nx = b.x + dx;
        int top = Level.cell(b.y + EPS), bottom = Level.cell(b.y + b.h - EPS);
        if (dx > 0) {
            int col = Level.cell(nx + b.w - EPS);
            for (int row = top; row <= bottom; row++) {
                if (level.solid(col, row)) {
                    b.x = col * Tile.SIZE - b.w;
                    b.hitWall = 1;
                    return true;
                }
            }
        } else {
            int col = Level.cell(nx + EPS);
            for (int row = top; row <= bottom; row++) {
                if (level.solid(col, row)) {
                    b.x = (col + 1) * Tile.SIZE;
                    b.hitWall = -1;
                    return true;
                }
            }
        }
        b.x = nx;
        return false;
    }

    /** Returns 1 when the body lands, -1 when it bumps a ceiling, else 0. */
    private static int moveY(Level level, Body b, double dy) {
        if (dy == 0) {
            return 0;
        }
        double ny = b.y + dy;
        int left = Level.cell(b.x + EPS), right = Level.cell(b.x + b.w - EPS);
        if (dy > 0) {
            int row = Level.cell(ny + b.h - EPS);
            double oldFeet = b.y + b.h;
            for (int col = left; col <= right; col++) {
                boolean ladder = !b.dropThrough && level.ladderTop(col, row) && oldFeet <= row * Tile.SIZE + EPS;
                if (level.solid(col, row) || ladder) {
                    b.y = row * Tile.SIZE - b.h;
                    return 1;
                }
            }
        } else {
            int row = Level.cell(ny + EPS);
            for (int col = left; col <= right; col++) {
                if (level.solid(col, row)) {
                    b.y = (row + 1) * Tile.SIZE;
                    b.hitCeiling = true;
                    return -1;
                }
            }
        }
        b.y = ny;
        return 0;
    }

    private Physics() {}
}
