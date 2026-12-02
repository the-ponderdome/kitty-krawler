package krawler;

/**
 * A simple autopilot that plays the game through the same buttons a player uses: it follows
 * the Reach path to the exit, claws creatures in its way and restarts when it dies. It exists
 * to test that the stages really can be played (in JUnit and, with ?bot in the address, in the
 * browser); it is not part of normal play.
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
        if (!p.onGround && p.state == Player.State.NORMAL && aimCol >= 0) {
            // Mid-jump: carry it through to the planned landing before planning again.
            boolean rising = aimRow >= 0 && p.bottom() > (aimRow + 1) * Tile.SIZE + 1;
            steer(p, rising ? takeoffCol : aimCol);
            return;
        }
        replan -= dt;
        int index = indexOf(cell);
        if (path == null || replan <= 0 || index < 0) {
            path = Reach.path(level, cx, cy, level.exitX, level.exitY);
            replan = 0.4;
            index = path == null ? -1 : 0;
        }
        if (p.onGround && p.atExit(level)) {
            tap(UP);
            return;
        }
        clawAtCreatures(world);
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
