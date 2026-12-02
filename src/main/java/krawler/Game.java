package krawler;

import java.util.List;
import java.util.Random;

/**
 * The screens around the caves: title, controls, settings, cat select, play, stage cleared, death
 * and victory.
 */
final class Game {
    enum Screen { TITLE, CONTROLS, SETTINGS, SELECT, PLAY, CLEARED, DEAD, WON }

    /** The title screen's choices, left to right. */
    static final int START_CHOICE = 0, CONTROLS_CHOICE = 1, SETTINGS_CHOICE = 2;
    static final String[] TITLE_CHOICES = {"START", "CONTROLS", "SETTINGS"};

    private static final Input IDLE = new Input();

    Screen screen = Screen.TITLE;
    /** Seconds on the current screen. */
    double screenTime;
    /** The highlighted cat on the select screen. */
    int choice;
    boolean paused;
    /** The highlighted choice on the title screen. */
    int titleChoice;
    /** Which keys and buttons press what; the page loads and saves them. */
    Bindings bindings = new Bindings();
    /** The controls screen, while it is open, and the screen to go back to. */
    ControlsMenu controls;
    Screen controlsFrom;
    /** Brightness, quality and the like; the page loads and saves them. */
    Settings settings = new Settings();
    /** The settings screen, while it is open, and the screen to go back to. */
    SettingsMenu settingsMenu;
    Screen settingsFrom;
    /** The item picked out on the pause screen, as an index into the run's items. */
    int pick;
    Run run;
    World world;
    private final Random seeds;
    /** A seed asked for in the page address, used for the next run only. */
    long requestedSeed = -1;
    /** A stage to start at, asked for in the page address (for testing), next run only. */
    int requestedStage;
    /** Random items to start with, asked for in the page address (for testing), next run only. */
    int requestedItems;
    private final java.util.ArrayList<Sfx> uiSounds = new java.util.ArrayList<>();

    Game(Random seeds) {
        this.seeds = seeds;
    }

    void step(Input in, double dt) {
        screenTime += dt;
        switch (screen) {
            case TITLE -> {
                int move = (in.pressed(Input.Button.RIGHT) || in.pressed(Input.Button.DOWN) ? 1 : 0)
                        - (in.pressed(Input.Button.LEFT) || in.pressed(Input.Button.UP) ? 1 : 0);
                if (move != 0) {
                    titleChoice = Math.floorMod(titleChoice + move, TITLE_CHOICES.length);
                    ui(Sfx.SELECT);
                } else if (confirm(in) && screenTime > 0.2) {
                    if (titleChoice == CONTROLS_CHOICE) {
                        openControls();
                    } else if (titleChoice == SETTINGS_CHOICE) {
                        openSettings();
                    } else {
                        show(Screen.SELECT);
                    }
                    ui(Sfx.SELECT);
                }
            }
            case CONTROLS -> {
                controls.step(dt);
                leaveControlsIfClosed();
            }
            case SETTINGS -> {
                if (settingsMenu.step(in)) {
                    ui(Sfx.SELECT);
                }
                if (settingsMenu.closed) {
                    screen = settingsFrom;
                    settingsMenu = null;
                }
            }
            case SELECT -> {
                if (in.pressed(Input.Button.LEFT) || in.pressed(Input.Button.RIGHT)) {
                    choice = 1 - choice;
                    ui(Sfx.SELECT);
                } else if (in.pressed(Input.Button.BACK)) {
                    show(Screen.TITLE);
                } else if (confirm(in) && screenTime > 0.15) {
                    start(CatType.values()[choice]);
                }
            }
            case PLAY -> play(in, dt);
            case CLEARED -> {
                if (confirm(in) && screenTime > 0.5 || screenTime > 6) {
                    world = new World(run);
                    show(Screen.PLAY);
                    ui(Sfx.START);
                }
            }
            case DEAD -> {
                world.step(IDLE, dt);
                if (screenTime > 0.3 && (confirm(in) || in.pressed(Input.Button.RESTART))) {
                    start(run.cat);
                } else if (in.pressed(Input.Button.BACK)) {
                    show(Screen.SELECT);
                }
            }
            case WON -> {
                if (screenTime > 1 && (confirm(in) || in.pressed(Input.Button.RESTART))) {
                    show(Screen.SELECT);
                }
            }
        }
    }

    private void play(Input in, double dt) {
        if (in.pressed(Input.Button.START)) {
            paused = !paused;
            ui(Sfx.SELECT);
        }
        if (in.pressed(Input.Button.RESTART)) {
            start(run.cat);
            return;
        }
        if (paused) {
            if (in.pressed(Input.Button.BACK)) {
                paused = false;
                show(Screen.SELECT);
            } else if (in.pressed(Input.Button.JUMP)) {
                openControls();
                ui(Sfx.SELECT);
                return;
            } else if (in.pressed(Input.Button.CLAW)) {
                openSettings();
                ui(Sfx.SELECT);
                return;
            }
            choose(in);
            return;
        }
        world.step(in, dt);
        if (world.exited) {
            run.stage++;
            show(Screen.CLEARED);
        } else if (world.won && world.wonTime > 3) {
            show(Screen.WON);
        } else if (world.player.dead() && world.deadTime > 1.4) {
            show(Screen.DEAD);
        }
    }

    /** Moves the pick around the pause screen's grid of items. */
    private void choose(Input in) {
        int count = run.collected.size();
        if (count == 0) {
            return;
        }
        int move = (in.pressed(Input.Button.RIGHT) ? 1 : 0) - (in.pressed(Input.Button.LEFT) ? 1 : 0)
                + (in.pressed(Input.Button.DOWN) ? PAUSE_COLUMNS : 0) - (in.pressed(Input.Button.UP) ? PAUSE_COLUMNS : 0);
        if (move != 0) {
            pick = Math.floorMod(pick + move, count);
            ui(Sfx.SELECT);
        }
        pick = Math.min(pick, count - 1);
    }

    /** Items per row on the pause screen. */
    static final int PAUSE_COLUMNS = 13;

    /** Opens the controls screen over the title or the pause screen. */
    void openControls() {
        controlsFrom = screen;
        controls = new ControlsMenu(bindings);
        screen = Screen.CONTROLS;
    }

    /** Opens the settings screen over the title or the pause screen. */
    void openSettings() {
        settingsFrom = screen;
        settingsMenu = new SettingsMenu(settings);
        screen = Screen.SETTINGS;
    }

    /** A key pressed while the controls screen is open; the page sends them here, raw. */
    void controlsKey(String code, boolean repeat) {
        controls.key(code, repeat);
        leaveControlsIfClosed();
    }

    /** A gamepad button newly pressed while the controls screen is open. */
    void controlsPad(int button) {
        controls.pad(button);
        leaveControlsIfClosed();
    }

    private void leaveControlsIfClosed() {
        if (screen == Screen.CONTROLS && controls.closed) {
            screen = controlsFrom;
            controls = null;
            ui(Sfx.SELECT);
        }
    }

    private static boolean confirm(Input in) {
        return in.pressed(Input.Button.JUMP) || in.pressed(Input.Button.START) || in.pressed(Input.Button.CLAW);
    }

    /** Starts a fresh run with this cat, on a new seed. */
    void start(CatType cat) {
        long seed = requestedSeed >= 0 ? requestedSeed : (long) (seeds.nextDouble() * 2176782336L);
        requestedSeed = -1;
        start(cat, seed);
    }

    void start(CatType cat, long seed) {
        choice = cat.ordinal();
        run = new Run(cat, seed);
        run.stage = Math.max(0, Math.min(Run.FINAL, requestedStage));
        requestedStage = 0;
        java.util.Random gifts = new java.util.Random(seed);
        for (int i = 0; i < requestedItems; i++) {
            Item.Tier tier = Item.Tier.values()[gifts.nextInt(10) < 6 ? 0 : gifts.nextInt(10) < 8 ? 1 : 2];
            run.add(Item.random(tier, gifts));
        }
        run.health = run.maxHealth();
        requestedItems = 0;
        pick = 0;
        world = new World(run);
        paused = false;
        show(Screen.PLAY);
        ui(Sfx.START);
    }

    private void show(Screen next) {
        screen = next;
        screenTime = 0;
    }

    private void ui(Sfx sound) {
        uiSounds.add(sound);
    }

    /** Hands over the sounds asked for since the last call. */
    void drainSounds(List<Sfx> out) {
        out.addAll(uiSounds);
        uiSounds.clear();
        if (world != null) {
            out.addAll(world.sounds);
            world.sounds.clear();
        }
    }
}
