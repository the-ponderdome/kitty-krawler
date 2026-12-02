package krawler;

/** The two heroes. Claude is quick and springy; Puma is sturdy and hits hard. */
enum CatType {
    CLAUDE("CLAUDE", "TORTOISESHELL", "FAST, JUMPS HIGH", 102, 48, 4, 1),
    PUMA("PUMA", "BOBCAT", "TOUGH, HITS HARD", 84, 40, 6, 2);

    final String name, coat, blurb;
    /** Running speed in pixels per second. */
    final double speed;
    /** Height of a full jump, in pixels (a tile is 16). */
    final double jumpHeight;
    final int hearts;
    final int claw;

    CatType(String name, String coat, String blurb, double speed, double jumpHeight, int hearts, int claw) {
        this.name = name;
        this.coat = coat;
        this.blurb = blurb;
        this.speed = speed;
        this.jumpHeight = jumpHeight;
        this.hearts = hearts;
        this.claw = claw;
    }
}
