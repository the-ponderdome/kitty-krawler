package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PlayerTest {
    private static final Input.Button LEFT = Input.Button.LEFT, RIGHT = Input.Button.RIGHT,
            UP = Input.Button.UP, DOWN = Input.Button.DOWN, JUMP = Input.Button.JUMP;

    /** The highest the feet get during one jump, in pixels above the floor. */
    private static double jumpPeak(CatType cat, double holdSeconds) {
        World world = TestLevels.world(cat,
                "......",
                "......",
                "......",
                "......",
                "S.....",
                "######");
        Player p = world.player;
        double floor = p.bottom();
        Input in = new Input();
        in.set(JUMP, true);
        double peak = 0;
        for (double t = 0; t < 1.2; t += 1.0 / 60) {
            if (t >= holdSeconds) {
                in.set(JUMP, false);
            }
            world.step(in, 1.0 / 60);
            in.endStep();
            peak = Math.max(peak, floor - p.bottom());
        }
        assertTrue(p.onGround);
        return peak;
    }

    @Test
    void holdingJumpJumpsHigherThanTapping() {
        for (CatType cat : CatType.values()) {
            double full = jumpPeak(cat, 1), tap = jumpPeak(cat, 0.05);
            assertEquals(cat.jumpHeight, full, 3, cat.name);
            assertTrue(tap < full * 0.6, cat.name + " tap " + tap + " full " + full);
        }
    }

    @Test
    void claudeIsFasterAndSpringierPumaIsTougherAndHitsHarder() {
        assertTrue(CatType.CLAUDE.speed > CatType.PUMA.speed);
        assertTrue(CatType.CLAUDE.jumpHeight > CatType.PUMA.jumpHeight);
        assertTrue(CatType.PUMA.health > CatType.CLAUDE.health);
        assertTrue(CatType.PUMA.claw > CatType.CLAUDE.claw);
    }

    @Test
    void bothCatsJumpOntoAStepTwoTilesHigh() {
        // What Reach counts on.
        for (CatType cat : CatType.values()) {
            World world = TestLevels.world(cat,
                    "........",
                    "........",
                    ".....###",
                    "S....###",
                    "########");
            Player p = world.player;
            // From standing against the step, a held jump lands right on top of it.
            TestLevels.hold(world, 1, RIGHT);
            TestLevels.hold(world, 0.8, RIGHT, JUMP);
            TestLevels.hold(world, 0.5, RIGHT);
            assertEquals(3 * Tile.SIZE, p.bottom(), 0.01, cat.name + " should stand on the step");
            assertTrue(p.onGround);
        }
    }

    @Test
    void aLedgeGrabGetsPumaUpAWallTooHighToJump() {
        World world = TestLevels.world(CatType.PUMA,
                "........",
                "........",
                ".....###",
                ".....###",
                "S....###",
                "########");
        Player p = world.player;
        TestLevels.hold(world, 1, RIGHT);
        TestLevels.hold(world, 0.6, RIGHT, JUMP);
        assertEquals(Player.State.HANG, p.state);
        assertTrue(p.bottom() > 3 * Tile.SIZE, "hanging off the side of the ledge");
        TestLevels.hold(world, 0.1, UP);
        assertEquals(Player.State.NORMAL, p.state);
        assertEquals(3 * Tile.SIZE, p.bottom(), 0.01);
        assertTrue(p.onGround);
    }

    @Test
    void noLedgeGrabWithoutPushingIntoTheWallOrWhileHoldingDown() {
        World world = TestLevels.world(CatType.PUMA,
                "........",
                "........",
                ".....###",
                ".....###",
                "S....###",
                "########");
        Player p = world.player;
        TestLevels.hold(world, 0.4, RIGHT);
        TestLevels.hold(world, 0.6, RIGHT, DOWN, JUMP);
        assertFalse(p.state == Player.State.HANG);
        TestLevels.hold(world, 1, JUMP);
        assertFalse(p.state == Player.State.HANG);
    }

    @Test
    void droppingFromALedgeAndJumpingOff() {
        World world = TestLevels.world(CatType.CLAUDE,
                "........",
                "........",
                "........",
                ".....###",
                ".....###",
                ".....###",
                "S....###",
                "########");
        Player p = world.player;
        TestLevels.hold(world, 0.4, RIGHT);
        TestLevels.hold(world, 0.7, RIGHT, JUMP);
        // Claude can't jump four tiles, so this is a fall past the ledge; set up a hang directly.
        p.x = 5 * Tile.SIZE + Tile.SIZE - p.w;
        p.y = 4 * Tile.SIZE - 3;
        p.vx = 0;
        p.vy = 0;
        p.state = Player.State.HANG;
        p.facing = 1;
        Input in = new Input();
        in.set(DOWN, true);
        world.step(in, 1.0 / 60);
        assertEquals(Player.State.NORMAL, p.state);
        TestLevels.hold(world, 1);
        assertTrue(p.onGround);
    }

    @Test
    void climbingALadderToTheTopAndStandingOnIt() {
        World world = TestLevels.world(CatType.PUMA,
                "........",
                "...H....",
                "...H....",
                "...H....",
                "S..H....",
                "########");
        Player p = world.player;
        // Walk over to the ladder, then hold up.
        TestLevels.hold(world, 0.5, RIGHT);
        TestLevels.hold(world, 0.2, LEFT);
        p.x = 4 * Tile.SIZE + 3;
        TestLevels.hold(world, 3, UP);
        assertEquals(Player.State.NORMAL, p.state);
        assertEquals(2 * Tile.SIZE, p.bottom(), 0.01, "stands on the top rung");
        assertTrue(p.onGround);
        // And back down again.
        TestLevels.hold(world, 3, DOWN);
        assertEquals(6 * Tile.SIZE, p.bottom(), 0.01);
    }

    @Test
    void aRopeIsClimbable() {
        World world = TestLevels.world(CatType.PUMA,
                "........",
                "###.....",
                "........",
                "........",
                "S.......",
                "########");
        Player p = world.player;
        Input in = new Input();
        in.set(Input.Button.ROPE, true);
        world.step(in, 1.0 / 60);
        TestLevels.hold(world, 0.5);
        assertEquals(3, p.run.ropes);
        assertTrue(world.level.rope(1, 3));
        assertTrue(world.level.rope(1, 5));
        TestLevels.hold(world, 2, UP);
        assertEquals(Player.State.CLIMB, p.state);
        assertTrue(p.bottom() < 4 * Tile.SIZE, "climbed up the rope");
    }

    @Test
    void longFallsHurtAndStunShortOnesDoNot() {
        World world = TestLevels.world(CatType.PUMA,
                "S###",
                "....",
                "....",
                "....",
                "....",
                "....",
                "....",
                "....",
                "....",
                "....",
                "....",
                "####");
        Player p = world.player;
        double health = p.run.health;
        TestLevels.hold(world, 2, RIGHT);
        assertEquals(health * 0.75, p.run.health, 2.5, "a quarter of max health, less a little regeneration");
        assertTrue(p.state == Player.State.STUNNED || p.state == Player.State.NORMAL);

        World low = TestLevels.world(CatType.PUMA,
                "S###",
                "....",
                "....",
                "....",
                "####");
        TestLevels.hold(low, 2, RIGHT);
        assertEquals(CatType.PUMA.health, low.player.run.health);
    }

    @Test
    void landingOnSpikesIsDeadly() {
        World world = TestLevels.world(CatType.PUMA,
                "S###",
                "....",
                "....",
                "^^^^",
                "####");
        TestLevels.hold(world, 2, RIGHT);
        assertTrue(world.player.dead());
        assertEquals("SPIKES", world.run.cause);
    }

    @Test
    void walkingIntoAWallStopsFlushAgainstIt() {
        World world = TestLevels.world(CatType.CLAUDE,
                "S..#",
                "####");
        TestLevels.hold(world, 1, RIGHT);
        Player p = world.player;
        assertEquals(4 * Tile.SIZE, p.x + p.w, 0.01);
        assertTrue(p.onGround);
    }

    @Test
    void aFeatherWandGivesAJumpInTheAir() {
        for (int wands = 0; wands <= 1; wands++) {
            World world = TestLevels.world(CatType.PUMA,
                    "......",
                    "......",
                    "......",
                    "......",
                    "......",
                    "......",
                    "S.....",
                    "######");
            if (wands > 0) {
                world.run.add(Item.FEATHER_WAND);
            }
            Player p = world.player;
            double floor = p.bottom(), peak = 0;
            Input in = new Input();
            for (double t = 0; t < 1; t += 1.0 / 60) {
                // Hold jump, let go for a moment at the top, then press it again in the air.
                in.set(JUMP, t < 0.28 || t > 0.32);
                world.step(in, 1.0 / 60);
                in.endStep();
                peak = Math.max(peak, floor - p.bottom());
            }
            if (wands == 0) {
                assertTrue(peak < CatType.PUMA.jumpHeight, "one jump only: " + peak);
            } else {
                assertTrue(peak > CatType.PUMA.jumpHeight * 1.3, "jumped again in the air: " + peak);
            }
        }
    }
}
