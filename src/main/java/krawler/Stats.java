package krawler;

/**
 * The numbers items change, gathered fresh whenever the cat's items change. Each item's
 * stats() hook adds its share for however many copies the cat holds; Run turns the totals
 * into the speeds, damage and health the game reads.
 */
final class Stats {
    /** Multipliers, 1 meaning unchanged. */
    double damage = 1, attackSpeed = 1, speed = 1, jump = 1, stomp = 1, bombRadius = 1;
    /** Chances from 0 to 1. */
    double crit, block;
    /** Flat extra maximum health, health per second, and a shield as a share of max health. */
    double maxHealth, regen, shield;
    /** Extra jumps in the air; extra rolls for anything left to chance. */
    int airJumps, luck;
    /** Extra claw reach in pixels. */
    double reach;
    /** Whether the cat's own yarn bombs leave it unharmed. */
    boolean bombSafe;
}
