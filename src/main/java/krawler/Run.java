package krawler;

/**
 * Everything that lasts for a whole run, across stages: who is playing, the seed, the purse,
 * supplies, health and the cat's current stats. Items and run upgrades change these numbers.
 */
final class Run {
    /** How many stages a run has; clearing the last one wins it. */
    static final int STAGES = 6;

    final CatType cat;
    final long seed;
    int stage;
    int gold;
    int bombs = 4, ropes = 4;
    int hearts, maxHearts;
    /** Stats start from the cat and are the numbers the game reads. */
    double speed, jumpHeight;
    int claw;
    int kills;
    /** Seconds spent in stages. */
    double time;
    /** What ended the run, or null while it is going. */
    String cause;
    /** Gold and time at the start of the current stage, for the stage summary. */
    int stageGold;
    double stageTime;

    Run(CatType cat, long seed) {
        this.cat = cat;
        this.seed = seed;
        speed = cat.speed;
        jumpHeight = cat.jumpHeight;
        hearts = maxHearts = cat.hearts;
        claw = cat.claw;
    }

    /** The seed of one stage in this run. */
    long stageSeed() {
        return seed * 1000003L + stage * 7919L;
    }

    /** Stages are numbered like Spelunky's: 1-1, 1-2, 2-1 and so on. */
    String stageName() {
        return stageName(stage);
    }

    static String stageName(int stage) {
        return (stage / 2 + 1) + "-" + (stage % 2 + 1);
    }

    /** Upward speed that reaches jumpHeight under gravity. */
    double jumpSpeed() {
        return Math.sqrt(2 * Physics.GRAVITY * jumpHeight);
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

    static String clock(double seconds) {
        int s = (int) seconds;
        String sec = String.valueOf(s % 60);
        return s / 60 + ":" + (sec.length() < 2 ? "0" + sec : sec);
    }
}
