package krawler;

/**
 * How hard the run is right now, Risk of Rain 2 style: one number, the coefficient, that grows
 * with every minute on the clock and jumps with every stage cleared. Creatures, spawn rates,
 * chest prices, gold and experience all scale from it, so dawdling costs.
 */
final class Difficulty {
    /** Added to the coefficient per minute of run time. */
    static final double PER_MINUTE = 0.12;
    /** The coefficient is multiplied by this for each stage cleared. */
    static final double PER_STAGE = 1.15;
    /** How much the coefficient must grow to reach the next label. */
    static final double STEP = 0.5;

    static final String[] LABELS = {
        "VERY EASY", "EASY", "MEDIUM", "HARD", "VERY HARD", "INSANE", "IMPOSSIBLE", "I SEE YOU",
        "I'M COMING FOR YOU", "HAHAHAHA",
    };
    /** From calm green through yellow and red to a deep purple. */
    static final int[] COLORS = {
        0x4ec26a, 0x8fd04a, 0xe0d040, 0xf0a030, 0xf07030, 0xe04040, 0xc02a5a, 0xa02a8a, 0x7a2ab0, 0x5a1aa0,
    };

    static double coefficient(double seconds, int stagesCleared) {
        return (1 + PER_MINUTE * seconds / 60) * Math.pow(PER_STAGE, stagesCleared);
    }

    static int label(double coefficient) {
        return Math.max(0, Math.min(LABELS.length - 1, (int) ((coefficient - 1) / STEP)));
    }

    /** How far through the current label, 0 to 1 (stays full on the last one). */
    static double progress(double coefficient) {
        if (label(coefficient) == LABELS.length - 1) {
            return 1;
        }
        double x = (coefficient - 1) / STEP;
        return Math.max(0, x - Math.floor(x));
    }

    /** Creatures are a level ahead for every third of a coefficient point. */
    static double enemyLevel(double coefficient) {
        return 1 + (coefficient - 1) * 3;
    }

    static double enemyHealth(double coefficient) {
        return 1 + 0.3 * (enemyLevel(coefficient) - 1);
    }

    static double enemyDamage(double coefficient) {
        return 1 + 0.2 * (enemyLevel(coefficient) - 1);
    }

    /** What a chest or shrine costs: prices outrun the gold, as in Risk of Rain 2. */
    static int price(int base, double coefficient) {
        return (int) Math.round(base * Math.pow(coefficient, 1.25));
    }

    /** Gold and experience grow along with the coefficient. */
    static int reward(double base, double coefficient) {
        return Math.max(1, (int) Math.round(base * coefficient));
    }

    /** Seconds between waves of new creatures, before any random spread. */
    static double spawnInterval(double coefficient) {
        return 8 / (0.6 + 0.4 * coefficient);
    }

    /** How many creatures can be about at once. */
    static int crowd(double coefficient) {
        return (int) (10 + 3 * coefficient);
    }

    private Difficulty() {}
}
