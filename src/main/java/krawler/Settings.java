package krawler;

/**
 * The player's display settings: how bright the caves are, how far the cat's own light reaches,
 * the drawing quality, and whether to show the frame rate. Plain data with no browser code; the
 * page saves it as one line of text, like the controls. None of it changes how the game plays.
 */
final class Settings {
    /** Brightness steps: 0 is the caves as dark as they are meant to be, the last no darkness at all. */
    static final int BRIGHTNESS_STEPS = 5;
    static final String[] BRIGHTNESS_NAMES = {"DARK", "DIM", "MEDIUM", "BRIGHT", "FULL"};
    /** The cat's light: how far it reaches, as a share of the normal reach. */
    static final double[] LIGHT_SIZES = {1, 1.25, 1.5};
    static final String[] LIGHT_NAMES = {"NORMAL", "BIG", "HUGE"};

    int brightness;
    int light;
    /** Fast quality: fewer and simpler effects, for computers that cannot keep up. */
    boolean fast;
    boolean showFps;
    /**
     * Whether the quality has been settled, by the player or by the game seeing it fall behind.
     * Until then the game may switch itself to fast quality, once.
     */
    boolean qualityChosen;
    /** Counts every change, so the page knows when to save. */
    int version;

    /** How much of each cave's darkness to draw: 1 at the darkest setting, 0 at the brightest. */
    double darkness() {
        return 1 - brightness / (double) (BRIGHTNESS_STEPS - 1);
    }

    /** How far the cat's light reaches, as a share of the normal reach. */
    double lightSize() {
        return LIGHT_SIZES[light];
    }

    void changeBrightness(int by) {
        brightness = clamp(brightness + by, BRIGHTNESS_STEPS);
        version++;
    }

    void changeLight(int by) {
        light = clamp(light + by, LIGHT_SIZES.length);
        version++;
    }

    /** The player picks a quality. */
    void chooseFast(boolean on) {
        fast = on;
        qualityChosen = true;
        version++;
    }

    void toggleFps() {
        showFps = !showFps;
        version++;
    }

    /**
     * The game has seen frames falling behind: fast quality from now on, unless the quality has
     * been settled already. Returns whether it switched.
     */
    boolean fallBehind() {
        if (qualityChosen || fast) {
            return false;
        }
        fast = true;
        qualityChosen = true;
        version++;
        return true;
    }

    private static int clamp(int value, int count) {
        return Math.max(0, Math.min(count - 1, value));
    }

    // ---------------------------------------------------------------- saving

    /** One line, like "1|brightness=2|light=0|fast=1|fps=0|chosen=1". */
    String serialize() {
        return "1|brightness=" + brightness + "|light=" + light + "|fast=" + (fast ? 1 : 0) + "|fps=" + (showFps ? 1 : 0)
                + "|chosen=" + (qualityChosen ? 1 : 0);
    }

    /** Reads what serialize wrote. Anything missing or broken keeps its default. */
    static Settings parse(String text) {
        Settings out = new Settings();
        if (text == null || !text.startsWith("1|")) {
            return out;
        }
        for (String part : text.substring(2).split("\\|")) {
            int eq = part.indexOf('=');
            if (eq < 0) {
                continue;
            }
            int value;
            try {
                value = Integer.parseInt(part.substring(eq + 1));
            } catch (NumberFormatException e) {
                continue;
            }
            switch (part.substring(0, eq)) {
                case "brightness" -> out.brightness = clamp(value, BRIGHTNESS_STEPS);
                case "light" -> out.light = clamp(value, LIGHT_SIZES.length);
                case "fast" -> out.fast = value == 1;
                case "fps" -> out.showFps = value == 1;
                case "chosen" -> out.qualityChosen = value == 1;
                default -> { }
            }
        }
        return out;
    }
}
