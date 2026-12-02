package krawler;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** The autopilot plays real stages through the real physics: proof the caves can be played. */
class BotTest {
    /** A run the cat cannot lose, for checking the caves rather than the bot's fighting. */
    static Run tough(CatType cat, long seed, int stage) {
        Run run = new Run(cat, seed);
        run.stage = stage;
        run.trophyHealth = 1_000_000;
        run.refresh();
        run.health = run.maxHealth();
        return run;
    }

    static Game playing(Run run, World world) {
        Game game = new Game(new Random(1));
        game.screen = Game.Screen.PLAY;
        game.run = run;
        game.world = world;
        return game;
    }

    /**
     * Runs the bot on one stage with the creatures and traps removed; returns whether it found
     * and woke the cat flap.
     */
    static boolean findsTheFlap(long seed, int stage, CatType cat) {
        Run run = tough(cat, seed, stage);
        World world = new World(run);
        world.entities.removeIf(e -> e instanceof Enemy || e.kind == Entity.Kind.ROCK || e instanceof Things.Chest);
        Game game = playing(run, world);
        Bot bot = new Bot(cat);
        for (double t = 0; t < 150; t += 1.0 / 60) {
            Input in = bot.step(game, 1.0 / 60);
            world.step(in, 1.0 / 60);
            in.endStep();
            if (world.flap.state != Objective.State.IDLE) {
                return true;
            }
        }
        return false;
    }

    @Test
    void theBotFindsTheCatFlapOnMostStagesWithEitherCat() {
        int tries = 0, found = 0;
        StringBuilder failed = new StringBuilder();
        for (long seed = 1; seed <= 60; seed++) {
            for (CatType cat : CatType.values()) {
                int stage = (int) (seed % Run.FINAL);
                tries++;
                if (findsTheFlap(seed, stage, cat)) {
                    found++;
                } else {
                    failed.append(' ').append(seed).append('/').append(stage).append('/').append(cat.name);
                }
            }
        }
        System.out.println("bot found the flap " + found + " of " + tries + "; failed:" + failed);
        // The bot is no expert: an odd misjudged jump is its fault, not the cave's.
        assertTrue(found * 10 >= tries * 9, found + " of " + tries + " failed:" + failed);
    }

    /** A whole stage the real way: creatures, chests, the charge, the boss, and out. */
    @Test
    void theBotClearsWholeStagesWithTheFlapAndTheBoss() {
        int cleared = 0;
        StringBuilder log = new StringBuilder();
        for (long seed = 1; seed <= 6; seed++) {
            int stage = (int) (seed - 1) % 3;
            CatType cat = CatType.values()[(int) (seed % 2)];
            Run run = tough(cat, seed, stage);
            run.gold = 200;
            World world = new World(run);
            Game game = playing(run, world);
            Bot bot = new Bot(cat);
            double t = 0;
            for (; t < 400 && !world.exited; t += 1.0 / 60) {
                Input in = bot.step(game, 1.0 / 60);
                world.step(in, 1.0 / 60);
                in.endStep();
            }
            log.append(String.format(" [seed %d stage %d %s: %s in %.0fs, boss %s, %d items, level %d]", seed, stage + 1,
                    cat.name, world.exited ? "out" : world.flap.state + " " + (int) (world.flap.charge * 100) + "%", t,
                    world.boss == null ? "none" : world.boss.dead ? "beaten" : "alive", run.itemTotal(), run.level));
            if (world.exited) {
                cleared++;
            }
        }
        System.out.println("whole stages:" + log);
        assertTrue(cleared >= 5, log.toString());
    }

    /** The final stage: the bot beats the big dog. */
    @Test
    void theBotBeatsTheBigDog() {
        Run run = tough(CatType.PUMA, 7, Run.FINAL);
        World world = new World(run);
        Game game = playing(run, world);
        Bot bot = new Bot(CatType.PUMA);
        for (double t = 0; t < 300 && !world.won; t += 1.0 / 60) {
            Input in = bot.step(game, 1.0 / 60);
            world.step(in, 1.0 / 60);
            in.endStep();
        }
        assertTrue(world.won, "the dog has " + (world.boss == null ? "not appeared" : (int) world.boss.hp + " health left"));
    }
}
