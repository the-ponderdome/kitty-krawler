package krawler;

/**
 * A simple autopilot that plays the game through the same buttons a player uses: it follows
 * Reach paths to items, to chests it can pay for and to the cat flap, wakes the flap and holds
 * its ground clawing at whatever comes, and restarts when it dies. It exists to test that the
 * stages really can be played (in JUnit and, with ?bot in the address, in the browser); it is
 * not part of normal play.
 */
final class Bot {
    private static final Input.Button LEFT = Input.Button.LEFT, RIGHT = Input.Button.RIGHT,
            UP = Input.Button.UP, DOWN = Input.Button.DOWN, JUMP = Input.Button.JUMP;

    final Input in = new Input();
    private final CatType cat;
    private final boolean[] tapped = new boolean[Input.Button.values().length];
    private int[] path;
    private double replan;
    private int lastCell = -1;
    private double stuck;
    private int aimCol = -1, aimRow = -1, takeoffCol = -1;
    private boolean ropeTried;
    private int goalX = -1, goalY = -1;
    /** Seconds spent going after the current loot, and loot given up on, by cell, this stage. */
    private double goalTime;
    private final java.util.Set<Integer> givenUp = new java.util.HashSet<>();
    /** The shortest way left to each goal so far, by cell, and how long since any got shorter. */
    private final java.util.Map<Integer, Integer> bestLeft = new java.util.HashMap<>();
    private double noProgress;
    private World stage;

    Bot(CatType cat) {
        this.cat = cat;
    }

    /** Decides the buttons for the next step. */
    Input step(Game game, double dt) {
        for (Input.Button b : Input.Button.values()) {
            if (tapped[b.ordinal()]) {
                tapped[b.ordinal()] = false;
                in.set(b, false);
            }
        }
        switch (game.screen) {
            case TITLE -> tap(JUMP);
            case SELECT -> tap(game.choice != cat.ordinal() ? RIGHT : JUMP);
            case CLEARED -> {
                if (game.screenTime > 0.7) {
                    tap(JUMP);
                }
            }
            case DEAD -> {
                if (game.screenTime > 1) {
                    tap(JUMP);
                }
            }
            case PLAY -> play(game.world, dt);
            default -> { }
        }
        return in;
    }

    private void tap(Input.Button b) {
        if (!in.held(b)) {
            in.set(b, true);
            tapped[b.ordinal()] = true;
        }
    }

    private void hold(Input.Button b, boolean down) {
        if (!tapped[b.ordinal()]) {
            in.set(b, down);
        }
    }

    private void play(World world, double dt) {
        Player p = world.player;
        Level level = world.level;
        if (stage != world) {
            stage = world;
            givenUp.clear();
            bestLeft.clear();
            goalTime = 0;
            noProgress = 0;
        }
        goalTime += dt;
        if (goalTime > 20 && (goalX != level.exitX || goalY != level.exitY)) {
            // This loot is not working out: leave it.
            givenUp.add(goalX + goalY * level.w);
            goalTime = 0;
            replan = 0;
        }
        hold(LEFT, false);
        hold(RIGHT, false);
        hold(UP, false);
        hold(DOWN, false);
        if (p.dead()) {
            hold(JUMP, false);
            return;
        }
        int cx = Level.cell(p.centerX()), cy = Level.cell(p.bottom() - 1);
        if (p.onGround && !Reach.supported(level, cx, cy)) {
            // Standing on the very edge of a block: count as being on the block.
            for (int col = Level.cell(p.x + 0.01); col <= Level.cell(p.x + p.w - 0.01); col++) {
                if (col != cx && Reach.supported(level, col, cy)) {
                    cx = col;
                }
            }
        }
        int cell = cx + cy * level.w;
        if (cell != lastCell) {
            lastCell = cell;
            stuck = 0;
            ropeTried = false;
        } else {
            stuck += dt;
        }
        if (!level.arena && watchProgress(world, cell, dt)) {
            return;
        }
        if (!p.onGround && p.state == Player.State.NORMAL && aimCol >= 0) {
            // Mid-jump: carry it through to the planned landing before planning again.
            boolean rising = aimRow >= 0 && p.bottom() > (aimRow + 1) * Tile.SIZE + 1;
            steer(p, rising ? takeoffCol : aimCol);
            return;
        }
        replan -= dt;
        int index = indexOf(cell);
        if (path == null || replan <= 0 || index < 0) {
            chooseGoal(world, cx, cy);
            path = Reach.path(level, cx, cy, goalX, goalY);
            replan = 0.4;
            index = path == null ? -1 : 0;
        }
        if (level.arena) {
            fightTheDog(world);
            return;
        }
        Objective flap = world.flap;
        boolean holding = flap.charging() && world.catNearFlap();
        if (p.onGround && (world.atFlap() && !flap.charging() || touchingChest(world))) {
            tap(UP);
            if (world.atFlap() && flap.open() || !world.atFlap()) {
                return;
            }
        }
        clawAtCreatures(world);
        if (holding && world.bossAlive()) {
            faceTrouble(world);
        }
        if (holding && cx == goalX && cy == goalY) {
            // In the zone with the charge running: stand and fight.
            faceTrouble(world);
            return;
        }
        if (p.state == Player.State.HANG) {
            hold(UP, true);
            return;
        }
        if (path == null || index < 0 || index >= path.length - 1) {
            unstick(p);
            return;
        }
        int next = path[index + 1];
        int nx = next % level.w, ny = next / level.w;
        if (p.state == Player.State.CLIMB) {
            if (ny < cy) {
                hold(UP, true);
            } else if (ny > cy) {
                hold(DOWN, true);
            } else {
                hold(nx < cx ? LEFT : RIGHT, true);
                tap(JUMP);
                aimCol = nx;
            }
            return;
        }
        if (!p.onGround) {
            // In the air: rise straight up until the feet clear the landing, then steer to it.
            boolean rising = aimRow >= 0 && p.bottom() > (aimRow + 1) * Tile.SIZE + 1;
            int target = rising ? takeoffCol : aimCol >= 0 ? aimCol : nx;
            steer(p, target);
            if (level.climbable(cx, Level.cell(p.centerY())) && ny <= cy && nx == cx) {
                hold(UP, true);
            }
            return;
        }
        hold(JUMP, false);
        aimCol = -1;
        aimRow = -1;
        takeoffCol = cx;
        int dx = nx - cx, dy = ny - cy;
        int dir = Integer.signum(dx);
        if (dy == 0 && Math.abs(dx) == 1) {
            // Step off ledges slowly, so the drop lands where the path expects.
            boolean drop = !Reach.supported(level, nx, ny);
            hold(dir < 0 ? LEFT : RIGHT, !drop || Math.abs(p.vx) < 30);
        } else if (dy == 0 && Math.abs(dx) > 1) {
            hold(dir < 0 ? LEFT : RIGHT, true);
            double edge = dir > 0 ? (cx + 1) * Tile.SIZE - (p.x + p.w) : p.x - cx * Tile.SIZE;
            if (edge < 3) {
                jump(nx);
            }
        } else if (dy > 0) {
            if (dx == 0 || level.climbable(cx, cy) || level.climbable(cx, cy + 1)) {
                if (centered(p, cx)) {
                    hold(DOWN, true);
                } else {
                    steer(p, cx);
                }
            } else {
                hold(dir < 0 ? LEFT : RIGHT, true);
            }
        } else {
            if (level.climbable(cx, cy) && (nx == cx)) {
                if (centered(p, cx)) {
                    hold(UP, true);
                } else {
                    steer(p, cx);
                }
                return;
            }
            int landing = landing(level, index, cx);
            int lx = landing % level.w;
            if (lx == cx) {
                if (centered(p, cx)) {
                    jump(cx);
                } else {
                    steer(p, cx);
                }
                return;
            }
            int side = Integer.signum(lx - cx);
            boolean wall = level.solid(cx + side, cy);
            if (wall) {
                // Push into the wall and jump: the cat lands on top or grabs the ledge.
                hold(side < 0 ? LEFT : RIGHT, true);
                double gap = side > 0 ? (cx + 1) * Tile.SIZE - (p.x + p.w) : p.x - cx * Tile.SIZE;
                if (gap < 1) {
                    jump(lx);
                }
            } else if (centered(p, cx)) {
                jump(lx);
                aimRow = landing / level.w;
            } else {
                steer(p, cx);
            }
        }
        if (stuck > 2.5) {
            unstick(p);
        }
    }

    /**
     * Notices a way that is not working out: a jump that keeps failing moves the cat between
     * cells without getting it closer, which the same-cell check cannot see. Loot is given up;
     * on the way to the flap the bot throws a rope for a new way up, or hops about. True when it
     * acted this step.
     */
    private boolean watchProgress(World world, int cell, double dt) {
        Level level = world.level;
        int index = indexOf(cell);
        int goal = goalX + goalY * level.w;
        if (world.flap.charging() || index < 0) {
            noProgress = world.flap.charging() ? 0 : noProgress + dt;
        } else {
            int left = path.length - 1 - index;
            if (left < bestLeft.getOrDefault(goal, Integer.MAX_VALUE)) {
                bestLeft.put(goal, left);
                noProgress = 0;
            } else {
                noProgress += dt;
            }
        }
        if (noProgress < 8 || !world.player.onGround) {
            return false;
        }
        noProgress = 0;
        bestLeft.clear();
        replan = 0;
        if (goalX != level.exitX || goalY != level.exitY) {
            givenUp.add(goal);
            return false;
        }
        if (world.player.run.ropes > 0) {
            tap(Input.Button.ROPE);
            return true;
        }
        stuck = 3.5;
        return false;
    }

    private void jump(int col) {
        hold(JUMP, false);
        in.set(JUMP, true);
        aimCol = col;
    }

    /** The first cell after a run straight up the path, where the cat means to land. */
    private int landing(Level level, int index, int col) {
        int i = index + 1;
        while (i < path.length - 1 && path[i] % level.w == col && path[i + 1] / level.w <= path[i] / level.w) {
            i++;
        }
        return path[i];
    }

    private int indexOf(int cell) {
        if (path == null) {
            return -1;
        }
        for (int i = 0; i < path.length; i++) {
            if (path[i] == cell) {
                return i;
            }
        }
        return -1;
    }

    private static boolean centered(Player p, int col) {
        return Math.abs(p.centerX() - (col + 0.5) * Tile.SIZE) < 2.5;
    }

    private void steer(Player p, int col) {
        double target = (col + 0.5) * Tile.SIZE;
        if (p.centerX() < target - 1.5) {
            hold(RIGHT, true);
        } else if (p.centerX() > target + 1.5) {
            hold(LEFT, true);
        }
    }

    /** Items lying about first, then a chest the purse can pay for, then the cat flap. */
    private void chooseGoal(World world, int cx, int cy) {
        Level level = world.level;
        int oldX = goalX, oldY = goalY;
        goalX = level.exitX;
        goalY = level.exitY;
        if (level.arena) {
            return;
        }
        boolean charging = world.flap.charging();
        Boss boss = world.boss;
        if (charging && world.bossAlive() && boss.warp <= 0 && boss.onGround
                && Objective.close(boss.centerX() - world.flapX(), boss.centerY() - world.flapY())) {
            // Go and fight the boss rather than wait for it.
            int bx = Level.cell(boss.centerX()), by = Level.cell(boss.bottom() - 1);
            if (Reach.path(level, cx, cy, bx, by) != null) {
                goalX = bx;
                goalY = by;
                return;
            }
        }
        int best = Integer.MAX_VALUE;
        for (Entity e : world.entities) {
            int worth;
            if (e instanceof Things.ItemDrop) {
                worth = 0;
            } else if (e instanceof Things.Chest && !charging) {
                Things.Chest chest = (Things.Chest) e;
                if (chest.open || chest.price > world.run.gold) {
                    continue;
                }
                worth = 10;
            } else {
                continue;
            }
            int tx = Level.cell(e.centerX()), ty = Level.cell(e.bottom() - 1);
            if (givenUp.contains(tx + ty * level.w)) {
                continue;
            }
            if (charging && !Objective.close(e.centerX() - world.flapX(), e.centerY() - world.flapY())) {
                continue;
            }
            int[] way = Reach.path(level, cx, cy, tx, ty);
            // Never into a pit it cannot climb back out of to the flap.
            if (way != null && way.length + worth < best && way.length < 70
                    && Reach.canReach(level, tx, ty, level.exitX, level.exitY)) {
                best = way.length + worth;
                goalX = tx;
                goalY = ty;
            }
        }
        if (goalX != oldX || goalY != oldY) {
            goalTime = 0;
        }
    }

    private static boolean touchingChest(World world) {
        for (Entity e : world.entities) {
            if (e instanceof Things.Chest && !((Things.Chest) e).open && ((Things.Chest) e).price <= world.run.gold
                    && world.player.overlaps(e.x - 2, e.y - 2, e.w + 4, e.h + 4)) {
                return true;
            }
        }
        return false;
    }

    /** Turns to the nearest creature and claws; jumps at fliers overhead. */
    private void faceTrouble(World world) {
        Player p = world.player;
        Entity near = null;
        double best = 90;
        for (Entity e : world.entities) {
            if (e instanceof Enemy && !e.dead && ((Enemy) e).warp <= 0) {
                double d = Math.abs(e.centerX() - p.centerX()) + Math.abs(e.centerY() - p.centerY());
                if (d < best) {
                    best = d;
                    near = e;
                }
            }
        }
        if (near == null) {
            return;
        }
        double dx = near.centerX() - p.centerX(), dy = near.centerY() - p.centerY();
        if (Math.signum(dx) != p.facing && Math.abs(dx) > 3) {
            hold(dx < 0 ? LEFT : RIGHT, true);
        }
        if (Math.abs(dx) < 26 + world.run.stats.reach && Math.abs(dy) < 20) {
            tap(Input.Button.CLAW);
        } else if (dy < -18 && Math.abs(dx) < 24 && p.onGround) {
            jump(Level.cell(p.centerX()));
            tap(Input.Button.CLAW);
        }
    }

    /** The final stage: keep near the dog, hop its barks and charges, claw it. */
    private void fightTheDog(World world) {
        Player p = world.player;
        Boss dog = world.boss;
        if (dog == null || dog.dead) {
            return;
        }
        double dx = dog.centerX() - p.centerX();
        boolean danger = false;
        for (Entity e : world.entities) {
            if (e instanceof Things.Bark && Math.abs(e.centerX() - p.centerX()) < 40
                    && Math.signum(p.centerX() - e.centerX()) == e.facing) {
                danger = true;
            }
        }
        if (dog instanceof Boss.Dog && ((Boss.Dog) dog).move == Boss.Dog.CHARGE && Math.abs(dx) < 70) {
            danger = true;
        }
        if (danger && p.onGround) {
            in.set(JUMP, true);
        } else if (p.onGround) {
            hold(JUMP, false);
        }
        if (Math.abs(dx) > 22) {
            hold(dx < 0 ? LEFT : RIGHT, true);
        } else {
            if (Math.signum(dx) != p.facing) {
                hold(dx < 0 ? LEFT : RIGHT, true);
            }
            tap(Input.Button.CLAW);
        }
    }

    private void clawAtCreatures(World world) {
        Player p = world.player;
        for (Entity e : world.entities) {
            if (e instanceof Enemy && !e.dead) {
                double dx = e.centerX() - p.centerX(), dy = e.centerY() - p.centerY();
                if (Math.abs(dy) < 14 && Math.abs(dx) < 22 && Math.signum(dx) == p.facing) {
                    tap(Input.Button.CLAW);
                    return;
                }
            }
        }
    }

    /** Off the planned path or not getting anywhere: try a rope, then hop about. */
    private void unstick(Player p) {
        if (!ropeTried && p.run.ropes > 0 && stuck > 2.5) {
            ropeTried = true;
            tap(Input.Button.ROPE);
            return;
        }
        if (stuck > 3) {
            hold((int) (stuck * 0.7) % 2 == 0 ? LEFT : RIGHT, true);
            if ((int) (stuck * 3) % 3 == 0) {
                jump(-1);
            } else {
                hold(UP, true);
            }
        }
    }
}
