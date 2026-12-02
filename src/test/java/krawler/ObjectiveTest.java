package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ObjectiveTest {
    @Test
    void theChargeFillsOnlyWhileTheCatIsCloseAndOpensOnceTheBossIsDead() {
        Objective flap = new Objective();
        assertFalse(flap.update(10, true, false), "asleep until woken");
        assertEquals(0, flap.charge);
        assertTrue(flap.activate());
        assertFalse(flap.activate(), "only wakes once");
        assertTrue(flap.charging());

        flap.update(10, false, true);
        assertEquals(0, flap.charge, "no charge while the cat is away");
        flap.update(Objective.CHARGE_TIME / 2, true, true);
        assertEquals(0.5, flap.charge, 1e-9);
        assertFalse(flap.update(Objective.CHARGE_TIME, true, true), "full, but the boss lives");
        assertEquals(1, flap.charge, 1e-9);
        assertTrue(flap.charging());
        assertTrue(flap.update(1.0 / 60, false, false), "boss dead and charge full: it opens");
        assertTrue(flap.open());
        assertFalse(flap.update(1, true, false), "opens once");
    }

    @Test
    void aBossDeadBeforeTheChargeEndsStillLeavesTheChargeToFill() {
        Objective flap = new Objective();
        flap.activate();
        assertFalse(flap.update(30, true, false));
        assertFalse(flap.open());
        assertTrue(flap.update(Objective.CHARGE_TIME, true, false));
    }

    @Test
    void theChargeRunsBetweenOneAndAHalfMinutes() {
        assertTrue(Objective.CHARGE_TIME >= 60 && Objective.CHARGE_TIME <= 90);
    }

    /** A flat room with the cat flap at its far end. */
    private static World room() {
        return TestLevels.world(CatType.PUMA,
                "..........................",
                "..........................",
                "S.......................E.",
                "##########################");
    }

    @Test
    void wakingTheFlapBringsOutTheBossAndTheExitStaysShutUntilTheEnd() {
        World world = room();
        Player p = world.player;
        p.placeOnTile(world.level.exitX, world.level.exitY);
        TestLevels.hold(world, 0.1);
        assertTrue(world.atFlap());
        TestLevels.hold(world, 0.05, Input.Button.UP);
        assertTrue(world.flap.charging());
        assertNotNull(world.boss);
        assertTrue(world.boss instanceof Boss.RatKing, "the mines' boss");
        assertTrue(world.sounds.contains(Sfx.ROAR));

        // Up again does not leave: the stage is not over.
        TestLevels.hold(world, 0.3);
        TestLevels.hold(world, 0.05, Input.Button.UP);
        assertFalse(world.exited);

        // Walk away and the charge stalls.
        world.boss.warp = 99;
        p.placeOnTile(1, 3);
        double charge = world.flap.charge;
        TestLevels.hold(world, 2);
        assertEquals(charge, world.flap.charge, 1e-9);

        // Back in the zone the charge fills, but the flap stays shut while the boss lives.
        p.placeOnTile(world.level.exitX - 2, world.level.exitY);
        world.run.trophyHealth = 1_000_000;
        world.run.refresh();
        world.run.health = world.run.maxHealth();
        TestLevels.hold(world, Objective.CHARGE_TIME + 1);
        assertEquals(1, world.flap.charge, 1e-9);
        assertTrue(world.flap.charging(), "the boss is still alive");

        // Beat the boss: the flap opens, the other creatures slink off, and it drops an item.
        Creatures.Mouse straggler = new Creatures.Mouse();
        straggler.placeOnTile(5, 3);
        world.entities.add(straggler);
        world.boss.warp = 0;
        world.strike(world.boss, 99999, 0, false, World.WHITE);
        TestLevels.hold(world, 0.05);
        assertTrue(world.flap.open());
        assertTrue(straggler.dead);
        assertTrue(world.entities.stream().anyMatch(e -> e instanceof Things.ItemDrop), "the boss leaves an item");

        p.placeOnTile(world.level.exitX, world.level.exitY);
        TestLevels.hold(world, 0.3);
        TestLevels.hold(world, 0.05, Input.Button.UP);
        assertTrue(world.exited);
    }

    @Test
    void theBossesMatchTheirBiomes() {
        assertTrue(Boss.forTheme(Theme.MINES) instanceof Boss.RatKing);
        assertTrue(Boss.forTheme(Theme.JUNGLE) instanceof Boss.Toad);
        assertTrue(Boss.forTheme(Theme.ICE) instanceof Boss.FrostBat);
        assertTrue(Boss.forTheme(Theme.DOGHOUSE) instanceof Boss.Dog);
    }

    @Test
    void aBombHurtsABossButDoesNotKillIt() {
        World world = room();
        Boss rat = new Boss.RatKing();
        rat.placeOnTile(10, 3);
        world.addEnemy(rat, false);
        world.explode(rat.centerX(), rat.centerY());
        assertFalse(rat.dead);
        assertEquals(rat.maxHp * 0.9, rat.hp, 1e-9);
    }

    @Test
    void theFrostBatGetsAtACatUnderALowCeiling() {
        // The cat stands in a slot under a thick slab; the bat must come at it from the side
        // rather than hang above the slab where it cannot dive.
        World world = TestLevels.world(CatType.PUMA,
                "........................",
                "........................",
                "............########....",
                "............########....",
                "............####........",
                "............####S.......",
                "########################");
        Player cat = world.player;
        Boss bat = new Boss.FrostBat();
        bat.x = 6 * Tile.SIZE;
        bat.y = 2 * Tile.SIZE;
        world.addEnemy(bat, false);
        Input in = new Input();
        int hits = 0;
        for (double t = 0; t < 20; t += 1.0 / 60) {
            cat.run.health = cat.run.maxHealth();
            world.step(in, 1.0 / 60);
            if (cat.run.health < cat.run.maxHealth()) {
                hits++;
            }
        }
        // Wedged above the slab it managed about one hit every four seconds, after each warp.
        assertTrue(hits >= 8, "the bat keeps reaching the cat, hits: " + hits);
    }

    @Test
    void aClearWayIsBlockedByRockButNotByOpenAir() {
        World world = TestLevels.world(CatType.PUMA,
                "..........",
                "....#.....",
                "....#.....",
                "S.........");
        Body box = new Body(16, 12);
        box.x = 2 * Tile.SIZE;
        box.y = 2 * Tile.SIZE;
        assertFalse(world.clearWay(box, 8 * Tile.SIZE, 2.5 * Tile.SIZE), "through the pillar");
        assertTrue(world.clearWay(box, 2.5 * Tile.SIZE, 4.5 * Tile.SIZE), "straight down to the floor");
    }

    @Test
    void theFinalStageHasNoFlapAndBeatingTheDogWinsTheRun() {
        Run run = BotTest.tough(CatType.CLAUDE, 3, Run.FINAL);
        World world = new World(run);
        assertNull(world.flap);
        assertTrue(world.level.arena);
        TestLevels.hold(world, 4.5);
        assertTrue(world.boss instanceof Boss.Dog, "the big dog comes out");
        world.boss.warp = 0;
        world.strike(world.boss, 1e9, 0, false, World.WHITE);
        assertTrue(world.won);

        Game game = BotTest.playing(run, world);
        Input in = new Input();
        for (double t = 0; t < 3.5; t += 1.0 / 60) {
            game.step(in, 1.0 / 60);
        }
        assertEquals(Game.Screen.WON, game.screen);
    }
}
