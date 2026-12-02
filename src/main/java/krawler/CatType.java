package krawler;

/** The two heroes. Claude is quick and springy; Puma is sturdy and hits hard. */
enum CatType {
    CLAUDE("CLAUDE", "TORTOISESHELL", "FAST, JUMPS HIGH", 102, 48, 100, 16),
    PUMA("PUMA", "BOBCAT", "TOUGH, HITS HARD", 84, 40, 150, 24);

    final String name, coat, blurb;
    /** Running speed in pixels per second. */
    final double speed;
    /** Height of a full jump, in pixels (a tile is 16). */
    final double jumpHeight;
    /** Health at level 1. */
    final double health;
    /** Damage of one swipe at level 1. */
    final double claw;

    CatType(String name, String coat, String blurb, double speed, double jumpHeight, double health, double claw) {
        this.name = name;
        this.coat = coat;
        this.blurb = blurb;
        this.speed = speed;
        this.jumpHeight = jumpHeight;
        this.health = health;
        this.claw = claw;
    }
}
