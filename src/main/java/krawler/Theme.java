package krawler;

/** The look and feel of a group of stages: colors, how dark it is, how slippery, who lives there. */
enum Theme {
    MINES("THE MINES", 0.8, 1.0,
            new int[] {0x6b4a32, 0x4f3524, 0x8a6544, 0x2e1f16}, 0x7c7266, 0xa89c8c,
            0x2a1d17, 0x1f1611, 0x9a6b3c, 0xe8b04a,
            new Spawn.Kind[] {Spawn.Kind.MOUSE, Spawn.Kind.MOUSE, Spawn.Kind.SNAKE},
            new Spawn.Kind[] {Spawn.Kind.BAT, Spawn.Kind.SPIDER}),
    JUNGLE("THE JUNGLE", 0.74, 1.0,
            new int[] {0x4b5a2e, 0x34411f, 0x6b7c3d, 0x1d2612}, 0x5f6f58, 0x8a9c7d,
            0x1b2416, 0x141b10, 0x4f9a3a, 0x8fdc5a,
            new Spawn.Kind[] {Spawn.Kind.FROG, Spawn.Kind.SNAKE, Spawn.Kind.MOUSE},
            new Spawn.Kind[] {Spawn.Kind.BAT, Spawn.Kind.SPIDER, Spawn.Kind.SPIDER}),
    ICE("THE ICE CAVES", 0.66, 0.22,
            new int[] {0x6d8fb3, 0x4a6890, 0x9cc0de, 0x2a3c5c}, 0x8aa4c0, 0xd8ecff,
            0x17223a, 0x111a2d, 0xb8e4f4, 0xffffff,
            new Spawn.Kind[] {Spawn.Kind.MOUSE, Spawn.Kind.FROG, Spawn.Kind.SNAKE},
            new Spawn.Kind[] {Spawn.Kind.BAT, Spawn.Kind.BAT, Spawn.Kind.SPIDER}),
    DOGHOUSE("THE DOG HOUSE", 0.5, 1.0,
            new int[] {0x8a4a30, 0x6a3422, 0xa86a44, 0x3a1a12}, 0x8a7a70, 0xb8a898,
            0x3a2418, 0x2a1810, 0xb88a4a, 0xd8b070,
            new Spawn.Kind[] {Spawn.Kind.MOUSE},
            new Spawn.Kind[] {Spawn.Kind.BAT});

    final String title;
    /** How dark the unlit cave is, from 0 (bright) to 1 (black). */
    final double darkness;
    /** 1 for normal ground, less for slippery ice. */
    final double grip;
    /** Dirt: base, shadow, highlight, outline. */
    final int[] dirt;
    final int stone, stoneLight;
    /** The cave wall behind everything. */
    final int back, backDark;
    /** Ladder or vine color, and the moss/grass/snow on top of the ground. */
    final int climb, top;
    final Spawn.Kind[] walkers, ceiling;

    Theme(String title, double darkness, double grip, int[] dirt, int stone, int stoneLight,
            int back, int backDark, int climb, int top, Spawn.Kind[] walkers, Spawn.Kind[] ceiling) {
        this.title = title;
        this.darkness = darkness;
        this.grip = grip;
        this.dirt = dirt;
        this.stone = stone;
        this.stoneLight = stoneLight;
        this.back = back;
        this.backDark = backDark;
        this.climb = climb;
        this.top = top;
        this.walkers = walkers;
        this.ceiling = ceiling;
    }

    /** The caves loop mines, jungle, ice, and again; the final stage is the dog house. */
    static Theme forStage(int stage) {
        return stage >= Run.FINAL ? DOGHOUSE : values()[stage % 3];
    }
}
