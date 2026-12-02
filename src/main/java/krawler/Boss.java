package krawler;

/**
 * The bosses that come out when a cat flap wakes, one per biome, and the big dog waiting at the
 * end of the run. Each telegraphs its big move (a crouch, a puff, a shake) so it can be read
 * and dodged. Jumping on a boss hurts it but does not squash it.
 */
abstract class Boss extends Enemy {
    final String title;

    Boss(Kind kind, String name, String title, double w, double h, double hp, double damage) {
        super(kind, name, w, h, hp, damage);
        this.title = title;
        knock = 12;
        worth = 15;
    }

    /** The boss for a biome's cat flap. */
    static Boss forTheme(Theme theme) {
        return switch (theme) {
            case JUNGLE -> new Toad();
            case ICE -> new FrostBat();
            case DOGHOUSE -> new Dog();
            default -> new RatKing();
        };
    }

    /** Seconds since it last touched the cat or was hit. */
    private double lost;

    /**
     * Bosses do not find their way through caves, so one that has neither touched the cat nor
     * been hit for a while (stuck behind a wall, or on the wrong floor) vanishes in a puff and
     * turns up again close by. A boss fight is never a stand-off.
     */
    void track(World world, double dt) {
        Player cat = world.player;
        boolean engaged = flash > 0 || overlaps(cat.x - 4, cat.y - 4, cat.w + 8, cat.h + 8);
        // A flier with no straight way to the cat is wedged behind rock: give up on it sooner.
        double rate = flies() && !world.clearWay(this, cat.centerX(), cat.centerY()) ? 2 : 1;
        lost = !engaged && !cat.dead() && warp <= 0 ? lost + dt * rate : 0;
        if (lost > 6) {
            double ox = centerX(), oy = centerY();
            if (world.place(this, Level.cell(cat.centerX()), Level.cell(cat.centerY()), 7, flies(), 3, true)) {
                world.puff(ox, oy);
                world.puff(centerX(), centerY());
                warp = 0.8;
                vx = vy = 0;
                world.sfx(Sfx.SPAWN);
            }
            lost = 0;
        }
    }

    /** Whether it flies, and so wants open air rather than floor to appear in. */
    boolean flies() {
        return false;
    }

    /** A bomb or a falling rock takes a tenth of its health, not all of it. */
    @Override
    void blast(World world, double fromX, double fromY) {
        world.strike(this, maxHp * 0.1, fromX, false, 0xffd24a);
    }

    /** Whether it is winding up a big move, for the renderer to show. */
    boolean windingUp() {
        return false;
    }

    // ---------------------------------------------------------------- the mines

    /** A huge rat in a crown. Runs at the cat, hops up ledges, and crouches before a pounce. */
    static final class RatKing extends Boss {
        private double pounce = 2.5, crouch;

        RatKing() {
            super(Kind.RAT_KING, "THE RAT KING", "THE RAT KING", 22, 14, 220, 25);
        }

        @Override
        boolean windingUp() {
            return crouch > 0;
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            Player cat = world.player;
            double dx = cat.centerX() - centerX(), dy = cat.bottom() - bottom();
            if (crouch > 0) {
                crouch -= dt;
                vx = 0;
                if (crouch <= 0) {
                    facing = towardCat(world);
                    vx = facing * 175;
                    vy = -270;
                    world.sfx(Sfx.SQUEAK);
                }
            } else if (onGround && flash <= 0) {
                if (Math.abs(dx) > 6 && !cat.dead()) {
                    facing = towardCat(world);
                }
                vx = facing * 74;
                pounce -= dt;
                if (pounce <= 0 && Math.abs(dx) < 130 && Math.abs(dy) < 40) {
                    crouch = 0.45;
                    pounce = 2 + world.random.nextDouble() * 1.2;
                } else if (dy < -40 && Math.abs(dx) < 90 && world.random.nextDouble() < dt * 1.5) {
                    // The cat is up on a ledge: jump after it.
                    vy = -400;
                }
            }
            Physics.fall(this, dt);
            Physics.move(world.level, this, dt);
            if (hitWall != 0 && onGround) {
                vy = -330;
                onGround = false;
            }
        }
    }

    // ---------------------------------------------------------------- the jungle

    /** A giant toad. Puffs up, then leaps at the cat; the landing shakes the ground around it. */
    static final class Toad extends Boss {
        private double wait = 1.5;
        private boolean airborne;

        Toad() {
            super(Kind.TOAD, "THE GIANT TOAD", "THE GIANT TOAD", 24, 18, 260, 25);
        }

        @Override
        boolean windingUp() {
            return onGround && wait < 0.45;
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            Player cat = world.player;
            Physics.fall(this, dt);
            Physics.move(world.level, this, dt);
            if (airborne && onGround) {
                airborne = false;
                world.quake(this, 60, touchDamage() * 0.75);
            }
            if (!onGround) {
                return;
            }
            vx = 0;
            wait -= dt;
            if (wait <= 0) {
                double dx = cat.centerX() - centerX();
                facing = dx < 0 ? -1 : 1;
                vx = Math.max(-170, Math.min(170, dx * 1.4));
                vy = cat.bottom() < bottom() - 24 ? -440 : -330;
                airborne = true;
                wait = 1.2 + world.random.nextDouble() * 0.6;
                world.sfx(Sfx.JUMP);
            }
        }
    }

    // ---------------------------------------------------------------- the ice caves

    /** A giant frost bat. Hovers over the cat, shakes, then dives straight at where the cat was. */
    static final class FrostBat extends Boss {
        private int phase;
        private double timer = 2, aimX, aimY;

        FrostBat() {
            super(Kind.FROST_BAT, "THE FROST BAT", "THE FROST BAT", 24, 16, 220, 25);
        }

        @Override
        boolean flies() {
            return true;
        }

        @Override
        boolean windingUp() {
            return phase == 1;
        }

        boolean diving() {
            return phase == 2;
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            Player cat = world.player;
            timer -= dt;
            switch (phase) {
                case 0 -> {
                    double tx = cat.centerX() + Math.sin(anim * 1.3) * 36 - centerX();
                    // Hover well over the cat, but under any low ceiling above it.
                    double room = 0;
                    while (room < 58 && !world.level.solidAt(cat.centerX(), cat.centerY() - room - h)) {
                        room += 4;
                    }
                    double ty = cat.centerY() - room - centerY();
                    double length = Math.max(1, Math.sqrt(tx * tx + ty * ty));
                    double speed = Math.min(85, length * 2);
                    vx += (tx / length * speed - vx) * Math.min(1, dt * 3);
                    vy += (ty / length * speed - vy) * Math.min(1, dt * 3);
                    facing = cat.centerX() < centerX() ? -1 : 1;
                    if (timer <= 0 && !cat.dead()
                            && !world.clearWay(this, cat.centerX(), cat.centerY())) {
                        // No dive into rock: wait for a clear way at the cat.
                        timer = 0.3;
                    } else if (timer <= 0 && !cat.dead()) {
                        phase = 1;
                        timer = 0.5;
                        vx = vy = 0;
                        world.sfx(Sfx.FLAP);
                    }
                }
                case 1 -> {
                    vx = vy = 0;
                    if (timer <= 0) {
                        double dx = cat.centerX() - centerX(), dy = cat.centerY() - centerY();
                        double length = Math.max(1, Math.sqrt(dx * dx + dy * dy));
                        aimX = dx / length;
                        aimY = dy / length;
                        phase = 2;
                        timer = 1;
                    }
                }
                case 2 -> {
                    vx = aimX * 240;
                    vy = aimY * 240;
                }
                default -> {
                    vx *= Math.max(0, 1 - 3 * dt);
                    vy = -50;
                    if (timer <= 0) {
                        phase = 0;
                        timer = 1.6 + world.random.nextDouble();
                    }
                }
            }
            Physics.move(world.level, this, dt);
            if (phase == 2 && (timer <= 0 || hitWall != 0 || hitCeiling || onGround)) {
                if (onGround || hitWall != 0) {
                    world.shake(2);
                    world.dust(centerX(), bottom(), 6);
                }
                phase = 3;
                timer = 0.8;
            }
        }
    }

    // ---------------------------------------------------------------- the dog house

    /**
     * The big dog. Walks after the cat, then barks rings of sound along the floor, charges until
     * it hits a wall (and sits there dazed), or leaps and lands with a thump. Below half health it
     * is faster and barks twice.
     */
    static final class Dog extends Boss {
        static final int WALK = 0, BARK = 1, CHARGE_UP = 2, CHARGE = 3, DAZED = 4, LEAP_UP = 5, LEAP = 6;
        int move = WALK;
        private double timer = 1.5;
        private int barks;

        Dog() {
            super(Kind.DOG, "THE BIG DOG", "THE BIG DOG", 34, 22, 800, 35);
        }

        boolean angry() {
            return hp < maxHp / 2;
        }

        @Override
        boolean windingUp() {
            return move == BARK || move == CHARGE_UP || move == LEAP_UP;
        }

        @Override
        void update(World world, double dt) {
            anim += dt;
            Player cat = world.player;
            double pace = angry() ? 1.35 : 1;
            timer -= dt * pace;
            switch (move) {
                case WALK -> {
                    facing = towardCat(world);
                    if (onGround && flash <= 0) {
                        vx = facing * 52 * pace;
                    }
                    if (timer <= 0) {
                        choose(world);
                    }
                }
                case BARK -> {
                    vx = 0;
                    if (timer <= 0) {
                        Things.Bark bark = new Things.Bark(facing, touchDamage() * 0.75);
                        bark.x = facing > 0 ? x + w : x - bark.w;
                        bark.y = bottom() - bark.h;
                        world.entities.add(bark);
                        world.sfx(Sfx.BARK);
                        world.texts.add(new World.Text(centerX(), y - 4, "WOOF!", 0xffd24a));
                        if (--barks > 0) {
                            timer = 0.4;
                        } else {
                            move = WALK;
                            timer = 1 + world.random.nextDouble();
                        }
                    }
                }
                case CHARGE_UP -> {
                    vx = 0;
                    if (world.random.nextDouble() < dt * 20) {
                        world.dust(facing > 0 ? x : x + w, bottom(), 1);
                    }
                    if (timer <= 0) {
                        move = CHARGE;
                        timer = 3;
                    }
                }
                case CHARGE -> {
                    vx = facing * 230 * pace;
                    if (hitWall != 0 || timer <= 0) {
                        move = DAZED;
                        timer = 1.3;
                        vx = -facing * 60;
                        vy = -150;
                        world.shake(6);
                        world.sfx(Sfx.BOOM);
                        world.debris(facing > 0 ? x + w : x, centerY(), world.level.theme.dirt[0], 10);
                    }
                }
                case DAZED -> {
                    if (onGround) {
                        vx = 0;
                    }
                    if (timer <= 0) {
                        move = WALK;
                        timer = 1.2;
                    }
                }
                case LEAP_UP -> {
                    vx = 0;
                    if (timer <= 0) {
                        double dx = cat.centerX() - centerX();
                        facing = dx < 0 ? -1 : 1;
                        vx = Math.max(-200, Math.min(200, dx * 1.3));
                        vy = -440;
                        move = LEAP;
                        timer = 3;
                    }
                }
                default -> {
                    if (onGround && vy >= 0 && timer < 2.9) {
                        world.quake(this, 80, touchDamage() * 0.75);
                        move = WALK;
                        timer = 1.2;
                    }
                }
            }
            Physics.fall(this, dt);
            Physics.move(world.level, this, dt);
            if (move == WALK && hitWall != 0 && onGround) {
                vy = -360;
            }
        }

        private void choose(World world) {
            double roll = world.random.nextDouble();
            if (roll < 0.4) {
                move = BARK;
                barks = angry() ? 2 : 1;
                timer = 0.55;
            } else if (roll < 0.72) {
                move = CHARGE_UP;
                timer = 0.7;
                facing = towardCat(world);
            } else {
                move = LEAP_UP;
                timer = 0.4;
            }
        }
    }
}
