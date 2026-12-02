package krawler;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Builds a stage the way Spelunky does: a 4 x 4 grid of rooms, a winding path of rooms from
 * the top row to the bottom one, each room stamped from a hand-made template with random
 * touches, then hazards, treasure and creatures sprinkled over it. The finished layout is
 * checked with Reach, and rebuilt until the exit can be reached on foot.
 */
final class LevelGen {
    static final int ROOMS_X = 4, ROOMS_Y = 4;
    static final int W = ROOMS_X * RoomTemplates.W + 2;
    static final int H = ROOMS_Y * RoomTemplates.H + 2;

    // Which sides of a room open onto the next room on the path.
    static final int LEFT = 1, RIGHT = 2, UP = 4, DOWN = 8;

    /** How many layouts to try before cutting a plain corridor through the path. */
    static final int ATTEMPTS = 60;

    /** For tests: how many of the stages generated so far needed the plain corridor. */
    static int fallbacks;

    private final Random rng;
    private final int stage;
    private final Level level;
    private final int[][] open = new int[ROOMS_X][ROOMS_Y];
    private final int[][] dropColumn = new int[ROOMS_X][ROOMS_Y];
    private int startRoom, endRoom;
    private final List<int[]> treasureSpots = new ArrayList<>();
    private final List<int[]> trapSpots = new ArrayList<>();
    private final List<int[]> spikeSpots = new ArrayList<>();

    private LevelGen(long seed, int stage) {
        this.rng = new Random(seed);
        this.stage = stage;
        this.level = new Level(W, H, Theme.forStage(stage), seed);
    }

    /** The stage for this seed; the same seed and stage always give the same cave. */
    static Level generate(long seed, int stage) {
        LevelGen gen = new LevelGen(seed, stage);
        gen.build();
        return gen.level;
    }

    private void build() {
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            layout(false);
            if (Reach.canReach(level, level.entryX, level.entryY, level.exitX, level.exitY)) {
                populate();
                return;
            }
        }
        fallbacks++;
        layout(true);
        populate();
    }

    // ---------------------------------------------------------------- the path of rooms

    private void choosePath() {
        for (int[] column : open) {
            java.util.Arrays.fill(column, 0);
        }
        int x = rng.nextInt(ROOMS_X);
        int y = 0;
        startRoom = x;
        int dir = rng.nextBoolean() ? 1 : -1;
        while (true) {
            boolean edge = x + dir < 0 || x + dir >= ROOMS_X;
            if (edge || rng.nextInt(3) == 0) {
                if (y == ROOMS_Y - 1) {
                    if (edge) {
                        break;
                    }
                    if (rng.nextInt(2) == 0) {
                        break;
                    }
                    continue;
                }
                open[x][y] |= DOWN;
                y++;
                open[x][y] |= UP;
                dir = rng.nextBoolean() ? 1 : -1;
            } else {
                open[x][y] |= dir < 0 ? LEFT : RIGHT;
                x += dir;
                open[x][y] |= dir < 0 ? RIGHT : LEFT;
            }
        }
        // Mark the last room so it counts as on the path even when it has no side openings.
        open[x][y] |= 16;
        open[startRoom][0] |= 16;
        endRoom = x;
    }

    static boolean onPath(int mask) {
        return mask != 0;
    }

    // ---------------------------------------------------------------- tiles

    private void layout(boolean plain) {
        if (!plain) {
            choosePath();
        }
        treasureSpots.clear();
        trapSpots.clear();
        spikeSpots.clear();
        level.spawns.clear();
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                level.set(x, y, Tile.BEDROCK);
                level.setRope(x, y, false);
            }
        }
        for (int ry = 0; ry < ROOMS_Y; ry++) {
            for (int rx = 0; rx < ROOMS_X; rx++) {
                String[] template;
                if (plain && onPath(open[rx][ry])) {
                    template = corridor();
                } else {
                    String[][] pool = onPath(open[rx][ry]) ? RoomTemplates.PATH : RoomTemplates.SIDE;
                    template = pool[rng.nextInt(pool.length)];
                }
                stamp(rx, ry, template, !plain && rng.nextBoolean());
            }
        }
        for (int ry = 0; ry < ROOMS_Y; ry++) {
            for (int rx = 0; rx < ROOMS_X; rx++) {
                connect(rx, ry, plain);
            }
        }
        placeDoors();
        if (!plain) {
            addHazards();
        }
        addVeins();
        level.changed.clear();
    }

    private static String[] corridor() {
        return new String[] {
            "1111111111", "1111111111", "1111111111", "1111111111",
            "1111111111", "0000000000", "0000000000", "1111111111",
        };
    }

    private void stamp(int rx, int ry, String[] template, boolean mirror) {
        int ox = 1 + rx * RoomTemplates.W, oy = 1 + ry * RoomTemplates.H;
        for (int y = 0; y < RoomTemplates.H; y++) {
            for (int x = 0; x < RoomTemplates.W; x++) {
                char c = template[y].charAt(mirror ? RoomTemplates.W - 1 - x : x);
                put(ox + x, oy + y, c);
            }
        }
        for (int y = 0; y < RoomTemplates.H; y++) {
            for (int x = 0; x < RoomTemplates.W; x++) {
                char c = template[y].charAt(mirror ? RoomTemplates.W - 1 - x : x);
                if (c == '5' || c == '6') {
                    String[][] pool = c == '5' ? RoomTemplates.GROUND : RoomTemplates.AIR;
                    String[] chunk = pool[rng.nextInt(pool.length)];
                    // Mirrored rooms start their chunk from its right end, so it stays inside.
                    int left = mirror ? x - 4 : x;
                    for (int cy = 0; cy < 3; cy++) {
                        for (int cx = 0; cx < 5; cx++) {
                            int tx = left + cx;
                            if (tx >= 0 && tx < RoomTemplates.W && y + cy < RoomTemplates.H) {
                                put(ox + tx, oy + y + cy, chunk[cy].charAt(cx));
                            }
                        }
                    }
                }
            }
        }
    }

    private void put(int x, int y, char c) {
        switch (c) {
            case '1', 'T' -> {
                level.set(x, y, rng.nextInt(10) == 0 ? Tile.STONE : Tile.DIRT);
                if (c == 'T') {
                    trapSpots.add(new int[] {x, y});
                }
            }
            case '2' -> level.set(x, y, rng.nextBoolean() ? Tile.DIRT : Tile.AIR);
            case 'L' -> level.set(x, y, Tile.LADDER);
            case '^' -> {
                level.set(x, y, Tile.AIR);
                spikeSpots.add(new int[] {x, y});
            }
            case 'g', 'v' -> {
                level.set(x, y, Tile.AIR);
                treasureSpots.add(new int[] {x, y, c == 'v' ? 1 : 0});
            }
            default -> level.set(x, y, Tile.AIR);
        }
    }

    /** Opens the walls and floors between the rooms on the path. */
    private void connect(int rx, int ry, boolean plain) {
        int mask = open[rx][ry];
        int ox = 1 + rx * RoomTemplates.W, oy = 1 + ry * RoomTemplates.H;
        if ((mask & LEFT) != 0) {
            clear(ox, oy + 5);
            clear(ox, oy + 6);
        }
        if ((mask & RIGHT) != 0) {
            clear(ox + 9, oy + 5);
            clear(ox + 9, oy + 6);
        }
        if ((mask & DOWN) != 0) {
            int c = plain ? 4 : 1 + rng.nextInt(7);
            dropColumn[rx][ry] = c;
            if (plain) {
                // A ladder from this corridor down into the one below.
                for (int y = oy + 5; y <= oy + RoomTemplates.H + 6; y++) {
                    level.set(ox + c, y, Tile.LADDER);
                }
            } else {
                for (int x = ox + c; x <= ox + c + 1; x++) {
                    clear(x, oy + 6);
                    clear(x, oy + 7);
                    // Dig down into the room below until there is room to land.
                    for (int y = oy + 8; y < oy + 8 + RoomTemplates.H - 1; y++) {
                        boolean wasOpen = !level.solid(x, y);
                        clear(x, y);
                        if (wasOpen && !level.solid(x, y + 1) && y > oy + 8) {
                            break;
                        }
                    }
                }
            }
        }
    }

    private void clear(int x, int y) {
        if (level.get(x, y) != Tile.LADDER && x > 0 && y > 0 && x < W - 1 && y < H - 1) {
            level.set(x, y, Tile.AIR);
        }
    }

    // ---------------------------------------------------------------- doors

    private void placeDoors() {
        int[] entry = doorSpot(startRoom, 0);
        level.entryX = entry[0];
        level.entryY = entry[1];
        int[] exit = doorSpot(endRoom, ROOMS_Y - 1);
        level.exitX = exit[0];
        level.exitY = exit[1];
    }

    /** A random floor cell in the room with headroom, or a carved one if there is none. */
    private int[] doorSpot(int rx, int ry) {
        int ox = 1 + rx * RoomTemplates.W, oy = 1 + ry * RoomTemplates.H;
        List<int[]> spots = new ArrayList<>();
        for (int y = oy + 1; y < oy + RoomTemplates.H; y++) {
            for (int x = ox + 1; x < ox + RoomTemplates.W - 1; x++) {
                if (level.get(x, y) == Tile.AIR && level.get(x, y - 1) == Tile.AIR
                        && level.solid(x, y + 1)) {
                    spots.add(new int[] {x, y});
                }
            }
        }
        if (!spots.isEmpty()) {
            return spots.get(rng.nextInt(spots.size()));
        }
        int x = ox + 2 + rng.nextInt(6), y = oy + 6;
        level.set(x, y, Tile.AIR);
        level.set(x, y - 1, Tile.AIR);
        level.set(x, y + 1, Tile.DIRT);
        return new int[] {x, y};
    }

    private boolean nearDoor(int x, int y, int distance) {
        return Math.abs(x - level.entryX) <= distance && Math.abs(y - level.entryY) <= distance
                || Math.abs(x - level.exitX) <= distance && Math.abs(y - level.exitY) <= distance;
    }

    // ---------------------------------------------------------------- hazards and treasure

    private void addHazards() {
        for (int[] s : spikeSpots) {
            if (level.solid(s[0], s[1] + 1) && !nearDoor(s[0], s[1], 2) && rng.nextDouble() < 0.5 + 0.1 * stage) {
                level.set(s[0], s[1], Tile.SPIKES);
            }
        }
        double spikes = 0.012 + 0.006 * stage;
        double traps = 0.01 + 0.006 * stage;
        for (int y = 1; y < H - 1; y++) {
            for (int x = 1; x < W - 1; x++) {
                byte t = level.get(x, y);
                if (t == Tile.AIR && level.solid(x, y + 1) && level.get(x, y + 1) != Tile.BEDROCK
                        && !nearDoor(x, y, 3) && rng.nextDouble() < spikes) {
                    level.set(x, y, Tile.SPIKES);
                } else if ((t == Tile.DIRT || t == Tile.STONE) && rng.nextDouble() < traps) {
                    makeTrap(x, y);
                }
            }
        }
        for (int[] s : trapSpots) {
            if (rng.nextDouble() < 0.4) {
                makeTrap(s[0], s[1]);
            }
        }
    }

    /** Turns a wall tile into an arrow trap if it faces a run of open floor. */
    private void makeTrap(int x, int y) {
        for (int d = -1; d <= 1; d += 2) {
            boolean clear = true;
            for (int i = 1; i <= 3; i++) {
                clear &= level.open(x + d * i, y);
            }
            // Never aimed straight at a door, so nobody is shot the moment they arrive.
            boolean doorInLine = y == level.entryY && Math.abs(level.entryX - x) < 9
                    || y == level.exitY && Math.abs(level.exitX - x) < 9;
            if (clear && !doorInLine && level.solid(x, y - 1) || clear && !doorInLine && level.solid(x, y + 1)) {
                level.set(x, y, d < 0 ? Tile.TRAP_LEFT : Tile.TRAP_RIGHT);
                return;
            }
        }
    }

    private void addVeins() {
        for (int y = 1; y < H - 1; y++) {
            for (int x = 1; x < W - 1; x++) {
                if (level.get(x, y) == Tile.DIRT) {
                    double roll = rng.nextDouble();
                    if (roll < 0.008) {
                        level.set(x, y, Tile.GEM);
                    } else if (roll < 0.055) {
                        level.set(x, y, Tile.GOLD);
                    }
                }
            }
        }
        level.changed.clear();
    }

    // ---------------------------------------------------------------- creatures and things

    private void populate() {
        Theme theme = level.theme;
        double walkers = 0.045 + 0.014 * stage;
        double hangers = 0.03 + 0.012 * stage;
        double rocks = 0.012 + 0.006 * stage;
        for (int[] s : treasureSpots) {
            if (s[2] == 1) {
                level.spawns.add(new Spawn(rng.nextBoolean() ? Spawn.Kind.GEM : Spawn.Kind.BIG_GOLD, s[0], s[1]));
            } else {
                double roll = rng.nextDouble();
                if (roll < 0.12) {
                    level.spawns.add(new Spawn(Spawn.Kind.GEM, s[0], s[1]));
                } else if (roll < 0.3) {
                    level.spawns.add(new Spawn(Spawn.Kind.BIG_GOLD, s[0], s[1]));
                } else if (roll < 0.75) {
                    level.spawns.add(new Spawn(Spawn.Kind.GOLD, s[0], s[1]));
                }
            }
        }
        for (int y = 1; y < H - 1; y++) {
            for (int x = 1; x < W - 1; x++) {
                if (level.get(x, y) != Tile.AIR || level.rope(x, y)) {
                    continue;
                }
                boolean floor = level.solid(x, y + 1);
                boolean ceiling = level.solid(x, y - 1) && level.get(x, y + 1) == Tile.AIR
                        && level.get(x, y + 2) == Tile.AIR;
                boolean nearEntry = Math.abs(x - level.entryX) <= 4 && Math.abs(y - level.entryY) <= 3;
                boolean door = x == level.entryX && y == level.entryY
                        || Math.abs(x - level.exitX) <= 1 && Math.abs(y - level.exitY) <= 1;
                if (floor && !door) {
                    double roll = rng.nextDouble();
                    if (!nearEntry && roll < walkers) {
                        level.spawns.add(new Spawn(theme.walkers[rng.nextInt(theme.walkers.length)], x, y));
                    } else if (roll < walkers + 0.03) {
                        level.spawns.add(new Spawn(Spawn.Kind.POT, x, y));
                    } else if (roll < walkers + 0.04) {
                        level.spawns.add(new Spawn(Spawn.Kind.CRATE, x, y));
                    } else if (roll < walkers + 0.055) {
                        level.spawns.add(new Spawn(Spawn.Kind.GOLD, x, y));
                    }
                } else if (ceiling && !nearEntry) {
                    double roll = rng.nextDouble();
                    if (roll < hangers) {
                        level.spawns.add(new Spawn(theme.ceiling[rng.nextInt(theme.ceiling.length)], x, y));
                    } else if (roll < hangers + rocks && dropDepth(x, y) >= 4) {
                        level.spawns.add(new Spawn(Spawn.Kind.ROCK, x, y));
                    }
                }
            }
        }
    }

    /** How many open tiles there are below this one. */
    private int dropDepth(int x, int y) {
        int depth = 0;
        while (!level.solid(x, y + depth + 1) && depth < 12) {
            depth++;
        }
        return depth;
    }
}
