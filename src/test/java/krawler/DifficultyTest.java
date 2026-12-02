package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DifficultyTest {
    @Test
    void theCoefficientClimbsWithTimeAndJumpsWithEachStage() {
        assertEquals(1, Difficulty.coefficient(0, 0), 1e-9);
        double previous = 0;
        for (int minute = 0; minute <= 30; minute++) {
            double c = Difficulty.coefficient(minute * 60, 0);
            assertTrue(c > previous, "minute " + minute);
            previous = c;
        }
        assertEquals(Difficulty.coefficient(300, 0) * Difficulty.PER_STAGE, Difficulty.coefficient(300, 1), 1e-9);
        assertTrue(Difficulty.coefficient(60, 3) > Difficulty.coefficient(60, 2));
    }

    @Test
    void theLabelsGoUpInOrderAndStopAtTheTop() {
        assertEquals("VERY EASY", Difficulty.LABELS[Difficulty.label(1)]);
        int last = 0;
        for (double c = 1; c < 12; c += 0.05) {
            int label = Difficulty.label(c);
            assertTrue(label == last || label == last + 1, "no skipped labels at " + c);
            double progress = Difficulty.progress(c);
            assertTrue(progress >= 0 && progress <= 1);
            last = label;
        }
        assertEquals("HAHAHAHA", Difficulty.LABELS[last]);
        assertEquals(Difficulty.LABELS.length, Difficulty.COLORS.length);
        // A quick first stage is still easy; a slow run of six stages is far along the bar.
        assertTrue(Difficulty.label(Difficulty.coefficient(150, 0)) <= 1);
        assertTrue(Difficulty.label(Difficulty.coefficient(20 * 60, 6)) >= 6);
    }

    @Test
    void creaturesGetTougherAndComeFasterAsItClimbs() {
        assertEquals(1, Difficulty.enemyHealth(1), 1e-9);
        assertEquals(1, Difficulty.enemyDamage(1), 1e-9);
        for (double c = 1; c < 6; c += 0.5) {
            assertTrue(Difficulty.enemyHealth(c + 0.5) > Difficulty.enemyHealth(c));
            assertTrue(Difficulty.enemyDamage(c + 0.5) > Difficulty.enemyDamage(c));
            assertTrue(Difficulty.spawnInterval(c + 0.5) < Difficulty.spawnInterval(c));
            assertTrue(Difficulty.crowd(c + 0.5) >= Difficulty.crowd(c));
        }
        // Health outgrows damage, so fights get longer more than they get deadlier.
        assertTrue(Difficulty.enemyHealth(4) > Difficulty.enemyDamage(4));
    }

    @Test
    void chestPricesRiseFasterThanTheGold() {
        for (Things.Chest.Type type : Things.Chest.Type.values()) {
            assertEquals(type.base, Difficulty.price(type.base, 1));
        }
        assertTrue(Things.Chest.Type.SMALL.base < Things.Chest.Type.LARGE.base);
        assertTrue(Things.Chest.Type.LARGE.base < Things.Chest.Type.RARE.base);
        int small = Difficulty.price(Things.Chest.Type.SMALL.base, 1);
        for (double c = 1.5; c < 6; c += 0.5) {
            int price = Difficulty.price(Things.Chest.Type.SMALL.base, c);
            assertTrue(price > small, "dearer at " + c);
            small = price;
            double goldGrowth = Difficulty.reward(100, c) / 100.0;
            assertTrue(price / 25.0 > goldGrowth, "prices outrun gold at " + c);
        }
    }

    @Test
    void creaturesBornLaterInTheRunAreStronger() {
        World early = TestLevels.world(CatType.PUMA, "S.......", "########");
        World late = TestLevels.world(CatType.PUMA, "S.......", "########");
        late.run.time = 15 * 60;
        Creatures.Mouse a = new Creatures.Mouse(), b = new Creatures.Mouse();
        early.addEnemy(a, false);
        late.addEnemy(b, false);
        assertTrue(b.hp > a.hp * 2, a.hp + " vs " + b.hp);
        assertTrue(b.touchDamage() > a.touchDamage());
        assertTrue(late.trapDamage(35) > early.trapDamage(35));
    }

    @Test
    void theDirectorKeepsCreaturesComingAndFasterWhenItIsHarder() {
        int calm = spawned(0), late = spawned(25 * 60);
        assertTrue(calm >= 3, "creatures keep coming: " + calm);
        assertTrue(late > calm, "more when it is harder: " + calm + " vs " + late);
    }

    /** Creatures the director brings into a big open cave in a minute. */
    private static int spawned(double runTime) {
        String[] rows = new String[16];
        rows[0] = "S" + ".".repeat(59);
        for (int i = 1; i < 15; i++) {
            rows[i] = ".".repeat(60);
        }
        rows[15] = "#".repeat(60);
        World world = TestLevels.world(CatType.PUMA, rows);
        world.run.time = runTime;
        world.run.trophyHealth = 1_000_000;
        world.run.refresh();
        world.run.health = world.run.maxHealth();
        int count = 0;
        for (double t = 0; t < 60; t += 1.0 / 60) {
            int before = world.enemyCount();
            TestLevels.hold(world, 1.0 / 60);
            count += Math.max(0, world.enemyCount() - before);
            // Keep the crowd limit out of the way: clear them as they come.
            world.entities.removeIf(e -> e instanceof Enemy && ((Enemy) e).warp <= 0);
        }
        return count;
    }
}
