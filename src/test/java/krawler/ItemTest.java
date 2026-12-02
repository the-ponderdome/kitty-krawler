package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ItemTest {
    @Test
    void thereAreAtLeastTwentyItemsInThreeTiersEachWithItsOwnIcon() {
        assertTrue(Item.values().length >= 20);
        Set<String> names = new HashSet<>(), icons = new HashSet<>();
        int[] perTier = new int[Item.Tier.values().length];
        for (Item item : Item.values()) {
            perTier[item.tier.ordinal()]++;
            assertTrue(names.add(item.title), "one name each: " + item.title);
            assertTrue(icons.add(String.join("", item.icon)), "one icon each: " + item.title);
            assertEquals(12, item.icon.length, item.title);
            for (String row : item.icon) {
                assertEquals(12, row.length(), item.title + " row " + row);
                for (char c : row.toCharArray()) {
                    assertTrue(c == '.' || Item.color(c) >= 0, item.title + " has no color for '" + c + "'");
                }
            }
            // Name and effect fit the pickup banner and the pause screen (6 pixels a letter).
            assertTrue(item.effect.length() * 6 <= 280, item.effect);
            for (char c : (item.title + item.effect).toCharArray()) {
                assertTrue(c >= ' ' && c <= 'Z', "the pixel font has no '" + c + "' in " + item.title);
            }
        }
        for (int n : perTier) {
            assertTrue(n >= 4, "every tier has a few items");
        }
        assertTrue(perTier[0] > perTier[1] && perTier[1] > perTier[2], "commons are the most common");
    }

    @Test
    void copiesStack() {
        Run run = new Run(CatType.CLAUDE, 1);
        double damage = run.damage(), speed = run.speed(), health = run.maxHealth();
        run.add(Item.SHARP_CLAWS);
        assertEquals(damage * 1.15, run.damage(), 1e-9);
        run.add(Item.SHARP_CLAWS);
        run.add(Item.SHARP_CLAWS);
        assertEquals(damage * 1.45, run.damage(), 1e-9);
        assertEquals(3, run.count(Item.SHARP_CLAWS));
        assertEquals(1, run.collected.size(), "one HUD slot, with a count");

        run.add(Item.QUICK_PAWS);
        run.add(Item.QUICK_PAWS);
        assertEquals(speed * 1.24, run.speed(), 1e-9);

        run.add(Item.CHONK);
        assertEquals(health + 25, run.maxHealth(), 1e-9);
        assertEquals(run.maxHealth(), run.health, 1e-9, "more max health comes filled");

        double before = run.clawCooldown();
        run.add(Item.CATNIP);
        assertTrue(run.clawCooldown() < before);
        assertEquals(7, run.itemTotal());
    }

    @Test
    void chancesStackButNeverPassCertainty() {
        Run one = new Run(CatType.PUMA, 1);
        one.add(Item.FLUFFY_FUR);
        assertEquals(1 - 1 / 1.15, one.stats.block, 1e-9);
        Run run = new Run(CatType.PUMA, 1);
        double last = 0;
        for (int n = 1; n <= 20; n++) {
            run.add(Item.FLUFFY_FUR);
            assertTrue(run.stats.block > last && run.stats.block < 1, "block " + run.stats.block);
            last = run.stats.block;
        }
    }

    @Test
    void itemsComeOffWhenUsedUp() {
        Run run = new Run(CatType.PUMA, 1);
        run.add(Item.NINE_LIVES);
        run.remove(Item.NINE_LIVES);
        assertEquals(0, run.count(Item.NINE_LIVES));
        assertFalse(run.collected.contains(Item.NINE_LIVES));
    }

    @Test
    void killsHealWithTunaAndPayMoreWithButtons() {
        World world = TestLevels.world(CatType.PUMA, "S.......", "########");
        world.run.add(Item.TUNA_CAN);
        world.run.add(Item.TUNA_CAN);
        world.run.add(Item.SHINY_BUTTON);
        world.run.health = 50;
        Creatures.Mouse mouse = new Creatures.Mouse();
        mouse.placeOnTile(2, 1);
        world.entities.add(mouse);
        int gold = world.run.gold;
        world.strike(mouse, 999, world.player.centerX(), true, World.WHITE);
        assertTrue(mouse.dead);
        assertEquals(50 + 16, world.run.health, 1e-9, "two tuna cans heal 16");
        assertEquals(gold + 3 + 3, world.run.gold, "a mouse's gold plus a button's");
        assertEquals(1, world.run.kills);
    }

    @Test
    void enoughLuckyWhiskersAlwaysCrit() {
        World world = TestLevels.world(CatType.PUMA, "S.......", "########");
        for (int i = 0; i < 10; i++) {
            world.run.add(Item.LUCKY_WHISKER);
        }
        Creatures.Snake snake = new Creatures.Snake();
        snake.hp = snake.maxHp = 1000;
        world.entities.add(snake);
        world.strike(snake, 10, 0, true, World.WHITE);
        assertEquals(980, snake.hp, 1e-9);
        // Damage from items themselves never crits.
        world.strike(snake, 10, 0, false, World.WHITE);
        assertEquals(970, snake.hp, 1e-9);
    }

    @Test
    void hairballsMakeThingsBleedOverTime() {
        World world = TestLevels.world(CatType.PUMA, "S.......", "########");
        for (int i = 0; i < 10; i++) {
            world.run.add(Item.HAIRBALL);
        }
        Creatures.Snake snake = new Creatures.Snake();
        snake.hp = snake.maxHp = 1000;
        snake.placeOnTile(6, 1);
        world.entities.add(snake);
        world.strike(snake, 10, 0, true, World.WHITE);
        assertTrue(snake.bleeding());
        double after = snake.hp;
        TestLevels.hold(world, 3.5);
        assertEquals(after - 2.4 * world.run.damage(), snake.hp, 1, "240% of the cat's damage over three seconds");
        assertFalse(snake.bleeding());
    }

    @Test
    void staticFurChainsKillsIntoNearbyCreatures() {
        World world = TestLevels.world(CatType.PUMA, "S..........", "###########");
        world.run.add(Item.STATIC_FUR);
        Creatures.Mouse a = new Creatures.Mouse(), b = new Creatures.Mouse(), far = new Creatures.Mouse();
        a.placeOnTile(3, 1);
        b.placeOnTile(4, 1);
        far.placeOnTile(10, 1);
        b.hp = far.hp = 5;
        world.entities.add(a);
        world.entities.add(b);
        world.entities.add(far);
        world.strike(a, 999, 0, true, World.WHITE);
        assertTrue(b.dead, "the shock reaches the mouse next door");
        assertFalse(far.dead, "but not one across the room");
        assertTrue(world.zaps.size() > 0);
        assertEquals(2, world.run.kills);
    }

    @Test
    void nineLivesCheatsDeathOncePerCopy() {
        World world = TestLevels.world(CatType.CLAUDE, "S.......", "########");
        world.run.add(Item.NINE_LIVES);
        world.player.hurt(world, 9999, "A TEST", 0, false);
        assertFalse(world.player.dead());
        assertEquals(world.run.maxHealth(), world.run.health, 1e-9);
        assertEquals(0, world.run.count(Item.NINE_LIVES));
        world.player.invuln = 0;
        world.player.hurt(world, 9999, "A TEST", 0, false);
        assertTrue(world.player.dead());
        assertEquals("A TEST", world.run.cause);
    }

    @Test
    void bubbleWrapSoaksUpDamageAndRefills() {
        World world = TestLevels.world(CatType.PUMA, "S.......", "########");
        for (int i = 0; i < 5; i++) {
            world.run.add(Item.BUBBLE_WRAP);
        }
        world.run.shield = world.run.maxShield();
        assertEquals(CatType.PUMA.health * 0.4, world.run.shield, 1e-9);
        world.player.hurt(world, 50, "A TEST", 0, false);
        assertEquals(CatType.PUMA.health, world.run.health, 1e-9, "the shield took it all");
        assertEquals(10, world.run.shield, 1e-9);
        TestLevels.hold(world, 7);
        assertEquals(world.run.maxShield(), world.run.shield, 1e-9, "refilled after a quiet spell");
    }

    @Test
    void killsGiveExperienceAndLevelsMakeTheCatStronger() {
        World world = TestLevels.world(CatType.CLAUDE, "S.......", "########");
        double damage = world.run.damage(), health = world.run.maxHealth();
        for (int i = 0; i < 5; i++) {
            Creatures.Mouse mouse = new Creatures.Mouse();
            mouse.placeOnTile(3, 1);
            world.entities.add(mouse);
            world.strike(mouse, 999, 0, false, World.WHITE);
        }
        assertEquals(2, world.run.level, "five mice at the start are worth a level");
        assertTrue(world.run.damage() > damage);
        assertTrue(world.run.maxHealth() > health);
        assertTrue(Run.xpToNext(5) > Run.xpToNext(4), "each level takes more");
    }
}
