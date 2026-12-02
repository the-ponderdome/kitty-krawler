package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class ChestTest {
    private static World withChest(Things.Chest.Type type) {
        World world = TestLevels.world(CatType.CLAUDE,
                "S..........",
                "###########");
        Things.Chest chest = new Things.Chest(type, Difficulty.price(type.base, world.run.coefficient()));
        chest.placeOnTile(3, 1);
        world.entities.add(chest);
        world.player.placeOnTile(3, 1);
        TestLevels.hold(world, 0.1);
        return world;
    }

    private static Things.Chest chest(World world) {
        return (Things.Chest) world.entities.stream().filter(e -> e instanceof Things.Chest).findFirst().get();
    }

    private static void pressUp(World world) {
        TestLevels.hold(world, 0.05, Input.Button.UP);
        TestLevels.hold(world, 0.05);
    }

    @Test
    void aChestTakesGoldAndGivesAnItem() {
        World world = withChest(Things.Chest.Type.SMALL);
        world.run.gold = 10;
        pressUp(world);
        assertFalse(chest(world).open, "too poor");
        assertEquals(10, world.run.gold);
        assertTrue(world.sounds.contains(Sfx.NOPE));

        world.run.gold = 40;
        pressUp(world);
        assertTrue(chest(world).open);
        assertEquals(15, world.run.gold, "a small chest costs 25 at the start");
        assertTrue(world.entities.stream().anyMatch(e -> e instanceof Things.ItemDrop));

        // The item pops out and lands; walking into it picks it up.
        TestLevels.hold(world, 1.5);
        Things.ItemDrop drop = (Things.ItemDrop) world.entities.stream().filter(e -> e instanceof Things.ItemDrop)
                .findFirst().get();
        world.player.x = drop.x;
        TestLevels.hold(world, 0.1);
        assertEquals(1, world.run.itemTotal());
        assertEquals(drop.item, world.banner, "the pickup banner shows what it does");

        int gold = world.run.gold;
        pressUp(world);
        assertEquals(gold, world.run.gold, "an open chest takes no more");
    }

    @Test
    void chestPricesGrowWithTheRun() {
        World early = withChest(Things.Chest.Type.LARGE);
        Run later = new Run(CatType.CLAUDE, 1);
        later.time = 600;
        later.stage = 3;
        int dear = Difficulty.price(Things.Chest.Type.LARGE.base, later.coefficient());
        assertTrue(dear > chest(early).price * 2, chest(early).price + " then " + dear);
    }

    @Test
    void biggerChestsGiveRarerItems() {
        Random random = new Random(5);
        int[][] tiers = new int[3][3];
        Things.Chest.Type[] types = {Things.Chest.Type.SMALL, Things.Chest.Type.LARGE, Things.Chest.Type.RARE};
        for (int t = 0; t < 3; t++) {
            Things.Chest chest = new Things.Chest(types[t], 1);
            for (int i = 0; i < 10000; i++) {
                tiers[t][chest.tier(random.nextDouble()).ordinal()]++;
            }
        }
        assertTrue(tiers[0][0] > 7500 && tiers[0][1] > 1500 && tiers[0][2] > 30, "small: mostly common");
        assertEquals(0, tiers[1][0], "big chests never hold commons");
        assertTrue(tiers[1][1] > tiers[1][2] * 3, "big: mostly uncommon");
        assertEquals(10000, tiers[2][2], "golden: always rare");
    }

    @Test
    void theLuckyCatPaysOutAtMostTwiceAndGetsDearer() {
        World world = withChest(Things.Chest.Type.SHRINE);
        world.run.gold = 100000;
        Things.Chest shrine = chest(world);
        int price = shrine.price, tries = 0;
        while (!shrine.open && tries < 200) {
            pressUp(world);
            tries++;
            assertTrue(shrine.price > price, "dearer each try");
            price = shrine.price;
        }
        assertTrue(shrine.open);
        assertEquals(Things.Chest.SHRINE_WINS, shrine.wins);
        assertEquals(2, world.entities.stream().filter(e -> e instanceof Things.ItemDrop).count());
    }
}
