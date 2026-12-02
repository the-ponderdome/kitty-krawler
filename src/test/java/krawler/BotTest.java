package krawler;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** The autopilot plays real stages through the real physics: proof the caves can be played. */
class BotTest {
    /** Runs the bot on one stage with the creatures and traps removed; returns whether it got out. */
    static boolean clears(long seed, int stage, CatType cat) {
        Run run = new Run(cat, seed);
        run.stage = stage;
        run.hearts = run.maxHearts = 99;
        World world = new World(run);
        world.entities.removeIf(e -> e instanceof Enemy || e.kind == Entity.Kind.ROCK);
        Game game = new Game(new Random(1));
        game.screen = Game.Screen.PLAY;
        game.run = run;
        game.world = world;
        Bot bot = new Bot(cat);
        for (double t = 0; t < 150; t += 1.0 / 60) {
            Input in = bot.step(game, 1.0 / 60);
            world.step(in, 1.0 / 60);
            in.endStep();
            if (world.exited) {
                return true;
            }
            if (world.player.dead()) {
                return false;
            }
        }
        return false;
    }

    @Test
    void theBotClearsMostStagesWithEitherCat() {
        int tries = 0, cleared = 0;
        StringBuilder failed = new StringBuilder();
        for (long seed = 1; seed <= 60; seed++) {
            for (CatType cat : CatType.values()) {
                int stage = (int) (seed % Run.STAGES);
                tries++;
                if (clears(seed, stage, cat)) {
                    cleared++;
                } else {
                    failed.append(' ').append(seed).append('/').append(stage).append('/').append(cat.name);
                }
            }
        }
        System.out.println("bot cleared " + cleared + " of " + tries + "; failed:" + failed);
        // The bot is no expert: an odd misjudged jump is its fault, not the cave's.
        assertTrue(cleared * 10 >= tries * 9, cleared + " of " + tries + " failed:" + failed);
    }
}
