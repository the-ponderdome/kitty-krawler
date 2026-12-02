package krawler;

/**
 * The buttons the game knows about, whatever the device. The page sets held states from the
 * keyboard and gamepad; a press is latched until a game step reads it, so even a tap shorter
 * than a frame is never lost.
 */
final class Input {
    /** The game's actions, with the names the controls screen shows. The page handles MUTE itself. */
    enum Button {
        LEFT("LEFT"), RIGHT("RIGHT"), UP("UP, OPEN"), DOWN("DOWN"), JUMP("JUMP"), CLAW("CLAW"), BOMB("YARN BOMB"),
        ROPE("ROPE"), START("PAUSE"), RESTART("NEW RUN"), BACK("CHANGE CAT"), MUTE("SOUND");

        final String title;

        Button(String title) {
            this.title = title;
        }
    }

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
