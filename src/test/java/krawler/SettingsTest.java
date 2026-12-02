package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class SettingsTest {
    @Test
    void theDefaultsAreTheGameAsItWas() {
        Settings s = new Settings();
        assertEquals(1, s.darkness(), 1e-9, "full darkness");
        assertEquals(1, s.lightSize(), 1e-9);
        assertFalse(s.fast);
        assertFalse(s.showFps);
        assertFalse(s.qualityChosen);
    }

    @Test
    void brightnessStepsFromDarkToNoDarknessAndStopsAtTheEnds() {
        Settings s = new Settings();
        s.changeBrightness(-1);
        assertEquals(0, s.brightness);
        double last = s.darkness();
        for (int i = 1; i < Settings.BRIGHTNESS_STEPS; i++) {
            s.changeBrightness(1);
            assertTrue(s.darkness() < last, "each step is brighter");
            last = s.darkness();
        }
        assertEquals(0, s.darkness(), 1e-9, "the brightest step has no darkness at all");
        s.changeBrightness(1);
        assertEquals(Settings.BRIGHTNESS_STEPS - 1, s.brightness);
    }

    @Test
    void theCatsLightGrowsAndStopsAtTheEnds() {
        Settings s = new Settings();
        s.changeLight(5);
        assertEquals(Settings.LIGHT_SIZES.length - 1, s.light);
        assertTrue(s.lightSize() > 1);
        s.changeLight(-9);
        assertEquals(0, s.light);
    }

    @Test
    void everyChangeCountsSoThePageKnowsToSave() {
        Settings s = new Settings();
        int v = s.version;
        s.changeBrightness(1);
        s.changeLight(1);
        s.chooseFast(true);
        s.toggleFps();
        assertEquals(v + 4, s.version);
    }

    @Test
    void savingAndLoadingGivesTheSameSettings() {
        Settings s = new Settings();
        s.changeBrightness(3);
        s.changeLight(2);
        s.chooseFast(true);
        s.toggleFps();
        Settings back = Settings.parse(s.serialize());
        assertEquals(s.serialize(), back.serialize());
        assertEquals(3, back.brightness);
        assertEquals(2, back.light);
        assertTrue(back.fast);
        assertTrue(back.showFps);
        assertTrue(back.qualityChosen);
    }

    @Test
    void nothingSavedOrSomethingBrokenGivesTheDefaults() {
        String defaults = new Settings().serialize();
        assertEquals(defaults, Settings.parse(null).serialize());
        assertEquals(defaults, Settings.parse("").serialize());
        assertEquals(defaults, Settings.parse("garbage").serialize());
        assertEquals(defaults, Settings.parse("2|brightness=3").serialize(), "a newer format is not guessed at");
        Settings odd = Settings.parse("1|brightness=99|light=-4|fast=x|what=1|fps");
        assertEquals(Settings.BRIGHTNESS_STEPS - 1, odd.brightness, "out of range is pulled back in");
        assertEquals(0, odd.light);
        assertFalse(odd.fast);
    }

    @Test
    void fallingBehindSwitchesToFastOnlyOnce() {
        Settings s = new Settings();
        assertTrue(s.fallBehind());
        assertTrue(s.fast);
        s.chooseFast(false);
        assertFalse(s.fallBehind(), "the player chose normal: the game leaves it alone");
        assertFalse(s.fast);
    }

    @Test
    void fallingBehindLeavesAChosenQualityAlone() {
        Settings s = new Settings();
        s.chooseFast(false);
        assertFalse(s.fallBehind());
        assertFalse(s.fast);
    }

    // ---------------------------------------------------------------- the screen

    @Test
    void theScreenMovesBetweenRowsAndChangesThem() {
        Settings s = new Settings();
        SettingsMenu menu = new SettingsMenu(s);
        Input in = new Input();
        press(menu, in, Input.Button.RIGHT);
        press(menu, in, Input.Button.RIGHT);
        assertEquals(2, s.brightness);
        press(menu, in, Input.Button.LEFT);
        assertEquals(1, s.brightness);
        press(menu, in, Input.Button.DOWN);
        press(menu, in, Input.Button.JUMP);
        assertEquals(1, s.light);
        press(menu, in, Input.Button.DOWN);
        press(menu, in, Input.Button.RIGHT);
        assertTrue(s.fast);
        assertTrue(s.qualityChosen);
        assertEquals("FAST", menu.value(SettingsMenu.QUALITY));
        press(menu, in, Input.Button.DOWN);
        press(menu, in, Input.Button.CLAW);
        assertTrue(s.showFps);
        press(menu, in, Input.Button.DOWN);
        assertEquals(SettingsMenu.DONE, menu.row);
        press(menu, in, Input.Button.RIGHT);
        assertFalse(menu.closed, "sideways on DONE does nothing");
        press(menu, in, Input.Button.JUMP);
        assertTrue(menu.closed);
    }

    @Test
    void jumpWrapsAroundSoOneButtonReachesEveryStep() {
        Settings s = new Settings();
        SettingsMenu menu = new SettingsMenu(s);
        Input in = new Input();
        for (int i = 0; i < Settings.BRIGHTNESS_STEPS; i++) {
            press(menu, in, Input.Button.JUMP);
        }
        assertEquals(0, s.brightness);
        press(menu, in, Input.Button.UP);
        assertEquals(SettingsMenu.DONE, menu.row, "up from the top goes round to DONE");
    }

    @Test
    void pauseOrBackClosesTheScreen() {
        SettingsMenu menu = new SettingsMenu(new Settings());
        press(menu, new Input(), Input.Button.START);
        assertTrue(menu.closed);
        menu = new SettingsMenu(new Settings());
        press(menu, new Input(), Input.Button.BACK);
        assertTrue(menu.closed);
    }

    @Test
    void theSettingsScreenOpensFromTheTitleAndFromPause() {
        Game game = new Game(new Random(1));
        Input in = new Input();
        step(game, in, 0.3);
        press(game, in, Input.Button.LEFT);
        assertEquals(Game.SETTINGS_CHOICE, game.titleChoice, "left from START goes round to SETTINGS");
        press(game, in, Input.Button.JUMP);
        assertEquals(Game.Screen.SETTINGS, game.screen);
        press(game, in, Input.Button.RIGHT);
        assertEquals(1, game.settings.brightness);
        press(game, in, Input.Button.START);
        assertEquals(Game.Screen.TITLE, game.screen);

        press(game, in, Input.Button.RIGHT);
        press(game, in, Input.Button.JUMP);
        assertEquals(Game.Screen.SELECT, game.screen);
        press(game, in, Input.Button.JUMP);
        assertEquals(Game.Screen.PLAY, game.screen);
        double clock = game.run.time;
        press(game, in, Input.Button.START);
        assertTrue(game.paused);
        press(game, in, Input.Button.CLAW);
        assertEquals(Game.Screen.SETTINGS, game.screen);
        step(game, in, 2);
        assertEquals(clock, game.run.time, 0.1, "the run stands still while the settings are open");
        press(game, in, Input.Button.BACK);
        assertEquals(Game.Screen.PLAY, game.screen);
        assertTrue(game.paused, "back on the pause screen");
    }

    private static void press(SettingsMenu menu, Input in, Input.Button b) {
        in.set(b, true);
        menu.step(in);
        in.endStep();
        in.set(b, false);
        menu.step(in);
        in.endStep();
    }

    private static void press(Game game, Input in, Input.Button b) {
        in.set(b, true);
        step(game, in, 1.0 / 60);
        in.set(b, false);
        step(game, in, 0.3);
    }

    private static void step(Game game, Input in, double seconds) {
        for (double t = 0; t < seconds; t += 1.0 / 60) {
            game.step(in, 1.0 / 60);
            in.endStep();
        }
    }
}
