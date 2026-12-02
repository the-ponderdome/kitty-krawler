package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class WorldTest {
    @Test
    void aYarnBombBlowsAHoleInDirtButNotBedrock() {
        World world = TestLevels.world(CatType.PUMA,
                "S......",
                "...#...",
                "..###..",
                "...#...",
                "BBBBBBB");
        world.player.x = 100;
        world.explode(4.5 * Tile.SIZE, 3.5 * Tile.SIZE);
        assertFalse(world.level.solid(4, 3));
        assertFalse(world.level.solid(3, 3));
        assertFalse(world.level.solid(4, 4));
        assertTrue(world.level.solid(4, 5), "bedrock stays");
        assertTrue(world.flashes.size() > 0);
        assertTrue(world.sounds.contains(Sfx.BOOM));
    }

    @Test
    void aThrownBombExplodesAfterItsFuseAndHurtsTheCatNearby() {
        World world = TestLevels.world(CatType.PUMA,
                "S.......",
                "########");
        Input in = new Input();
        in.set(Input.Button.DOWN, true);
        in.set(Input.Button.BOMB, true);
        world.step(in, 1.0 / 60);
        assertEquals(3, world.run.bombs);
        assertEquals(1, world.entities.size());
        TestLevels.hold(world, 3);
        assertEquals(0, world.entities.stream().filter(e -> e.kind == Entity.Kind.BOMB).count());
        assertTrue(world.run.health < CatType.PUMA.health * 0.7, "a bomb takes 40% of max health");
        assertFalse(world.level.solid(1, 2), "the floor under it is gone");
    }

    @Test
    void clawsKillAMouseAndPumaHitsHarder() {
        for (CatType cat : CatType.values()) {
            World world = TestLevels.world(cat,
                    "S.......",
                    "########");
            Creatures.Snake snake = new Creatures.Snake();
            snake.placeOnTile(2, 1);
            world.entities.add(snake);
            Input in = new Input();
            in.set(Input.Button.CLAW, true);
            world.step(in, 1.0 / 60);
            assertEquals(Math.max(0, 22 - cat.claw), Math.max(0, snake.hp), 1e-9, cat.name);
            assertEquals(cat == CatType.PUMA, snake.dead);
        }
    }

    @Test
    void jumpingOnACreatureSquashesIt() {
        World world = TestLevels.world(CatType.CLAUDE,
                "........",
                "........",
                "S.......",
                "#.#.....",
                "########");
        Creatures.Mouse mouse = new Creatures.Mouse();
        mouse.placeOnTile(2, 4);
        world.entities.add(mouse);
        world.player.x = 2 * Tile.SIZE + 3;
        world.player.y = 10;
        world.player.peakBottom = world.player.bottom();
        TestLevels.hold(world, 0.4);
        assertTrue(mouse.dead);
        assertEquals(CatType.CLAUDE.health, world.run.health);
        assertEquals(1, world.run.kills);
    }

    @Test
    void touchingACreatureHurts() {
        World world = TestLevels.world(CatType.CLAUDE,
                "S.......",
                "########");
        Creatures.Snake snake = new Creatures.Snake();
        snake.placeOnTile(3, 1);
        world.entities.add(snake);
        TestLevels.hold(world, 1, Input.Button.RIGHT);
        assertEquals(CatType.CLAUDE.health - 20, world.run.health, 1.5, "a bite, less a little regeneration");
        assertEquals(Player.State.NORMAL, world.player.state);
    }

    @Test
    void anArrowTrapFiresOnceWhenTheCatPasses() {
        World world = TestLevels.world(CatType.PUMA,
                "...........",
                "S..........",
                "###########");
        world.level.set(11, 2, Tile.TRAP_LEFT);
        world = new World(world.run, world.level);
        TestLevels.hold(world, 0.1);
        assertEquals(Tile.TRAP_LEFT, world.level.get(11, 2), "nobody in front yet");
        world.player.x = 6 * Tile.SIZE;
        TestLevels.hold(world, 0.05);
        assertEquals(Tile.TRAP_SPENT, world.level.get(11, 2));
        TestLevels.hold(world, 1);
        assertEquals(CatType.PUMA.health - 35, world.run.health, 1.5);
    }

    @Test
    void goldIsPickedUpAndCrateGivesSupplies() {
        World world = TestLevels.world(CatType.PUMA,
                "S.......",
                "########");
        Things.Pickup gold = Things.Pickup.gold(true);
        gold.placeOnTile(3, 1);
        world.entities.add(gold);
        Things.Breakable crate = new Things.Breakable(Entity.Kind.CRATE);
        crate.placeOnTile(6, 1);
        world.entities.add(crate);
        TestLevels.hold(world, 0.8, Input.Button.RIGHT);
        assertEquals(10, world.run.gold, "a big nugget at the start of a run");
        Input in = new Input();
        in.set(Input.Button.CLAW, true);
        world.step(in, 1.0 / 60);
        assertTrue(crate.dead);
        TestLevels.hold(world, 1);
        Entity supply = world.entities.get(0);
        world.player.x = supply.x;
        TestLevels.hold(world, 0.1);
        assertEquals(4 + 4 + 3, world.run.bombs + world.run.ropes);
    }

    @Test
    void aFallingRockDropsOnTheCatBelow() {
        World world = TestLevels.world(CatType.PUMA,
                "........",
                "........",
                "........",
                "S.......",
                "########");
        Things.FallingRock rock = new Things.FallingRock();
        rock.x = 3 * Tile.SIZE + 2;
        rock.y = Tile.SIZE;
        world.entities.add(rock);
        world.player.x = 3 * Tile.SIZE + 3;
        TestLevels.hold(world, 1.5);
        assertTrue(rock.dead);
        assertEquals(CatType.PUMA.health - 35, world.run.health, 1.5);
    }

    @Test
    void aBatWakesAndChases() {
        World world = TestLevels.world(CatType.PUMA,
                "...........",
                "...........",
                "...........",
                "S..........",
                "###########");
        Creatures.Bat bat = new Creatures.Bat();
        bat.x = 6 * Tile.SIZE;
        bat.y = Tile.SIZE;
        world.entities.add(bat);
        double startX = bat.x;
        TestLevels.hold(world, 1.5);
        assertTrue(bat.awake);
        assertTrue(bat.x < startX, "flies toward the cat");
    }

    @Test
    void stagesPlayOneAfterAnotherAndDeathOffersAQuickRestart() {
        Game game = new Game(new Random(3));
        Input in = new Input();
        press(game, in, Input.Button.JUMP);
        assertEquals(Game.Screen.SELECT, game.screen);
        press(game, in, Input.Button.RIGHT);
        press(game, in, Input.Button.JUMP);
        assertEquals(Game.Screen.PLAY, game.screen);
        assertEquals(CatType.PUMA, game.run.cat);
        long seed = game.run.seed;

        // Clear stages 1 and 2 through their cat flaps.
        for (int stage = 0; stage < 2; stage++) {
            World world = game.world;
            world.entities.clear();
            world.flap.state = Objective.State.OPEN;
            world.player.placeOnTile(world.level.exitX, world.level.exitY);
            world.player.onGround = true;
            step(game, in, 0.2);
            press(game, in, Input.Button.UP);
            assertEquals(Game.Screen.CLEARED, game.screen);
            step(game, in, 0.6);
            press(game, in, Input.Button.JUMP);
            assertEquals(Game.Screen.PLAY, game.screen);
        }
        assertEquals(2, game.run.stage);
        assertEquals(Theme.ICE, game.world.level.theme, "the third stage is on the ice");

        game.world.player.die(game.world, "A TEST");
        step(game, in, 1.6);
        assertEquals(Game.Screen.DEAD, game.screen);
        step(game, in, 0.4);
        press(game, in, Input.Button.RESTART);
        assertEquals(Game.Screen.PLAY, game.screen);
        assertEquals(0, game.run.stage);
        assertEquals(CatType.PUMA.health, game.run.health);
        assertNotEquals(seed, game.run.seed);
    }

    private static void press(Game game, Input in, Input.Button b) {
        step(game, in, 0.3);
        in.set(b, true);
        game.step(in, 1.0 / 60);
        in.endStep();
        in.set(b, false);
    }

    private static void step(Game game, Input in, double seconds) {
        for (double t = 0; t < seconds; t += 1.0 / 60) {
            game.step(in, 1.0 / 60);
            in.endStep();
        }
    }
}
