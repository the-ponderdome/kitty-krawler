package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LevelGenTest {
    @Test
    void theExitCanAlwaysBeReachedOnFoot() {
        LevelGen.fallbacks = 0;
        int stages = 0;
        for (long seed = 0; seed < 1500; seed++) {
            for (int stage = 0; stage < Run.FINAL; stage += 1 + (int) (seed % 2)) {
                Level level = LevelGen.generate(seed * 7 + 3, stage);
                stages++;
                assertTrue(Reach.canReach(level, level.entryX, level.entryY, level.exitX, level.exitY),
                        "seed " + seed + " stage " + stage);
            }
        }
        // The plain corridor is a last resort, not the usual result.
        assertTrue(LevelGen.fallbacks * 100 < stages, LevelGen.fallbacks + " of " + stages);
    }

    @Test
    void doorsStandOnTheFloorWithRoomAbove() {
        for (long seed = 0; seed < 300; seed++) {
            Level level = LevelGen.generate(seed, (int) (seed % Run.FINAL));
            for (int[] door : new int[][] {{level.entryX, level.entryY}, {level.exitX, level.exitY}}) {
                assertEquals(Tile.AIR, level.get(door[0], door[1]));
                assertFalse(level.solid(door[0], door[1] - 1));
                assertTrue(level.solid(door[0], door[1] + 1));
            }
            assertTrue(level.entryY <= RoomTemplates.H, "the entrance is in the top row of rooms");
            assertTrue(level.exitY > 2 * RoomTemplates.H, "the cat flap is in the lower half of the cave");
        }
    }

    @Test
    void theStageIsFramedInBedrock() {
        Level level = LevelGen.generate(42, 0);
        for (int x = 0; x < level.w; x++) {
            assertEquals(Tile.BEDROCK, level.get(x, 0));
            assertEquals(Tile.BEDROCK, level.get(x, level.h - 1));
        }
        for (int y = 0; y < level.h; y++) {
            assertEquals(Tile.BEDROCK, level.get(0, y));
            assertEquals(Tile.BEDROCK, level.get(level.w - 1, y));
        }
    }

    @Test
    void theSameSeedGivesTheSameCaveAndOthersDiffer() {
        Level a = LevelGen.generate(1234, 2), b = LevelGen.generate(1234, 2), c = LevelGen.generate(1235, 2);
        assertEquals(dump(a), dump(b));
        assertEquals(a.spawns.size(), b.spawns.size());
        assertNotEquals(dump(a), dump(c));
    }

    @Test
    void stagesFillUpWithCreaturesAndTreasure() {
        int early = 0, late = 0;
        for (long seed = 0; seed < 100; seed++) {
            early += creatures(LevelGen.generate(seed, 0));
            late += creatures(LevelGen.generate(seed, 5));
            Level level = LevelGen.generate(seed, 0);
            assertTrue(level.spawns.stream().anyMatch(s -> s.kind == Spawn.Kind.GOLD || s.kind == Spawn.Kind.POT));
        }
        assertTrue(early / 100 >= 4, "about " + early / 100 + " creatures in 1-1");
        assertTrue(late > early * 1.3, "deeper stages are busier: " + early + " vs " + late);
    }

    @Test
    void spawnsSitInOpenCells() {
        for (long seed = 0; seed < 200; seed++) {
            Level level = LevelGen.generate(seed, (int) (seed % Run.FINAL));
            for (Spawn s : level.spawns) {
                assertFalse(level.solid(s.tx, s.ty), s.kind + " inside rock");
            }
        }
    }

    @Test
    void theStagesLoopThroughTheBiomesThenTheDogHouse() {
        Theme[] expected = {Theme.MINES, Theme.JUNGLE, Theme.ICE, Theme.MINES, Theme.JUNGLE, Theme.ICE, Theme.DOGHOUSE};
        for (int stage = 0; stage < Run.STAGES; stage++) {
            assertEquals(expected[stage], Theme.forStage(stage), "stage " + (stage + 1));
        }
        assertEquals(Theme.JUNGLE, LevelGen.generate(5, 4).theme);
        assertTrue(LevelGen.arena(5).arena);
    }

    @Test
    void everyStageHasChestsMostlyWithinReach() {
        int chests = 0, reachable = 0, stages = 0;
        for (long seed = 0; seed < 200; seed++) {
            Level level = LevelGen.generate(seed, (int) (seed % Run.FINAL));
            boolean[] reach = Reach.from(level, level.entryX, level.entryY);
            int here = 0;
            for (Spawn s : level.spawns) {
                if (s.kind == Spawn.Kind.CHEST_SMALL || s.kind == Spawn.Kind.CHEST_LARGE || s.kind == Spawn.Kind.CHEST_RARE) {
                    here++;
                    if (reach[s.tx + s.ty * level.w]) {
                        reachable++;
                    }
                }
            }
            assertTrue(here >= 3, "seed " + seed + " has " + here + " chests");
            chests += here;
            stages++;
        }
        assertTrue(reachable * 10 >= chests * 8, reachable + " of " + chests + " chests reachable on foot");
        System.out.println("chests per stage: " + (double) chests / stages);
    }

    @Test
    void reachFollowsTheMovementRules() {
        // Two tiles up is a jump; three is not (without a rope).
        Level two = TestLevels.parse(
                "......",
                "....##",
                "S...##",
                "######");
        assertTrue(Reach.canReach(two, two.entryX, two.entryY, 5, 1));
        Level three = TestLevels.parse(
                "......",
                "....##",
                "....##",
                "S...##",
                "######");
        assertFalse(Reach.canReach(three, three.entryX, three.entryY, 5, 1));
        // Spikes in the only way through block the path; a ladder over a wall opens it.
        Level spikes = TestLevels.parse(
                "S.^^^.E",
                "#######");
        assertFalse(Reach.canReach(spikes, spikes.entryX, spikes.entryY, spikes.exitX, spikes.exitY));
        Level ladder = TestLevels.parse(
                "...H...",
                "...H###",
                "...H###",
                "S..H###",
                "#######");
        assertTrue(Reach.canReach(ladder, ladder.entryX, ladder.entryY, 6, 1));
        // A drop long enough to hurt is never part of the promised way down.
        assertFalse(Reach.canReach(cliff(10), 1, 1, 2, 11));
        assertTrue(Reach.canReach(cliff(7), 1, 1, 2, 8));
    }

    /** A ledge with a sheer drop of this many tiles beside it. */
    private static Level cliff(int drop) {
        String[] rows = new String[drop + 2];
        rows[0] = "S.";
        for (int i = 1; i <= drop; i++) {
            rows[i] = "#.";
        }
        rows[drop + 1] = "##";
        return TestLevels.parse(rows);
    }

    private static int creatures(Level level) {
        int n = 0;
        for (Spawn s : level.spawns) {
            if (s.kind.ordinal() <= Spawn.Kind.FROG.ordinal()) {
                n++;
            }
        }
        return n;
    }

    private static String dump(Level level) {
        StringBuilder text = new StringBuilder();
        for (int y = 0; y < level.h; y++) {
            for (int x = 0; x < level.w; x++) {
                text.append((char) ('a' + level.get(x, y)));
            }
            text.append('\n');
        }
        return text.toString();
    }
}
