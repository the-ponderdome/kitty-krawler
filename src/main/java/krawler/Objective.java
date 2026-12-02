package krawler;

/**
 * The stage objective, like Risk of Rain 2's teleporter: a cat flap hidden somewhere in the
 * cave. Waking it starts a charge and brings out the boss. The charge only fills while the cat
 * stays close. Once it is full and the boss is dead, the flap opens and leads to the next stage.
 */
final class Objective {
    enum State { IDLE, CHARGING, OPEN }

    /** Seconds of standing close it takes to fill the charge. */
    static final double CHARGE_TIME = 75;
    /** How close counts, in pixels from the flap. */
    static final double RADIUS = 7 * Tile.SIZE;

    State state = State.IDLE;
    /** From 0 to 1. */
    double charge;

    /** Wakes the flap; true if it was waiting to be woken. */
    boolean activate() {
        if (state != State.IDLE) {
            return false;
        }
        state = State.CHARGING;
        return true;
    }

    /** Fills the charge while the cat is close; true on the step the flap opens. */
    boolean update(double dt, boolean catClose, boolean bossAlive) {
        if (state != State.CHARGING) {
            return false;
        }
        if (catClose) {
            charge = Math.min(1, charge + dt / CHARGE_TIME);
        }
        if (charge >= 1 && !bossAlive) {
            state = State.OPEN;
            return true;
        }
        return false;
    }

    boolean charging() {
        return state == State.CHARGING;
    }

    boolean open() {
        return state == State.OPEN;
    }

    static boolean close(double dx, double dy) {
        return dx * dx + dy * dy <= RADIUS * RADIUS;
    }
}
