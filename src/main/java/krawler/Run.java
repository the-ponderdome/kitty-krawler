package krawler;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything that lasts for a whole run, across stages: who is playing, the seed, the purse,
 * supplies, health, level and experience, the items picked up, and the numbers they add up to.
 */
final class Run {
    /** Six cave stages, looping through the three biomes twice, then the final boss stage. */
    static final int STAGES = 7;
    static final int FINAL = STAGES - 1;

    final CatType cat;
    final long seed;
    int stage;
    int gold;
    /** All the gold picked up this run, spent or not. */
    int goldEarned;
    int bombs = 4, ropes = 4;
    double health, shield;
    int level = 1;
    double xp;
    /** Extra max health from kills with the Mouse Trophy. */
    int trophyHealth;
    /** How many of each item the cat holds, by Item ordinal. */
    private final int[] items = new int[Item.values().length];
    /** The items in the order they were first picked up, for the HUD. */
    final List<Item> collected = new ArrayList<>();
    Stats stats;
    int kills;
    /** Seconds spent in stages. */
    double time;
    /** What ended the run, or null while it is going. */
    String cause;
    /** Gold earned and time at the start of the current stage, for the stage summary. */
    int stageGold;
    double stageTime;

    Run(CatType cat, long seed) {
        this.cat = cat;
        this.seed = seed;
        refresh();
        health = maxHealth();
    }

    // ---------------------------------------------------------------- items and stats

    int count(Item item) {
        return items[item.ordinal()];
    }

    void add(Item item) {
        if (items[item.ordinal()]++ == 0) {
            collected.add(item);
        }
        item.picked(this);
        refresh();
    }

    void remove(Item item) {
        if (items[item.ordinal()] > 0 && --items[item.ordinal()] == 0) {
            collected.remove(item);
        }
        refresh();
    }

    int itemTotal() {
        int total = 0;
        for (int n : items) {
            total += n;
        }
        return total;
    }

    /** Adds up the items again. Health rises with max health, as a new item or level should. */
    void refresh() {
        double before = stats == null ? 0 : maxHealth();
        stats = new Stats();
        for (Item item : Item.values()) {
            int n = count(item);
            if (n > 0) {
                item.stats(stats, n);
            }
        }
        double after = maxHealth();
        if (after > before && before > 0) {
            health += after - before;
        }
        health = Math.min(health, after);
        shield = Math.min(shield, maxShield());
    }

    double maxHealth() {
        return cat.health * (1 + 0.25 * (level - 1)) + stats.maxHealth + trophyHealth;
    }

    double maxShield() {
        return maxHealth() * stats.shield;
    }

    /** What one claw swipe deals. */
    double damage() {
        return cat.claw * (1 + 0.2 * (level - 1)) * stats.damage;
    }

    double speed() {
        return cat.speed * stats.speed;
    }

    double jumpHeight() {
        return cat.jumpHeight * stats.jump;
    }

    /** Upward speed that reaches jumpHeight under gravity. */
    double jumpSpeed() {
        return Math.sqrt(2 * Physics.GRAVITY * jumpHeight());
    }

    /** Seconds between swipes. */
    double clawCooldown() {
        return Math.max(0.08, Player.SWIPE_COOLDOWN / stats.attackSpeed);
    }

    /** Health back per second. */
    double regen() {
        return 0.6 + 0.12 * (level - 1) + stats.regen;
    }

    // ---------------------------------------------------------------- difficulty and levels

    double coefficient() {
        return Difficulty.coefficient(time, stage);
    }

    /** Experience needed to go from this level to the next. */
    static double xpToNext(int level) {
        return 10 * Math.pow(1.4, level - 1);
    }

    /** Adds experience; returns how many levels it brought. */
    int gainXp(double amount) {
        xp += amount;
        int gained = 0;
        while (xp >= xpToNext(level)) {
            xp -= xpToNext(level);
            level++;
            gained++;
        }
        if (gained > 0) {
            refresh();
        }
        return gained;
    }

    // ---------------------------------------------------------------- names

    /** Stages are numbered from 1; the last is the final boss. */
    String stageName() {
        return stageName(stage);
    }

    static String stageName(int stage) {
        return stage == FINAL ? "FINAL STAGE" : "STAGE " + (stage + 1);
    }

    /** The seed as six letters and digits, easy to read and share. */
    String seedText() {
        return seedText(seed);
    }

    static String seedText(long seed) {
        String text = Long.toString(Math.abs(seed) % 2176782336L, 36).toUpperCase();
        while (text.length() < 6) {
            text = "0" + text;
        }
        return text;
    }

    static long parseSeed(String text) {
        try {
            return Long.parseLong(text.trim().toLowerCase(), 36);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** The seed of one stage in this run. */
    long stageSeed() {
        return seed * 1000003L + stage * 7919L;
    }

    static String clock(double seconds) {
        int s = (int) seconds;
        String sec = String.valueOf(s % 60);
        return s / 60 + ":" + (sec.length() < 2 ? "0" + sec : sec);
    }
}
