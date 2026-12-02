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
        void hurt(World world, double damage, double fromX) {
            // Claws can't hurt a rock.
        }

        @Override
        void blast(World world, double fromX, double fromY) {
            dead = true;
            world.debris(centerX(), centerY(), 0x8a8078, 10);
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
        void hurt(World world, double damage, double fromX) {
            // A swipe bats it away.
            vx = (centerX() < fromX ? -1 : 1) * 160;
            vy = -120;
        }

        @Override
        void blast(World world, double fromX, double fromY) {
            // Another explosion sets it off.
            fuse = Math.min(fuse, 0.05);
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

        /** Values are before difficulty: richer later, as prices are. */
        static Pickup gold(boolean big) {
            return big ? new Pickup(Kind.BIG_GOLD, 10, 0) : new Pickup(Kind.GOLD, 4, 0);
        }

        static Pickup gem(int color) {
            return new Pickup(Kind.GEM, 15 + 5 * color, color);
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

    /** Something to spend gold on. Press Up at it to pay and open it. */
    static final class Chest extends Entity {
        enum Type {
            SMALL("CHEST", 25, 14, 10), LARGE("BIG CHEST", 50, 18, 13), RARE("GOLDEN CHEST", 250, 16, 12),
            SHRINE("LUCKY CAT", 20, 12, 16);

            final String title;
            /** Price at the start of a run; it grows with the difficulty. */
            final int base;
            final double w, h;

            Type(String title, int base, double w, double h) {
                this.title = title;
                this.base = base;
                this.w = w;
                this.h = h;
            }
        }

        /** A lucky cat pays out at most this many times. */
        static final int SHRINE_WINS = 2;
        /** And each try pays out with this chance. */
        static final double SHRINE_CHANCE = 0.45;

        final Type type;
        int price;
        boolean open;
        int wins;
        /** Seconds since it was last used, for a little wobble. */
        double used = 9;

        Chest(Type type, int price) {
            super(Kind.CHEST, type.w, type.h);
            this.type = type;
            this.price = price;
        }

        @Override
        void update(World world, double dt) {
            used += dt;
            tumble(world, dt, 8);
        }

        /** Which tier of item comes out, for a roll from 0 to 1, as Risk of Rain 2's chests. */
        Item.Tier tier(double roll) {
            return switch (type) {
                case SMALL, SHRINE -> roll < 0.79 ? Item.Tier.COMMON : roll < 0.99 ? Item.Tier.UNCOMMON : Item.Tier.RARE;
                case LARGE -> roll < 0.8 ? Item.Tier.UNCOMMON : Item.Tier.RARE;
                case RARE -> Item.Tier.RARE;
            };
        }
    }

    /** An item waiting on the ground, glowing in its tier's color. Walk into it to take it. */
    static final class ItemDrop extends Entity {
        final Item item;
        double delay = 0.5;

        ItemDrop(Item item) {
            super(Kind.ITEM, 10, 10);
            this.item = item;
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            delay -= dt;
            double fallSpeed = vy;
            tumble(world, dt, 4);
            if (onGround && fallSpeed > 120) {
                vy = -fallSpeed * 0.35;
                onGround = false;
            }
        }
    }

    /** A bark from the big dog: a ring of sound that rolls along the ground. Jump over it. */
    static final class Bark extends Entity {
        final double damage;
        double life = 3;

        Bark(int facing, double damage) {
            super(Kind.BARK, 10, 12);
            this.facing = facing;
            this.damage = damage;
            vx = facing * 150;
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            life -= dt;
            Physics.move(world.level, this, dt);
            if (hitWall != 0 || life <= 0) {
                dead = true;
                world.dust(centerX(), bottom(), 5);
            }
        }

        @Override
        double touchDamage() {
            return damage;
        }

        @Override
        String killerName() {
            return "A BARK";
        }
    }

    private Things() {}
}
