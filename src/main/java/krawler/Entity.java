package krawler;

/** A thing in a stage other than the cat: creatures, traps in motion, loot, chests and pots. */
abstract class Entity extends Body {
    /** What it is, for drawing and for the rules that care. */
    enum Kind {
        MOUSE, SNAKE, BAT, SPIDER, FROG,
        RAT_KING, TOAD, FROST_BAT, DOG,
        ROCK, ARROW, BOMB, ROPE_SHOT, BARK,
        POT, CRATE, CHEST, ITEM,
        GOLD, BIG_GOLD, GEM, BOMB_BAG, ROPE_PILE,
    }

    final Kind kind;
    boolean dead;
    double hp = 1;
    int facing = 1;
    /** How hard a hit pushes it back, in pixels per second. */
    double knock = 90;
    /** Seconds left of the white flash after a hit. */
    double flash;
    /** A clock for animation. */
    double anim;

    Entity(Kind kind, double w, double h) {
        super(w, h);
        this.kind = kind;
    }

    abstract void update(World world, double dt);

    /** Whether claws, arrows and bombs can hurt it. */
    boolean hittable() {
        return false;
    }

    /** How much touching it hurts the cat (0 for harmless things). */
    double touchDamage() {
        return 0;
    }

    /** What to put on the death screen when this killed the cat. */
    String killerName() {
        return "SOMETHING";
    }

    /** Whether jumping on it hurts it. */
    boolean stompable() {
        return false;
    }

    void hurt(World world, double damage, double fromX) {
        if (dead || !hittable()) {
            return;
        }
        hp -= damage;
        flash = 0.15;
        vx = (centerX() < fromX ? -1 : 1) * knock;
        if (hp <= 0) {
            dead = true;
            died(world);
        } else {
            world.sfx(Sfx.HIT);
        }
    }

    /** A bomb went off nearby, or a rock landed on it. */
    void blast(World world, double fromX, double fromY) {
        hurt(world, 9999, fromX);
    }

    /** Called once when it is destroyed by a hit. */
    void died(World world) {}

    /** Plain gravity, movement and friction for things that just sit or tumble. */
    void tumble(World world, double dt, double friction) {
        Physics.fall(this, dt);
        Physics.move(world.level, this, dt);
        if (onGround) {
            vx *= Math.max(0, 1 - friction * dt);
            if (Math.abs(vx) < 2) {
                vx = 0;
            }
        }
    }
}
