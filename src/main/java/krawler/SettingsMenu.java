package krawler;

/**
 * The settings screen's rules: a list of settings and a DONE button under them. Up and Down pick
 * a row, Left and Right change it, Jump (or Claw) steps it on and wraps around, and on DONE closes
 * the screen. Pause or Change cat close it from anywhere. Every change takes effect at once.
 */
final class SettingsMenu {
    static final int BRIGHTNESS = 0, LIGHT = 1, QUALITY = 2, FPS = 3, DONE = 4;
    static final String[] ROWS = {"BRIGHTNESS", "CAT LIGHT", "QUALITY", "SHOW FPS", "DONE"};

    final Settings settings;
    int row;
    boolean closed;

    SettingsMenu(Settings settings) {
        this.settings = settings;
    }

    /** Returns whether anything moved or changed, for the click sound. */
    boolean step(Input in) {
        if (in.pressed(Input.Button.START) || in.pressed(Input.Button.BACK)) {
            closed = true;
            return true;
        }
        if (in.pressed(Input.Button.UP) || in.pressed(Input.Button.DOWN)) {
            row = Math.floorMod(row + (in.pressed(Input.Button.DOWN) ? 1 : -1), ROWS.length);
            return true;
        }
        int by = (in.pressed(Input.Button.RIGHT) ? 1 : 0) - (in.pressed(Input.Button.LEFT) ? 1 : 0);
        boolean next = in.pressed(Input.Button.JUMP) || in.pressed(Input.Button.CLAW);
        if (by == 0 && !next) {
            return false;
        }
        switch (row) {
            case BRIGHTNESS -> {
                if (next) {
                    settings.changeBrightness(settings.brightness == Settings.BRIGHTNESS_STEPS - 1 ? -settings.brightness : 1);
                } else {
                    settings.changeBrightness(by);
                }
            }
            case LIGHT -> {
                if (next) {
                    settings.changeLight(settings.light == Settings.LIGHT_SIZES.length - 1 ? -settings.light : 1);
                } else {
                    settings.changeLight(by);
                }
            }
            case QUALITY -> settings.chooseFast(!settings.fast);
            case FPS -> settings.toggleFps();
            default -> {
                if (!next) {
                    return false;
                }
                closed = true;
            }
        }
        return true;
    }

    /** What a row is set to now, as shown on the screen. */
    String value(int r) {
        return switch (r) {
            case BRIGHTNESS -> Settings.BRIGHTNESS_NAMES[settings.brightness];
            case LIGHT -> Settings.LIGHT_NAMES[settings.light];
            case QUALITY -> settings.fast ? "FAST" : "NORMAL";
            case FPS -> settings.showFps ? "ON" : "OFF";
            default -> "";
        };
    }

    /** A line about the picked row. */
    String help() {
        return switch (row) {
            case BRIGHTNESS -> "HOW DARK THE CAVES ARE";
            case LIGHT -> "HOW FAR THE CAT'S OWN LIGHT REACHES";
            case QUALITY -> settings.fast ? "FEWER EFFECTS, FOR SLOW COMPUTERS" : "EVERY EFFECT";
            case FPS -> "FRAMES PER SECOND, IN THE CORNER";
            default -> "BACK TO THE GAME";
        };
    }
}
