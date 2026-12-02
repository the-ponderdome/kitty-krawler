package krawler;

import java.util.ArrayList;
import java.util.List;

/**
 * The cat: running, variable-height jumps, ledge grabs, ladders and ropes, crouching, looking
 * around, fall damage, stuns, and its claws, yarn bombs and ropes.
 */
final class Player extends Body {
    enum State { NORMAL, CLIMB, HANG, STUNNED, DEAD }

    static final double WIDTH = 10, HEIGHT = 13;
    static final double CLIMB_SPEED = 72;
    /** Falls longer than this (in pixels) hurt and stun. */
    static final double HURT_FALL = 10 * Tile.SIZE;
    static final double SWIPE = 0.22, SWIPE_ACTIVE = 0.12, SWIPE_COOLDOWN = 0.3;

    final Run run;
    State state = State.NORMAL;
    int facing = 1;
    double invuln, stunTime, flash, anim;
    double coyote, jumpBuffer, grabCooldown, dropTime;
    double swipe, swipeCooldown, lookTime;
    /** -1 while looking up, 1 while looking down. */
    int look;
    boolean crouching, jumping;
    /** The lowest the feet have been (highest point) since the cat last stood or held on. */
    double peakBottom;
    /** Where the feet were before this step, for stomping. */
    double prevBottom;
    /** The column of the ladder or rope being climbed. */
    int climbCol;
    /** Things the current swipe has already hit. */
    final List<Entity> clawed = new ArrayList<>();
    /** Jumps left before landing again (from the Feather Wand). */
    int airJumps;
    /** Seconds standing still, seconds since the last hurt, seconds of Zoomies left. */
    double still, sinceHurt = 99, zoom;

    Player(Run run) {
        super(WIDTH, HEIGHT);
        this.run = run;
    }

    boolean dead() {
        return state == State.DEAD;
    }

    /** Whether the claws are out and can hit things this step. */
    boolean clawing() {
        return swipe > SWIPE - SWIPE_ACTIVE;
    }

    /** The area the claws reach: in front of the cat. */
    double[] clawBox() {
        double reach = 15 + run.stats.reach;
        return new double[] {facing > 0 ? x + w - 3 : x - reach + 3, y - 2, reach, h + 3};
    }

    void update(World world, Input in, double dt) {
        anim += dt;
        invuln -= dt;
        flash -= dt;
        grabCooldown -= dt;
        swipe -= dt;
        swipeCooldown -= dt;
        dropTime -= dt;
        zoom -= dt;
        sinceHurt += dt;
        still = onGround && Math.abs(vx) < 1 && state == State.NORMAL ? still + dt : 0;
        prevBottom = bottom();
        switch (state) {
            case DEAD -> {
                double fallSpeed = vy;
                Physics.fall(this, dt);
                Physics.move(world.level, this, dt);
                if (onGround) {
                    vx *= 0.85;
                    if (fallSpeed > 150) {
                        vy = -fallSpeed * 0.3;
                    }
                }
            }
            case STUNNED -> {
                stunTime -= dt;
                boolean was = onGround;
                double fallSpeed = vy;
                Physics.fall(this, dt);
                Physics.move(world.level, this, dt);
                if (onGround) {
                    vx *= Math.max(0, 1 - 8 * dt);
                }
                landed(world, was, fallSpeed);
                if (stunTime <= 0 && state == State.STUNNED) {
                    state = State.NORMAL;
                }
            }
            case HANG -> hang(world, in);
            case CLIMB -> climb(world, in, dt);
            case NORMAL -> normal(world, in, dt);
        }
    }

    // ---------------------------------------------------------------- on foot and in the air

    private void normal(World world, Input in, double dt) {
        Level level = world.level;
        int dir = in.dirX();
        boolean up = in.held(Input.Button.UP), down = in.held(Input.Button.DOWN);
        crouching = onGround && down;

        double target = dir * run.speed() * (zoom > 0 ? 1.5 : 1) * (crouching ? 0.45 : 1);
        double grip = level.theme.grip;
        double accel;
        if (onGround) {
            accel = (dir != 0 ? 1500 : 1700) * grip;
        } else {
            accel = 1000;
        }
        vx = approach(vx, target, accel * dt);
        if (dir != 0 && swipe <= 0) {
            facing = dir;
        }

        coyote = onGround ? 0.09 : coyote - dt;
        if (onGround) {
            airJumps = run.stats.airJumps;
        }
        jumpBuffer = in.pressed(Input.Button.JUMP) ? 0.12 : jumpBuffer - dt;
        if (in.pressed(Input.Button.JUMP) && coyote <= 0 && airJumps > 0) {
            // A jump in mid air, with a puff of feathers.
            airJumps--;
            jumpBuffer = 0;
            vy = -run.jumpSpeed() * 0.9;
            jumping = true;
            world.sfx(Sfx.JUMP);
            for (int i = 0; i < 6; i++) {
                world.particles.add(new Particle(centerX(), bottom(), (i - 2.5) * 18, 30, 0.35, 0x58d8d0, 1, 0));
            }
        } else if (jumpBuffer > 0 && coyote > 0) {
            jumpBuffer = 0;
            coyote = 0;
            if (down && onGround && onLadderTop(level)) {
                dropTime = 0.25;
            } else {
                vy = -run.jumpSpeed();
                jumping = true;
                onGround = false;
                world.sfx(Sfx.JUMP);
            }
        }
        if (jumping && vy < 0 && !in.held(Input.Button.JUMP)) {
            vy *= 0.45;
            jumping = false;
        }
        if (vy >= 0) {
            jumping = false;
        }
        dropThrough = dropTime > 0;

        // Chests and the cat flap come before climbing a rope or ladder hanging in front of them.
        if (in.pressed(Input.Button.UP) && onGround && world.interact()) {
            return;
        }
        int col = Level.cell(centerX());
        if (up && grabCooldown <= 0 && level.climbable(col, Level.cell(centerY()))) {
            startClimb(col);
            return;
        }
        if (onGround && down && level.climbable(col, Level.cell(bottom() + 1))
                && !level.solid(col, Level.cell(bottom() + 1))) {
            startClimb(col);
            y += 4;
            return;
        }

        if (onGround && dir == 0 && (up || down)) {
            lookTime += dt;
        } else {
            lookTime = 0;
        }
        look = lookTime > 0.45 ? (up ? -1 : 1) : 0;

        tools(world, in, up, down);

        boolean was = onGround;
        double fallSpeed = vy;
        Physics.fall(this, dt);
        Physics.move(level, this, dt);
        landed(world, was, fallSpeed);
        if (state == State.NORMAL && !onGround && vy > 0 && dir != 0 && !down && grabCooldown <= 0) {
            tryGrab(world, dir);
        }
    }

    private boolean onLadderTop(Level level) {
        int row = Level.cell(bottom() + 1);
        for (int col = Level.cell(x); col <= Level.cell(x + w - 0.01); col++) {
            if (level.solid(col, row)) {
                return false;
            }
        }
        return true;
    }

    /** Fall damage, spikes and the thump of landing. */
    private void landed(World world, boolean wasOnGround, double fallSpeed) {
        Level level = world.level;
        if (fallSpeed > 40 && level.get(Level.cell(centerX()), Level.cell(bottom() - 1)) == Tile.SPIKES) {
            die(world, "SPIKES");
            return;
        }
        if (onGround && !wasOnGround) {
            double drop = bottom() - peakBottom;
            if (drop >= HURT_FALL) {
                invuln = 0;
                hurt(world, run.maxHealth() * (drop >= 2 * HURT_FALL ? 0.5 : 0.25), "A LONG FALL", centerX(), true);
                // A hard landing knocks the wind out, not the cat sideways.
                vx = 0;
                vy = 0;
                world.shake(4);
                world.dust(centerX(), bottom(), 8);
            } else if (fallSpeed > 220) {
                world.sfx(Sfx.LAND);
                world.dust(centerX(), bottom(), 3);
            }
        }
        if (onGround) {
            peakBottom = bottom();
        } else {
            peakBottom = Math.min(peakBottom, bottom());
        }
    }

    // ---------------------------------------------------------------- ledges

    /** Catches the edge of a block when the cat's head drops past its top while pushing into it. */
    void tryGrab(World world, int dir) {
        Level level = world.level;
        int col = dir > 0 ? Level.cell(x + w + 0.5) : Level.cell(x - 0.5);
        double gap = dir > 0 ? col * Tile.SIZE - (x + w) : x - (col + 1) * Tile.SIZE;
        if (gap > 1) {
            return;
        }
        int row = Level.cell(y + 3);
        double top = row * Tile.SIZE;
        boolean nearTop = y + 3 >= top && y + 3 < top + 9;
        if (nearTop && level.solid(col, row) && !level.solid(col, row - 1)
                && !level.solid(Level.cell(centerX()), row - 1)) {
            state = State.HANG;
            airJumps = run.stats.airJumps;
            facing = dir;
            vx = vy = 0;
            y = top - 3;
            x = dir > 0 ? col * Tile.SIZE - w : (col + 1) * Tile.SIZE;
            jumping = false;
            peakBottom = bottom();
            world.sfx(Sfx.LEDGE);
        }
    }

    private void hang(World world, Input in) {
        Level level = world.level;
        vx = vy = 0;
        int col = facing > 0 ? Level.cell(x + w + 0.5) : Level.cell(x - 0.5);
        int row = Level.cell(y + 6);
        if (!level.solid(col, row)) {
            letGo(0.2);
            return;
        }
        boolean down = in.held(Input.Button.DOWN);
        if (in.pressed(Input.Button.JUMP)) {
            letGo(0.25);
            if (!down) {
                vy = -run.jumpSpeed() * 0.9;
                jumping = true;
                world.sfx(Sfx.JUMP);
            }
            return;
        }
        if (in.held(Input.Button.UP) && level.open(col, row - 1)) {
            // Pull up onto the ledge.
            state = State.NORMAL;
            x = col * Tile.SIZE + (Tile.SIZE - w) / 2;
            y = row * Tile.SIZE - h;
            onGround = true;
            peakBottom = bottom();
            return;
        }
        if (in.pressed(Input.Button.DOWN)) {
            letGo(0.3);
            return;
        }
        tools(world, in, false, false);
    }

    private void letGo(double cooldown) {
        state = State.NORMAL;
        grabCooldown = cooldown;
    }

    // ---------------------------------------------------------------- ladders, vines and ropes

    void startClimb(int col) {
        state = State.CLIMB;
        airJumps = run.stats.airJumps;
        climbCol = col;
        x = col * Tile.SIZE + (Tile.SIZE - w) / 2;
        vx = vy = 0;
        jumping = false;
        crouching = false;
        peakBottom = bottom();
    }

    private void climb(World world, Input in, double dt) {
        Level level = world.level;
        boolean up = in.held(Input.Button.UP), down = in.held(Input.Button.DOWN);
        dropThrough = true;
        peakBottom = bottom();
        if (in.pressed(Input.Button.JUMP)) {
            state = State.NORMAL;
            grabCooldown = 0.25;
            dropThrough = false;
            if (!down) {
                vy = -run.jumpSpeed() * 0.85;
                jumping = true;
                world.sfx(Sfx.JUMP);
            }
            return;
        }
        tools(world, in, false, down);
        int dirY = (down ? 1 : 0) - (up ? 1 : 0);
        vx = 0;
        vy = dirY * CLIMB_SPEED;
        anim += dirY != 0 ? dt * 2 : 0;
        if (dirY < 0) {
            double nextCenter = centerY() + vy * dt;
            if (!level.climbable(climbCol, Level.cell(nextCenter))) {
                int row = Level.cell(centerY());
                if (level.ladderTop(climbCol, row)) {
                    // Step off the top of the ladder.
                    y = row * Tile.SIZE - h;
                    state = State.NORMAL;
                    dropThrough = false;
                    vy = 0;
                    onGround = true;
                    return;
                }
                vy = 0;
            }
        }
        Physics.move(level, this, dt);
        boolean holding = level.climbable(climbCol, Level.cell(centerY()))
                || level.climbable(climbCol, Level.cell(bottom() - 1));
        if (dirY > 0 && onGround || !holding) {
            state = State.NORMAL;
            dropThrough = false;
        }
    }

    // ---------------------------------------------------------------- claws, bombs, ropes

    private void tools(World world, Input in, boolean up, boolean down) {
        if (in.pressed(Input.Button.CLAW) && swipeCooldown <= 0 && state != State.CLIMB) {
            swipe = SWIPE;
            swipeCooldown = run.clawCooldown();
            clawed.clear();
            world.sfx(Sfx.CLAW);
        }
        if (in.pressed(Input.Button.BOMB) && run.bombs > 0) {
            run.bombs--;
            world.throwBomb(this, up, down && onGround);
        }
        if (in.pressed(Input.Button.ROPE) && run.ropes > 0) {
            run.ropes--;
            world.throwRope(this);
        }
    }

    // ---------------------------------------------------------------- getting hurt

    void hurt(World world, double damage, String cause, double fromX, boolean stun) {
        if (state == State.DEAD || invuln > 0) {
            return;
        }
        if (world.chance(run.stats.block)) {
            // Fluffy Fur shrugged it off.
            invuln = 0.5;
            world.texts.add(new World.Text(centerX(), y - 2, "BLOCKED", 0xe8e0d0, 0.8));
            world.sfx(Sfx.BLOCK);
            return;
        }
        sinceHurt = 0;
        double soak = Math.min(run.shield, damage);
        run.shield -= soak;
        run.health -= damage - soak;
        flash = 0.3;
        invuln = 1.2;
        world.shake(3);
        world.sfx(Sfx.HURT);
        world.hurtBurst(centerX(), centerY());
        vx = (centerX() < fromX ? -1 : 1) * 120;
        vy = Math.min(vy, -160);
        jumping = false;
        if (run.health <= 0) {
            run.health = 0;
            die(world, cause);
            return;
        }
        if (state == State.HANG || state == State.CLIMB) {
            state = State.NORMAL;
            grabCooldown = 0.3;
        }
        if (stun) {
            state = State.STUNNED;
            stunTime = 1.2;
            world.sfx(Sfx.STUN);
        }
    }

    void die(World world, String cause) {
        if (state == State.DEAD) {
            return;
        }
        for (Item item : Item.values()) {
            int n = run.count(item);
            if (n > 0 && item.saves(world, n)) {
                // Back on all four paws.
                run.health = run.maxHealth();
                state = State.NORMAL;
                invuln = 2.5;
                vy = -320;
                flash = 0.5;
                world.announce(item.title + "!", item.tier.color);
                world.flashes.add(new double[] {centerX(), centerY(), 90, 0.8, 0.8});
                world.sfx(Sfx.LIFE);
                return;
            }
        }
        run.health = 0;
        state = State.DEAD;
        run.cause = cause;
        vy = -220;
        flash = 0.3;
        dropThrough = false;
        world.sfx(Sfx.DEATH);
        world.shake(5);
    }

    static double approach(double value, double target, double step) {
        if (value < target) {
            return Math.min(target, value + step);
        }
        return Math.max(target, value - step);
    }
}
