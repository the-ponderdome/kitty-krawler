package krawler;

/**
 * The controls screen's rules: a cursor over a table of actions (a row each, with a column per
 * key slot and one for the gamepad button) and a last row with "reset to defaults" and "done".
 * Pick a cell and the next key or gamepad button pressed goes there.
 *
 * <p>The screen reads raw keys and gamepad buttons, not the bindings it edits, so it works
 * whatever they are: arrows (or the d-pad and stick) move, Enter or Space (A) picks, Delete or
 * Backspace (Y) clears, and Escape (B) backs out, always.
 */
final class ControlsMenu {
    static final Input.Button[] ACTIONS = Input.Button.values();
    /** The row of buttons under the table. */
    static final int LAST = ACTIONS.length;
    /** The gamepad column. */
    static final int PAD = Bindings.SLOTS;
    static final int RESET = 0, DONE = 1;
    /** Seconds to wait for a key before giving up. */
    static final double WAIT = 6;
    /** Gamepad stick directions, passed in after the 17 standard buttons. */
    static final int STICK_LEFT = Bindings.PAD_BUTTONS, STICK_RIGHT = STICK_LEFT + 1, STICK_UP = STICK_LEFT + 2,
            STICK_DOWN = STICK_LEFT + 3;

    final Bindings bindings;
    int row, col;
    /** Waiting for a key or button for the picked cell. */
    boolean listening;
    double waited;
    /** A line about the last change, and whether it went wrong. */
    String message = "";
    boolean refused;
    boolean closed;

    ControlsMenu(Bindings bindings) {
        this.bindings = bindings;
    }

    void step(double dt) {
        if (listening) {
            waited += dt;
            if (waited >= WAIT) {
                listening = false;
                say("NOTHING PRESSED", false);
            }
        }
    }

    /** A key pressed on the keyboard, by its KeyboardEvent code. */
    void key(String code, boolean repeat) {
        if (code == null || code.isEmpty() || code.equals("Unidentified")) {
            return;
        }
        if (listening) {
            if (code.equals("Escape")) {
                listening = false;
                say("", false);
            } else if (col < PAD && !repeat) {
                listening = false;
                Bindings.Change change = bindings.bindKey(ACTIONS[row], col, code);
                say(change.note(), !change.done());
            }
            return;
        }
        switch (code) {
            case "ArrowUp" -> move(0, -1);
            case "ArrowDown" -> move(0, 1);
            case "ArrowLeft" -> move(-1, 0);
            case "ArrowRight" -> move(1, 0);
            case "Enter", "NumpadEnter", "Space" -> {
                if (!repeat) {
                    pick();
                }
            }
            case "Delete", "Backspace" -> {
                if (!repeat) {
                    clear();
                }
            }
            case "Escape" -> closed = true;
            default -> { }
        }
    }

    /** A gamepad button newly pressed: 0 to 16 in the standard layout, or a stick direction. */
    void pad(int button) {
        if (listening) {
            if (col == PAD && button < Bindings.PAD_BUTTONS) {
                listening = false;
                Bindings.Change change = bindings.bindPad(ACTIONS[row], button);
                say(change.note(), !change.done());
            } else if (col < PAD && button == Bindings.PAD_B) {
                listening = false;
                say("", false);
            }
            return;
        }
        switch (button) {
            case Bindings.PAD_UP, STICK_UP -> move(0, -1);
            case Bindings.PAD_DOWN, STICK_DOWN -> move(0, 1);
            case Bindings.PAD_LEFT, STICK_LEFT -> move(-1, 0);
            case Bindings.PAD_RIGHT, STICK_RIGHT -> move(1, 0);
            case Bindings.PAD_A -> pick();
            case Bindings.PAD_Y -> clear();
            case Bindings.PAD_B, Bindings.PAD_START -> closed = true;
            default -> { }
        }
    }

    /** Columns in a row: the key slots and the gamepad, or the two buttons under the table. */
    int columns(int r) {
        return r == LAST ? 2 : PAD + 1;
    }

    private void move(int dx, int dy) {
        if (dy != 0) {
            int next = Math.floorMod(row + dy, LAST + 1);
            if (next == LAST) {
                col = col == PAD ? DONE : RESET;
            } else if (row == LAST) {
                col = col == DONE ? PAD : 0;
            }
            row = next;
        } else {
            col = Math.floorMod(col + dx, columns(row));
        }
        say("", false);
    }

    private void pick() {
        if (row == LAST) {
            if (col == RESET) {
                bindings.reset();
                say("CONTROLS RESET TO DEFAULTS", false);
            } else {
                closed = true;
            }
            return;
        }
        listening = true;
        waited = 0;
        say("", false);
    }

    private void clear() {
        if (row == LAST) {
            return;
        }
        Bindings.Change change = col == PAD ? bindings.clearPad(ACTIONS[row]) : bindings.clearKey(ACTIONS[row], col);
        say(change.note(), !change.done());
    }

    private void say(String text, boolean bad) {
        message = text;
        refused = bad;
    }
}
