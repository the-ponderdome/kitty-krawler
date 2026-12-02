package krawler;

/** Traps in motion, the cat's tools, pots and crates, and loot. */
final class Things {

    /** A loose rock in the ceiling. It shakes when the cat walks under it, then drops. */
    static final class FallingRock extends Entity {
        double shake = -1;
        boolean falling;

        FallingRock() {
            super(Kind.ROCK, 12, 10);
        }

        @Override
        void update(World world, double dt) {
            Player cat = world.player;
            if (!falling) {
                if (shake < 0) {
                    int col = Level.cell(centerX());
                    boolean under = Math.abs(cat.centerX() - centerX()) < 18 && cat.y > y && cat.y - y < 180;
                    for (int row = Level.cell(bottom()); under && row < Level.cell(cat.y); row++) {
                        under = !world.level.solid(col, row);
                    }
                    if (under) {
                        shake = 0.4;
                        world.sfx(Sfx.ROCK);
                    }
                    return;
                }
                shake -= dt;
                if (shake > 0) {
                    return;
                }
                falling = true;
            }
            double speed = vy;
            Physics.fall(this, dt);
            Physics.move(world.level, this, dt);
            if (vy > 150) {
                world.hitByFalling(this);
            }
            if (onGround && speed > 100 || hitWall != 0 && onGround) {
                dead = true;
                world.debris(centerX(), bottom() - 3, 0x8a8078, 10);
                world.sfx(Sfx.BREAK);
                world.shake(2);
            }
        }

        @Override
        boolean hittable() {
            return true;
        }

        @Override
        void hurt(World world, int damage, double fromX) {
            // Claws can't hurt a rock, but a bomb breaks it.
            if (damage >= 10) {
                dead = true;
                world.debris(centerX(), centerY(), 0x8a8078, 10);
            }
        }

        @Override
        String killerName() {
            return "A FALLING ROCK";
        }
    }

    /** Shot by an arrow trap: flies straight until it hits something. */
    static final class Arrow extends Entity {
        Arrow(int facing) {
            super(Kind.ARROW, 10, 3);
            this.facing = facing;
            vx = facing * 330;
        }

        @Override
        void update(World world, double dt) {
            Physics.move(world.level, this, dt);
            if (hitWall != 0) {
                dead = true;
                world.debris(centerX(), centerY(), 0x9a7a52, 4);
                world.sfx(Sfx.HIT);
                return;
            }
            world.arrowHits(this);
        }

        @Override
        String killerName() {
            return "AN ARROW TRAP";
        }
    }

    /** A ball of yarn with a burning fuse. It bounces, then blows a hole in the cave. */
    static final class YarnBomb extends Entity {
        double fuse = 2.2;

        YarnBomb() {
            super(Kind.BOMB, 8, 8);
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            fuse -= dt;
            double fallSpeed = vy, sideSpeed = vx;
            Physics.fall(this, dt);
            Physics.move(world.level, this, dt);
            if (hitWall != 0) {
                vx = -sideSpeed * 0.5;
            }
            if (onGround) {
                if (fallSpeed > 90) {
                    vy = -fallSpeed * 0.35;
                    onGround = false;
                }
                vx *= Math.max(0, 1 - 6 * dt);
            }
            if (fuse <= 0) {
                dead = true;
                world.explode(centerX(), centerY());
            }
        }

        @Override
        boolean hittable() {
            return true;
        }

        @Override
        void hurt(World world, int damage, double fromX) {
            // A swipe bats it away; another explosion sets it off.
            if (damage >= 10) {
                fuse = Math.min(fuse, 0.05);
            } else {
                vx = (centerX() < fromX ? -1 : 1) * 160;
                vy = -120;
            }
        }

        @Override
        String killerName() {
            return "A YARN BOMB";
        }
    }

    /** A rope flying upward; where it stops it hangs down as a climbable line. */
    static final class RopeShot extends Entity {
        static final int RISE = 7;
        static final int LENGTH = 8;
        private final double startY;

        RopeShot(double x, double y) {
            super(Kind.ROPE_SHOT, 4, 4);
            this.x = x - 2;
            this.y = y;
            startY = y;
            vy = -460;
        }

        @Override
        void update(World world, double dt) {
            Level level = world.level;
            int col = Level.cell(centerX());
            double next = y + vy * dt;
            boolean blocked = level.solid(col, Level.cell(next));
            if (blocked || startY - next > RISE * Tile.SIZE) {
                dead = true;
                int top = Level.cell(blocked ? y : next);
                world.hangRope(col, top, LENGTH);
                return;
            }
            y = next;
        }
    }

    /** A clay pot or a wooden crate. Claws, bombs and arrows break it open. */
    static final class Breakable extends Entity {
        Breakable(Kind kind) {
            super(kind, 12, 12);
        }

        @Override
        void update(World world, double dt) {
            tumble(world, dt, 8);
        }

        @Override
        boolean hittable() {
            return true;
        }

        @Override
        void died(World world) {
            world.breakOpen(this);
        }
    }

    /** Gold, gems and supplies. Walk over them to pick them up. */
    static final class Pickup extends Entity {
        final int value;
        /** For gems: 0 emerald, 1 sapphire, 2 ruby. */
        final int color;
        /** Seconds before it can be picked up, so loot can fly out first. */
        double delay;

        Pickup(Kind kind, int value, int color) {
            super(kind, kind == Kind.GOLD ? 6 : 8, kind == Kind.GOLD ? 5 : 8);
            this.value = value;
            this.color = color;
        }

        static Pickup gold(boolean big) {
            return big ? new Pickup(Kind.BIG_GOLD, 500, 0) : new Pickup(Kind.GOLD, 100, 0);
        }

        static Pickup gem(int color) {
            return new Pickup(Kind.GEM, 800 + 400 * color, color);
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            delay -= dt;
            double fallSpeed = vy;
            tumble(world, dt, 5);
            if (onGround && fallSpeed > 120) {
                vy = -fallSpeed * 0.3;
                onGround = false;
            }
        }
    }

    private Things() {}
}
