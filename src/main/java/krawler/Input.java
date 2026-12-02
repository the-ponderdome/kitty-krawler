package krawler;

/**
 * The buttons the game knows about, whatever the device. The page sets held states from the
 * keyboard and gamepad; a press is latched until a game step reads it, so even a tap shorter
 * than a frame is never lost.
 */
final class Input {
    enum Button { LEFT, RIGHT, UP, DOWN, JUMP, CLAW, BOMB, ROPE, START, RESTART, BACK }

    private final boolean[] held = new boolean[Button.values().length];
    private final boolean[] pressed = new boolean[Button.values().length];

    void set(Button b, boolean down) {
        if (down && !held[b.ordinal()]) {
            pressed[b.ordinal()] = true;
        }
        held[b.ordinal()] = down;
    }

    boolean held(Button b) {
        return held[b.ordinal()];
    }

    boolean pressed(Button b) {
        return pressed[b.ordinal()];
    }

    /** Called after each game step: presses have been seen. */
    void endStep() {
        java.util.Arrays.fill(pressed, false);
    }

    void releaseAll() {
        java.util.Arrays.fill(held, false);
        java.util.Arrays.fill(pressed, false);
    }

    /** -1 for left, 1 for right, 0 for neither or both. */
    int dirX() {
        return (held(Button.RIGHT) ? 1 : 0) - (held(Button.LEFT) ? 1 : 0);
    }
}
