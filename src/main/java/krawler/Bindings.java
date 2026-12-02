package krawler;

import java.util.ArrayList;
import java.util.List;

/**
 * Which keyboard keys and gamepad button press each action. Plain data with no browser code:
 * keys are KeyboardEvent codes ("KeyZ", "Space", "ArrowLeft"), gamepad buttons are indexes in
 * the standard gamepad layout (0 is A). Each action has up to {@link #SLOTS} keys and one button.
 *
 * <p>The rule for changes: a key (or button) belongs to one action at a time. Taking one that
 * another action holds swaps them, so that action gets the old key instead. A change that would
 * leave an action with no key at all (or take away its only gamepad button) is refused, with a
 * note saying why, so every action can always be pressed.
 */
final class Bindings {
    /** Keys per action. The default layout gives jump and pause three keys each. */
    static final int SLOTS = 3;
    /** No gamepad button. */
    static final int NONE = -1;
    /** Buttons in the standard gamepad layout. */
    static final int PAD_BUTTONS = 17;
    static final int PAD_A = 0, PAD_B = 1, PAD_X = 2, PAD_Y = 3, PAD_BACK = 8, PAD_START = 9;
    static final int PAD_UP = 12, PAD_DOWN = 13, PAD_LEFT = 14, PAD_RIGHT = 15;

    private static final Input.Button[] ACTIONS = Input.Button.values();
    private static final String[][] DEFAULT_KEYS = {
        {"ArrowLeft", "KeyA"}, {"ArrowRight", "KeyD"}, {"ArrowUp", "KeyW"}, {"ArrowDown", "KeyS"},
        {"KeyZ", "KeyK", "Space"}, {"KeyX", "KeyJ"}, {"KeyC", "KeyL"}, {"KeyV", "KeyI"},
        {"Escape", "Enter", "KeyP"}, {"KeyR"}, {"KeyT", "Backspace"}, {"KeyM"},
    };
    private static final int[] DEFAULT_PADS = {
        PAD_LEFT, PAD_RIGHT, PAD_UP, PAD_DOWN, PAD_A, PAD_X, PAD_B, PAD_Y, PAD_START, NONE, PAD_BACK, NONE,
    };
    private static final String[] PAD_NAMES = {
        "A", "B", "X", "Y", "LB", "RB", "LT", "RT", "Back", "Start", "L3", "R3",
        "D-pad up", "D-pad down", "D-pad left", "D-pad right", "Home",
    };

    private final String[][] keys = new String[ACTIONS.length][SLOTS];
    private final int[] pads = new int[ACTIONS.length];
    /** Counts every change, so the page knows when to save. */
    int version;

    Bindings() {
        reset();
    }

    /** The layout the game ships with. */
    void reset() {
        for (Input.Button b : ACTIONS) {
            java.util.Arrays.fill(keys[b.ordinal()], null);
            System.arraycopy(DEFAULT_KEYS[b.ordinal()], 0, keys[b.ordinal()], 0, DEFAULT_KEYS[b.ordinal()].length);
            pads[b.ordinal()] = DEFAULT_PADS[b.ordinal()];
        }
        version++;
    }

    /** The key in a slot, or null. */
    String key(Input.Button b, int slot) {
        return keys[b.ordinal()][slot];
    }

    /** The action's keys, in slot order. */
    List<String> keys(Input.Button b) {
        List<String> out = new ArrayList<>();
        for (String k : keys[b.ordinal()]) {
            if (k != null) {
                out.add(k);
            }
        }
        return out;
    }

    /** The action's gamepad button, or NONE. */
    int pad(Input.Button b) {
        return pads[b.ordinal()];
    }

    /** The action a key presses, or null. */
    Input.Button button(String code) {
        for (Input.Button b : ACTIONS) {
            for (String k : keys[b.ordinal()]) {
                if (code.equals(k)) {
                    return b;
                }
            }
        }
        return null;
    }

    /** The action a gamepad button presses, or null. */
    Input.Button padButton(int pad) {
        for (Input.Button b : ACTIONS) {
            if (pads[b.ordinal()] == pad && pad != NONE) {
                return b;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- changes

    /** What a change did: whether it happened, and a line for the player. */
    record Change(boolean done, String note) {}

    /** Puts a key in one of an action's slots, swapping with whichever action had it. */
    Change bindKey(Input.Button b, int slot, String code) {
        String[] mine = keys[b.ordinal()];
        String old = mine[slot];
        String name = keyName(code).toUpperCase();
        if (code.equals(old)) {
            return new Change(true, name + " ALREADY " + b.title);
        }
        Input.Button owner = button(code);
        if (owner == b) {
            int other = indexOf(mine, code);
            mine[other] = old;
            mine[slot] = code;
            compact(mine);
            version++;
            return new Change(true, b.title + ": " + name);
        }
        if (owner != null) {
            String[] theirs = keys[owner.ordinal()];
            int at = indexOf(theirs, code);
            if (old == null && count(theirs) == 1) {
                return new Change(false, name + " IS " + owner.title + "'S ONLY KEY");
            }
            theirs[at] = old;
            compact(theirs);
            mine[slot] = code;
            compact(mine);
            version++;
            return new Change(true, old == null ? name + " MOVED FROM " + owner.title + " TO " + b.title
                    : "SWAPPED: " + owner.title + " NOW HAS " + keyName(old).toUpperCase());
        }
        mine[slot] = code;
        compact(mine);
        version++;
        return new Change(true, b.title + ": " + name);
    }

    /** Takes a key away, unless it is the action's last one. */
    Change clearKey(Input.Button b, int slot) {
        String[] mine = keys[b.ordinal()];
        if (mine[slot] == null) {
            return new Change(false, "NOTHING TO CLEAR");
        }
        if (count(mine) == 1) {
            return new Change(false, b.title + " NEEDS A KEY");
        }
        mine[slot] = null;
        compact(mine);
        version++;
        return new Change(true, b.title + " KEY CLEARED");
    }

    /** Gives an action a gamepad button, swapping with whichever action had it. */
    Change bindPad(Input.Button b, int pad) {
        int old = pads[b.ordinal()];
        String name = padName(pad).toUpperCase();
        if (pad == old) {
            return new Change(true, name + " ALREADY " + b.title);
        }
        Input.Button owner = padButton(pad);
        if (owner != null) {
            if (old == NONE) {
                return new Change(false, name + " IS " + owner.title + "'S ONLY BUTTON");
            }
            pads[owner.ordinal()] = old;
        }
        pads[b.ordinal()] = pad;
        version++;
        return new Change(true, owner == null ? b.title + ": " + name
                : "SWAPPED: " + owner.title + " NOW HAS " + padName(old).toUpperCase());
    }

    /** Takes an action's gamepad button away; its keys still press it. */
    Change clearPad(Input.Button b) {
        if (pads[b.ordinal()] == NONE) {
            return new Change(false, "NOTHING TO CLEAR");
        }
        pads[b.ordinal()] = NONE;
        version++;
        return new Change(true, b.title + " BUTTON CLEARED");
    }

    private static int indexOf(String[] slots, String code) {
        for (int i = 0; i < slots.length; i++) {
            if (code.equals(slots[i])) {
                return i;
            }
        }
        return -1;
    }

    private static int count(String[] slots) {
        int n = 0;
        for (String s : slots) {
            n += s != null ? 1 : 0;
        }
        return n;
    }

    /** Moves keys up over empty slots, so the first slot is always the main key. */
    private static void compact(String[] slots) {
        int to = 0;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null) {
                String k = slots[i];
                slots[i] = null;
                slots[to++] = k;
            }
        }
    }

    // ---------------------------------------------------------------- saving

    /** One line, like "1|LEFT=ArrowLeft,KeyA,14|...": keys, then the gamepad button. */
    String serialize() {
        StringBuilder s = new StringBuilder("1");
        for (Input.Button b : ACTIONS) {
            s.append('|').append(b.name()).append('=');
            for (String k : keys[b.ordinal()]) {
                s.append(k == null ? "" : k).append(',');
            }
            s.append(pads[b.ordinal()]);
        }
        return s.toString();
    }

    /**
     * Reads what serialize wrote. Actions it does not mention keep their defaults; anything
     * broken (a key on two actions, an action with no key) gives the defaults instead.
     */
    static Bindings parse(String text) {
        Bindings out = new Bindings();
        if (text == null || !text.startsWith("1|")) {
            return out;
        }
        try {
            for (String part : text.substring(2).split("\\|")) {
                int eq = part.indexOf('=');
                Input.Button b = Input.Button.valueOf(part.substring(0, eq));
                String[] fields = part.substring(eq + 1).split(",", -1);
                if (fields.length != SLOTS + 1) {
                    return new Bindings();
                }
                String[] mine = out.keys[b.ordinal()];
                for (int i = 0; i < SLOTS; i++) {
                    mine[i] = fields[i].isEmpty() ? null : fields[i];
                }
                compact(mine);
                int pad = Integer.parseInt(fields[SLOTS]);
                out.pads[b.ordinal()] = pad >= 0 && pad < PAD_BUTTONS ? pad : NONE;
            }
        } catch (RuntimeException e) {
            return new Bindings();
        }
        return out.valid() ? out : new Bindings();
    }

    /** Every action has a key, and no key or button is on two actions. */
    boolean valid() {
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.Set<Integer> pressed = new java.util.HashSet<>();
        for (Input.Button b : ACTIONS) {
            if (count(keys[b.ordinal()]) == 0) {
                return false;
            }
            for (String k : keys[b.ordinal()]) {
                if (k != null && !seen.add(k)) {
                    return false;
                }
            }
            if (pads[b.ordinal()] != NONE && !pressed.add(pads[b.ordinal()])) {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- names

    /** A key's name for people: "Space", "Left arrow", "Z". */
    static String keyName(String code) {
        if (code.startsWith("Key") && code.length() == 4) {
            return code.substring(3);
        }
        if (code.startsWith("Digit") && code.length() == 6) {
            return code.substring(5);
        }
        if (code.startsWith("Arrow")) {
            return code.substring(5) + " arrow";
        }
        if (code.startsWith("Numpad")) {
            String rest = code.substring(6);
            return "Num " + (rest.length() == 1 ? rest : words(rest).toLowerCase());
        }
        switch (code) {
            case "Escape": return "Esc";
            case "Minus": return "-";
            case "Equal": return "=";
            case "Comma": return ",";
            case "Period": return ".";
            case "Slash": return "/";
            case "Semicolon": return ";";
            case "Quote": return "'";
            default: break;
        }
        for (String side : new String[] {"Left", "Right"}) {
            if (code.endsWith(side) && code.length() > side.length()) {
                return side + " " + words(code.substring(0, code.length() - side.length())).toLowerCase();
            }
        }
        return words(code);
    }

    /** "PageUp" to "Page up". */
    private static String words(String camel) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < camel.length(); i++) {
            char c = camel.charAt(i);
            if (i > 0 && Character.isUpperCase(c) && !Character.isUpperCase(camel.charAt(i - 1))) {
                s.append(' ').append(Character.toLowerCase(c));
            } else {
                s.append(c);
            }
        }
        return s.toString();
    }

    /** A gamepad button's name, in the standard (Xbox-style) layout. */
    static String padName(int pad) {
        return pad >= 0 && pad < PAD_NAMES.length ? PAD_NAMES[pad] : pad == NONE ? "-" : "Button " + pad;
    }

    /** The action's main key, for short hints like "Z: CONTROLS", in capitals. */
    String label(Input.Button b) {
        return keyName(keys[b.ordinal()][0]).toUpperCase();
    }

    /** The action's keys joined with slashes, as many as fit in max characters. */
    String keysText(Input.Button b, int max) {
        StringBuilder s = new StringBuilder();
        for (String k : keys(b)) {
            String name = keyName(k).toUpperCase();
            if (s.length() == 0) {
                s.append(name);
            } else if (s.length() + 3 + name.length() <= max) {
                s.append(" / ").append(name);
            }
        }
        return s.toString();
    }

    /** How to move, in a few characters where it can: "ARROWS / WASD", "IJKL". */
    String moveText(int max) {
        Input.Button[] dirs = {Input.Button.UP, Input.Button.LEFT, Input.Button.DOWN, Input.Button.RIGHT};
        List<String> sets = new ArrayList<>();
        for (int slot = 0; slot < SLOTS; slot++) {
            StringBuilder letters = new StringBuilder();
            boolean arrows = true, single = true;
            for (Input.Button d : dirs) {
                String k = keys[d.ordinal()][slot];
                if (k == null) {
                    arrows = single = false;
                    break;
                }
                String name = keyName(k);
                arrows &= k.equals("Arrow" + (d == Input.Button.UP ? "Up" : d == Input.Button.DOWN ? "Down"
                        : d == Input.Button.LEFT ? "Left" : "Right"));
                single &= name.length() == 1;
                letters.append(name.toUpperCase());
            }
            if (arrows) {
                sets.add("ARROWS");
            } else if (single) {
                sets.add(letters.toString());
            }
        }
        String text = String.join(" / ", sets);
        if (!sets.isEmpty() && text.length() <= max) {
            return text;
        }
        String each = label(Input.Button.UP) + " " + label(Input.Button.LEFT) + " " + label(Input.Button.DOWN) + " "
                + label(Input.Button.RIGHT);
        return each.length() <= max ? each : "SEE CONTROLS";
    }

    /** The action's gamepad button, in capitals, or empty. */
    String padLabel(Input.Button b) {
        int p = pads[b.ordinal()];
        return p == NONE ? "" : padName(p).toUpperCase();
    }
}
