package krawler;

/**
 * Which cells a cat can reach on foot, without bombs or ropes. The level generator uses it to
 * promise a way from the entrance to the exit; the moves are a cautious version of what the
 * physics really allows (see PlayerTest), so anything this finds the player can do.
 */
final class Reach {
    /** How many tiles up a standing jump (with a ledge grab) is counted on. */
    static final int JUMP = 2;
    /** The deepest drop counted on: well short of the falls that hurt. */
    static final int SAFE_DROP = 8;

    static boolean canReach(Level level, int fromX, int fromY, int toX, int toY) {
        return from(level, fromX, fromY)[toX + toY * level.w];
    }

    /** Whether a cat in this cell has something to stand or hang on. */
    static boolean supported(Level level, int x, int y) {
        return level.solid(x, y + 1) || level.ladderTop(x, y + 1) || level.climbable(x, y);
    }

    /** Every cell reachable from the start cell, indexed x + y * width. */
    static boolean[] from(Level level, int startX, int startY) {
        return search(level, startX, startY, null);
    }

    /**
     * The cells of one way on foot from the start to the target, as x + y * width, start
     * first; null if there is none.
     */
    static int[] path(Level level, int startX, int startY, int toX, int toY) {
        int[] parent = new int[level.w * level.h];
        boolean[] seen = search(level, startX, startY, parent);
        int target = toX + toY * level.w;
        if (!level.inside(toX, toY) || !seen[target]) {
            return null;
        }
        int length = 1;
        for (int c = target; c != startX + startY * level.w; c = parent[c]) {
            length++;
        }
        int[] path = new int[length];
        int c = target;
        for (int i = length - 1; i >= 0; i--) {
            path[i] = c;
            if (i > 0) {
                c = parent[c];
            }
        }
        return path;
    }

    private static boolean[] search(Level level, int startX, int startY, int[] parent) {
        boolean[] seen = new boolean[level.w * level.h];
        int[] queue = new int[level.w * level.h];
        int head = 0, tail = 0;
        if (level.open(startX, startY)) {
            seen[startX + startY * level.w] = true;
            queue[tail++] = startX + startY * level.w;
        }
        int[] next = new int[32];
        while (head < tail) {
            int cell = queue[head++];
            int x = cell % level.w, y = cell / level.w;
            int n = moves(level, x, y, next);
            for (int i = 0; i < n; i += 2) {
                int nx = next[i], ny = next[i + 1];
                if (level.inside(nx, ny) && level.open(nx, ny) && !seen[nx + ny * level.w]) {
                    seen[nx + ny * level.w] = true;
                    if (parent != null) {
                        parent[nx + ny * level.w] = cell;
                    }
                    queue[tail++] = nx + ny * level.w;
                }
            }
        }
        return seen;
    }

    /** Fills out with x, y pairs of the cells one move away; returns how many numbers it wrote. */
    private static int moves(Level level, int x, int y, int[] out) {
        int n = 0;
        if (!supported(level, x, y)) {
            // Nothing underfoot: the cat falls straight down.
            out[n++] = x;
            out[n++] = y + 1;
            return n;
        }
        for (int d = -1; d <= 1; d += 2) {
            if (safe(level, x + d, y)) {
                out[n++] = x + d;
                out[n++] = y;
            }
        }
        if (level.climbable(x, y) || level.ladderTop(x, y + 1)) {
            out[n++] = x;
            out[n++] = y + 1;
        }
        // Straight up, then sideways at the top of the jump (onto a ledge, or a ladder).
        for (int up = 1; up <= JUMP && level.open(x, y - up); up++) {
            if (n + 2 <= out.length) {
                out[n++] = x;
                out[n++] = y - up;
            }
            for (int d = -1; d <= 1 && n + 2 <= out.length; d += 2) {
                if (level.open(x + d, y - up) && safe(level, x + d, y - up)) {
                    out[n++] = x + d;
                    out[n++] = y - up;
                }
            }
        }
        // A running jump over a gap two tiles wide, landing at the same height: only from firm
        // footing (not off a ladder), and only over a real gap, since on ground the cat walks.
        for (int d = -1; d <= 1 && n + 2 <= out.length; d += 2) {
            boolean clear = true;
            for (int i = 0; i <= 3; i++) {
                clear &= level.open(x + i * d, y - 1);
            }
            boolean standing = level.solid(x, y + 1) || level.ladderTop(x, y + 1);
            if (standing && clear && level.open(x + d, y) && level.open(x + 2 * d, y) && !supported(level, x + d, y)
                    && safe(level, x + 3 * d, y)) {
                out[n++] = x + 3 * d;
                out[n++] = y;
            }
        }
        return n;
    }

    /** Whether stepping into this cell would not mean a fall long enough to hurt. */
    private static boolean safe(Level level, int x, int y) {
        int depth = 0;
        while (level.open(x, y + depth) && !supported(level, x, y + depth)) {
            depth++;
            if (depth > SAFE_DROP) {
                return false;
            }
        }
        return true;
    }

    private Reach() {}
}
