package krawler;

/** The cave's residents. Each has one simple, readable habit. */
final class Creatures {

    static Enemy make(Spawn.Kind kind) {
        return switch (kind) {
            case MOUSE -> new Mouse();
            case SNAKE -> new Snake();
            case BAT -> new Bat();
            case SPIDER -> new Spider();
            case FROG -> new Frog();
            default -> throw new IllegalArgumentException(kind.name());
        };
    }

    /** Scurries back and forth along its ledge, fast, and squeaks. */
    static final class Mouse extends Enemy {
        Mouse() {
            super(Kind.MOUSE, "A MOUSE", 10, 7, 10, 20);
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            patrol(world, dt, 62);
            if (world.random.nextDouble() < dt * 0.15 && distanceToCat(world) < 120) {
                world.sfx(Sfx.SQUEAK);
            }
        }
    }

    /** Slides slowly along the ground, stopping now and then; takes two hits. */
    static final class Snake extends Enemy {
        private double rest;

        Snake() {
            super(Kind.SNAKE, "A SNAKE", 14, 9, 22, 20);
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            if (rest > 0) {
                rest -= dt;
                vx = 0;
                Physics.fall(this, dt);
                Physics.move(world.level, this, dt);
                return;
            }
            patrol(world, dt, 24);
            if (world.random.nextDouble() < dt * 0.3) {
                rest = 0.6 + world.random.nextDouble();
            }
        }
    }

    /** Sleeps hanging from the ceiling until the cat comes close, then swoops at it. */
    static final class Bat extends Enemy {
        boolean awake;

        Bat() {
            super(Kind.BAT, "A BAT", 10, 8, 10, 20);
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            Player cat = world.player;
            if (!awake) {
                if (distanceToCat(world) < 100 && cat.centerY() > y - 8) {
                    awake = true;
                    world.sfx(Sfx.FLAP);
                }
                return;
            }
            double dx = cat.centerX() - centerX(), dy = cat.centerY() - centerY() + Math.sin(anim * 5) * 14;
            double length = Math.max(1, Math.sqrt(dx * dx + dy * dy));
            double speed = cat.dead() ? 20 : 58;
            vx += (dx / length * speed - vx) * Math.min(1, dt * 3);
            vy += (dy / length * speed - vy) * Math.min(1, dt * 3);
            facing = vx < 0 ? -1 : 1;
            Physics.move(world.level, this, dt);
        }

        @Override
        void hurt(World world, double damage, double fromX) {
            awake = true;
            super.hurt(world, damage, fromX);
        }
    }

    /** Waits on the ceiling, drops on a cat passing underneath, then hops after it. */
    static final class Spider extends Enemy {
        boolean dropped;
        private double hop = 0.5;

        Spider() {
            super(Kind.SPIDER, "A SPIDER", 10, 8, 12, 20);
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            Player cat = world.player;
            if (!dropped) {
                boolean below = Math.abs(cat.centerX() - centerX()) < 14 && cat.y > y && cat.y - y < 140
                        && clearBelow(world.level, cat.y);
                if (below) {
                    dropped = true;
                } else {
                    return;
                }
            }
            Physics.fall(this, dt);
            Physics.move(world.level, this, dt);
            if (onGround) {
                vx = 0;
                hop -= dt;
                if (hop <= 0 && distanceToCat(world) < 160) {
                    facing = towardCat(world);
                    vx = facing * 70;
                    vy = -250;
                    hop = 0.9 + world.random.nextDouble() * 0.5;
                }
            }
        }

        private boolean clearBelow(Level level, double catY) {
            int col = Level.cell(centerX());
            for (int row = Level.cell(bottom()) ; row < Level.cell(catY); row++) {
                if (level.solid(col, row)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        void hurt(World world, double damage, double fromX) {
            dropped = true;
            super.hurt(world, damage, fromX);
        }
    }

    /** Sits still, then leaps at the cat in big hops when it is near. */
    static final class Frog extends Enemy {
        private double wait = 1;

        Frog() {
            super(Kind.FROG, "A FROG", 12, 9, 14, 20);
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            Physics.fall(this, dt);
            Physics.move(world.level, this, dt);
            if (hitWall != 0) {
                facing = -hitWall;
            }
            if (onGround) {
                vx = 0;
                wait -= dt;
                if (wait <= 0) {
                    boolean near = distanceToCat(world) < 130;
                    if (near) {
                        facing = towardCat(world);
                    }
                    vx = facing * (near ? 85 : 40);
                    vy = near ? -300 : -180;
                    wait = 1.2 + world.random.nextDouble() * 0.8;
                }
            }
        }
    }

    private Creatures() {}
}
