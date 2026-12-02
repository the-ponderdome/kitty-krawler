package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class BindingsTest {
    private static final Input.Button LEFT = Input.Button.LEFT, JUMP = Input.Button.JUMP, CLAW = Input.Button.CLAW,
            RESTART = Input.Button.RESTART, START = Input.Button.START;

    @Test
    void theDefaultsAreTheShippedLayout() {
        Bindings b = new Bindings();
        assertEquals(List.of("KeyZ", "KeyK", "Space"), b.keys(JUMP));
        assertEquals(List.of("Escape", "Enter", "KeyP"), b.keys(START));
        assertEquals(LEFT, b.button("KeyA"));
        assertEquals(Input.Button.BACK, b.button("Backspace"));
        assertEquals(Input.Button.MUTE, b.button("KeyM"));
        assertNull(b.button("KeyQ"));
        assertEquals(0, b.pad(JUMP), "A jumps");
        assertEquals(2, b.pad(CLAW), "X claws");
        assertEquals(Bindings.NONE, b.pad(RESTART));
        assertTrue(b.valid());
    }

    @Test
    void aFreeKeyIsBoundAndTheOldOneLetGo() {
        Bindings b = new Bindings();
        Bindings.Change change = b.bindKey(JUMP, 0, "KeyQ");
        assertTrue(change.done());
        assertEquals(JUMP, b.button("KeyQ"));
        assertNull(b.button("KeyZ"), "Z no longer jumps");
        assertEquals(List.of("KeyQ", "KeyK", "Space"), b.keys(JUMP));
    }

    @Test
    void takingAnotherActionsKeySwapsThem() {
        Bindings b = new Bindings();
        Bindings.Change change = b.bindKey(JUMP, 0, "KeyX");
        assertTrue(change.done());
        assertEquals(JUMP, b.button("KeyX"));
        assertEquals(CLAW, b.button("KeyZ"), "claw gets jump's old key");
        assertEquals(List.of("KeyZ", "KeyJ"), b.keys(CLAW));
        assertTrue(change.note().contains("SWAPPED"), change.note());
        assertTrue(b.valid());
    }

    @Test
    void aKeyMovesIntoAnEmptySlotWhenTheOtherActionKeepsOne() {
        Bindings b = new Bindings();
        Bindings.Change change = b.bindKey(RESTART, 1, "KeyX");
        assertTrue(change.done());
        assertEquals(List.of("KeyR", "KeyX"), b.keys(RESTART));
        assertEquals(List.of("KeyJ"), b.keys(CLAW));
    }

    @Test
    void noActionIsLeftWithoutAKey() {
        Bindings b = new Bindings();
        Bindings.Change change = b.bindKey(JUMP, 0, "KeyR");
        assertTrue(change.done(), "a swap keeps restart pressable");
        assertEquals(List.of("KeyZ"), b.keys(RESTART));

        Bindings c = new Bindings();
        Bindings.Change refused = c.bindKey(CLAW, 2, "KeyR");
        assertFalse(refused.done(), "restart's only key cannot move into an empty slot");
        assertEquals("R IS NEW RUN'S ONLY KEY", refused.note());
        assertEquals(List.of("KeyR"), c.keys(RESTART));
        assertFalse(c.clearKey(RESTART, 0).done());
        assertTrue(c.clearKey(JUMP, 1).done());
        assertEquals(List.of("KeyZ", "Space"), c.keys(JUMP));
    }

    @Test
    void movingAKeyWithinAnActionKeepsItsOtherKeys() {
        Bindings b = new Bindings();
        assertTrue(b.bindKey(JUMP, 0, "Space").done());
        assertEquals(List.of("Space", "KeyK", "KeyZ"), b.keys(JUMP));
    }

    @Test
    void gamepadButtonsSwapButNeverStrandAnAction() {
        Bindings b = new Bindings();
        assertTrue(b.bindPad(JUMP, Bindings.PAD_X).done());
        assertEquals(Bindings.PAD_X, b.pad(JUMP));
        assertEquals(Bindings.PAD_A, b.pad(CLAW));
        assertEquals(JUMP, b.padButton(Bindings.PAD_X));

        Bindings.Change refused = b.bindPad(RESTART, Bindings.PAD_A);
        assertFalse(refused.done(), "claw would lose its only button");
        assertEquals(Bindings.PAD_A, b.pad(CLAW));
        assertTrue(b.bindPad(RESTART, 5).done(), "a free button is fine");
        assertEquals("RB", b.padLabel(RESTART));
        assertTrue(b.clearPad(RESTART).done());
        assertEquals("", b.padLabel(RESTART));
    }

    @Test
    void resetBringsBackTheDefaults() {
        Bindings b = new Bindings();
        b.bindKey(JUMP, 0, "KeyX");
        b.bindPad(JUMP, 5);
        b.reset();
        assertEquals(new Bindings().serialize(), b.serialize());
    }

    @Test
    void savedBindingsLoadBackTheSame() {
        Bindings b = new Bindings();
        b.bindKey(JUMP, 0, "KeyQ");
        b.bindKey(CLAW, 1, "ShiftLeft");
        b.clearKey(START, 2);
        b.bindPad(RESTART, 7);
        Bindings back = Bindings.parse(b.serialize());
        assertEquals(b.serialize(), back.serialize());
        assertEquals(JUMP, back.button("KeyQ"));
        assertNull(back.button("KeyZ"));
        assertEquals(CLAW, back.button("ShiftLeft"));
        assertEquals(RESTART, back.padButton(7));
    }

    @Test
    void brokenSavesFallBackToTheDefaults() {
        String defaults = new Bindings().serialize();
        assertEquals(defaults, Bindings.parse(null).serialize());
        assertEquals(defaults, Bindings.parse("nonsense").serialize());
        assertEquals(defaults, Bindings.parse("1|JUMP=KeyX,,,0").serialize(), "X on jump and claw");
        assertEquals(defaults, Bindings.parse("1|RESTART=,,,-1").serialize(), "restart with no key");
        assertEquals(defaults, Bindings.parse("1|NOPE=KeyQ,,,1").serialize());
        Bindings partial = Bindings.parse("1|JUMP=KeyQ,,,0");
        assertEquals(List.of("KeyQ"), partial.keys(JUMP));
        assertEquals(List.of("KeyX", "KeyJ"), partial.keys(CLAW), "others keep the defaults");
    }

    @Test
    void keysHaveReadableNames() {
        assertEquals("Space", Bindings.keyName("Space"));
        assertEquals("Left arrow", Bindings.keyName("ArrowLeft"));
        assertEquals("Z", Bindings.keyName("KeyZ"));
        assertEquals("7", Bindings.keyName("Digit7"));
        assertEquals("Esc", Bindings.keyName("Escape"));
        assertEquals("Left shift", Bindings.keyName("ShiftLeft"));
        assertEquals("Page up", Bindings.keyName("PageUp"));
        assertEquals("Num 4", Bindings.keyName("Numpad4"));
        assertEquals("A", Bindings.padName(0));
        Bindings b = new Bindings();
        assertEquals("Z / K / SPACE", b.keysText(JUMP, 22));
        assertEquals("Z / K", b.keysText(JUMP, 6));
        assertEquals("ARROWS / WASD", b.moveText(22));
        b.bindKey(Input.Button.UP, 1, "KeyI");
        b.bindKey(Input.Button.LEFT, 1, "KeyJ");
        b.bindKey(Input.Button.DOWN, 1, "KeyK");
        b.bindKey(Input.Button.RIGHT, 1, "KeyL");
        assertEquals("ARROWS / IJKL", b.moveText(22));
    }

    // ---------------------------------------------------------------- the screen

    @Test
    void theControlsScreenRebindsWithRawKeys() {
        Bindings b = new Bindings();
        ControlsMenu menu = new ControlsMenu(b);
        for (int i = 0; i < JUMP.ordinal(); i++) {
            menu.key("ArrowDown", false);
        }
        menu.key("Enter", false);
        assertTrue(menu.listening);
        menu.key("Enter", true);
        assertTrue(menu.listening, "the held Enter's repeats are not taken");
        menu.key("KeyQ", false);
        assertFalse(menu.listening);
        assertEquals(JUMP, b.button("KeyQ"));

        // Escape cancels a pick, and otherwise always leaves, even when it is bound to an action.
        menu.key("Enter", false);
        menu.key("Escape", false);
        assertFalse(menu.listening);
        assertFalse(menu.closed);
        assertEquals(JUMP, b.button("KeyQ"));
        menu.key("Escape", false);
        assertTrue(menu.closed);
    }

    @Test
    void theControlsScreenWorksWithAGamepad() {
        Bindings b = new Bindings();
        ControlsMenu menu = new ControlsMenu(b);
        for (int i = 0; i < JUMP.ordinal(); i++) {
            menu.pad(ControlsMenu.STICK_DOWN);
        }
        for (int i = 0; i < Bindings.SLOTS; i++) {
            menu.pad(Bindings.PAD_RIGHT);
        }
        assertEquals(ControlsMenu.PAD, menu.col);
        menu.pad(Bindings.PAD_A);
        menu.pad(4);
        assertEquals(4, b.pad(JUMP), "LB jumps");
        menu.pad(Bindings.PAD_Y);
        assertEquals(Bindings.NONE, b.pad(JUMP));

        // Down past the table to reset, then done.
        for (int i = 0; i <= JUMP.ordinal(); i++) {
            menu.pad(Bindings.PAD_UP);
        }
        assertEquals(ControlsMenu.LAST, menu.row);
        assertEquals(ControlsMenu.DONE, menu.col);
        menu.pad(Bindings.PAD_LEFT);
        menu.pad(Bindings.PAD_A);
        assertEquals(Bindings.PAD_A, b.pad(JUMP), "reset");
        menu.pad(Bindings.PAD_B);
        assertTrue(menu.closed);
    }

    @Test
    void anUnansweredPickGivesUp() {
        ControlsMenu menu = new ControlsMenu(new Bindings());
        menu.key("Space", false);
        assertTrue(menu.listening);
        menu.step(ControlsMenu.WAIT + 0.1);
        assertFalse(menu.listening);
        assertEquals("NOTHING PRESSED", menu.message);
    }

    @Test
    void theControlsScreenOpensFromTheTitleAndFromPause() {
        Game game = new Game(new Random(1));
        Input in = new Input();
        step(game, in, 0.3);
        press(game, in, Input.Button.RIGHT);
        press(game, in, JUMP);
        assertEquals(Game.Screen.CONTROLS, game.screen);
        game.controlsKey("Escape", false);
        assertEquals(Game.Screen.TITLE, game.screen);
        press(game, in, Input.Button.LEFT);
        press(game, in, JUMP);
        assertEquals(Game.Screen.SELECT, game.screen);
        press(game, in, JUMP);
        assertEquals(Game.Screen.PLAY, game.screen);

        press(game, in, START);
        assertTrue(game.paused);
        press(game, in, JUMP);
        assertEquals(Game.Screen.CONTROLS, game.screen);
        game.controlsPad(Bindings.PAD_B);
        assertEquals(Game.Screen.PLAY, game.screen);
        assertTrue(game.paused, "back on the pause screen");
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
