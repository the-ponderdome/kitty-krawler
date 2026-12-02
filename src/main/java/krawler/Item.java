package krawler;

import java.util.Random;

/**
 * Everything a chest can hold. Each item is one entry: its tier, a cat-themed name, a one-line
 * effect, a 12 x 12 icon typed out as text (see color()), and whichever small hooks it needs.
 * Copies stack: every hook is told how many the cat holds.
 */
enum Item {
    // ---------------------------------------------------------------- common
    SHARP_CLAWS(Tier.COMMON, "SHARP CLAWS", "+15% CLAW DAMAGE", new String[] {
        "............",
        "..sW..sW..sW",
        "..WW..WW..WW",
        ".sWW.sWW.sWW",
        ".WWs.WWs.WWs",
        ".WW..WW..WW.",
        ".WW..WW..WW.",
        ".Ws..Ws..Ws.",
        ".W...W...W..",
        ".W...W...W..",
        ".s...s...s..",
        "............",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.damage += 0.15 * n;
        }
    },
    CATNIP(Tier.COMMON, "CATNIP", "CLAW 15% FASTER", new String[] {
        "......AA....",
        ".....AaaA...",
        "..AA.AaaA...",
        ".AaaA.AaA.A.",
        ".AaaaAAA.AaA",
        "..AaaA.AAaaA",
        "...AA.A.AaA.",
        "......A..A..",
        ".....A......",
        "....A.......",
        "...n........",
        "..n.........",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.attackSpeed += 0.15 * n;
        }
    },
    LUCKY_WHISKER(Tier.COMMON, "LUCKY WHISKER", "10% CHANCE TO CRIT FOR DOUBLE DAMAGE", new String[] {
        ".........Y..",
        "........YzY.",
        ".........Y..",
        "............",
        "WWw.........",
        "...WWw......",
        "......WWw...",
        "........Ww..",
        ".........W..",
        "..........W.",
        "..........W.",
        "...........w",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.crit += 0.1 * n;
        }
    },
    QUICK_PAWS(Tier.COMMON, "QUICK PAWS", "RUN 12% FASTER", new String[] {
        "............",
        "...hh..hh...",
        "...hh..hh...",
        ".hh......hh.",
        ".hh......hh.",
        "....hhhh....",
        "w..hhhhhh...",
        "..hhhhhhhh..",
        "w.hhhhhhhh..",
        "...hhhhhh...",
        "w...........",
        "............",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.speed += 0.12 * n;
        }
    },
    SPRINGY_TOES(Tier.COMMON, "SPRINGY TOES", "JUMP 8% HIGHER", new String[] {
        ".....YY.....",
        "....YzzY....",
        "...Y.zz.Y...",
        ".....zz.....",
        "....SSSS....",
        ".....ss.....",
        "....SSSS....",
        ".....ss.....",
        "....SSSS....",
        "...hhhhhh...",
        "..hhhhhhhh..",
        "..pppppppp..",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.jump += 0.08 * n;
        }
    },
    TUNA_CAN(Tier.COMMON, "TUNA CAN", "KILLS HEAL 8 HEALTH", new String[] {
        "............",
        "...ssssss...",
        ".ssSSSSSSss.",
        "sSSssssssSSs",
        "sssssssssssS",
        "SLLLLLLLLLLS",
        "SLeeLLeLLLLS",
        "SLLeeLLLeeLS",
        "SLLLLLLLLLLS",
        ".SsssssssSS.",
        "...SSSSSS...",
        "............",
    }) {
        @Override
        void onKill(World w, Enemy e, int n) {
            w.heal(8 * n);
        }
    },
    WARM_MILK(Tier.COMMON, "WARM MILK", "+1.5 HEALTH BACK EVERY SECOND", new String[] {
        "...w...w....",
        "....w...w...",
        "...w...w....",
        "............",
        ".EEEEEEEEE..",
        ".EWWWWWWWE..",
        ".EeeeeeeeEEE",
        ".EeWeeeeeE.E",
        ".EeWeeeeeE.E",
        ".EeeeeeeeEEE",
        ".EeeeeeeeE..",
        "..EEEEEEE...",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.regen += 1.5 * n;
        }
    },
    CARDBOARD_BOX(Tier.COMMON, "CARDBOARD BOX", "STAND STILL TO HEAL 4% A SECOND", new String[] {
        "..I.....I...",
        "...I...I....",
        "....I.I.....",
        "IIIIIiIIIIII",
        "iIIIIIIIIIIi",
        "iIIIIIIIIIIi",
        "iIIIiiiIIIIi",
        "iIIIIIIIIIIi",
        "iIIIIIIIIIIi",
        "iIIIIIIIIIIi",
        "iIIIIIIIIIIi",
        "iiiiiiiiiiii",
    }) {
        @Override
        void update(World w, double dt, int n) {
            if (w.player.still > 1) {
                w.heal(w.run.maxHealth() * 0.04 * n * dt);
            }
        }
    },
    HAIRBALL(Tier.COMMON, "HAIRBALL", "10% CHANCE ON HIT TO MAKE IT BLEED", new String[] {
        "............",
        "...OoOoO....",
        "..oOoooOo...",
        ".OooOoOooO..",
        ".oOoooooOo..",
        ".OoooOooOoO.",
        ".oOoOoooOo..",
        "..OoooOoO...",
        "...oOoOo....",
        "............",
        ".......RR...",
        "......RrR...",
    }) {
        @Override
        void onHit(World w, Enemy target, double damage, int n) {
            if (w.chance(0.1 * n)) {
                target.bleed(2.4 * w.run.damage());
            }
        }
    },
    FLUFFY_FUR(Tier.COMMON, "FLUFFY FUR", "15% CHANCE TO SHRUG OFF A HIT", new String[] {
        "....e.e.....",
        "..e.eWe.e...",
        "...eWWWe..e.",
        ".eeWWWWWee..",
        "..eWWWWWWWe.",
        ".eWWWeWWWWe.",
        "eWWWWWWWeWe.",
        ".eWWeWWWWWWe",
        "..eWWWWWWWe.",
        "..eeWWWWee..",
        ".e..eeee..e.",
        "............",
    }) {
        @Override
        void stats(Stats s, int n) {
            // Copies stack hyperbolically, so it never reaches certainty.
            s.block = 1 - 1 / (1 + 0.15 * n);
        }
    },
    BUBBLE_WRAP(Tier.COMMON, "BUBBLE WRAP", "A SHIELD OF 8% MAX HEALTH THAT REFILLS", new String[] {
        "llllllllllll",
        "lLWl.lLWl.ll",
        "lLLl.lLLl.ll",
        "llllllllllll",
        "l.lLWl.lLWll",
        "l.lLLl.lLLll",
        "llllllllllll",
        "lLWl.lLWl.ll",
        "lLLl.lLLl.ll",
        "llllllllllll",
        "l.lLWl.lLWll",
        "llllllllllll",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.shield += 0.08 * n;
        }
    },
    SHINY_BUTTON(Tier.COMMON, "SHINY BUTTON", "KILLS DROP 3 MORE GOLD", new String[] {
        "............",
        "...yyyyyy...",
        "..yYYYYYYy..",
        ".yYzYYYYYYy.",
        ".yYYYyyYYYy.",
        ".yYYy..yYYy.",
        ".yYYy..yYYy.",
        ".yYYYyyYYYy.",
        ".yYYYYYYYYy.",
        "..yYYYYYYy..",
        "...yyyyyy...",
        "............",
    }) {
        @Override
        void onKill(World w, Enemy e, int n) {
            w.earn(Difficulty.reward(3 * n, w.run.coefficient()), e.centerX(), e.y - 6, false);
        }
    },
    CHONK(Tier.COMMON, "CHONK", "+25 MAX HEALTH", new String[] {
        "............",
        "..K......K..",
        ".KoK....KoK.",
        ".KooKKKKooK.",
        "KooooooooooK",
        "KoKWooooKWoK",
        "KoKKooooKKoK",
        "KoooohhooooK",
        "KooooKKooooK",
        "KooooooooooK",
        ".KooooooooK.",
        "..KKKKKKKK..",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.maxHealth += 25 * n;
        }
    },

    // ---------------------------------------------------------------- uncommon
    FEATHER_WAND(Tier.UNCOMMON, "FEATHER WAND", "JUMP ONE MORE TIME IN THE AIR", new String[] {
        "........qq..",
        ".......qQqq.",
        "......qQqqQ.",
        ".....qQqqq..",
        ".....QqqQ...",
        "....tQqq....",
        "...t.qQ.....",
        "..t.........",
        ".t..........",
        "t...........",
        "............",
        "............",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.airJumps += n;
        }
    },
    LONG_WHISKERS(Tier.UNCOMMON, "LONG WHISKERS", "CLAWS REACH 5 PIXELS FARTHER", new String[] {
        "............",
        "WW......WW..",
        "..WW..WW....",
        "....KK......",
        "WWWWKKWWWWWW",
        "....KK......",
        "..WW..WW....",
        "WW......WW..",
        "............",
        "............",
        "............",
        "............",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.reach += Math.min(30, 5 * n);
        }
    },
    ZOOMIES(Tier.UNCOMMON, "ZOOMIES", "KILLS GIVE A BURST OF SPEED", new String[] {
        "............",
        "......YY....",
        ".....YY.....",
        "....YYY.....",
        "...YYYYYY...",
        ".....YYY....",
        "....YY......",
        "w..YY.......",
        "..YY........",
        "w.Y.........",
        "............",
        "............",
    }) {
        @Override
        void onKill(World w, Enemy e, int n) {
            w.player.zoom = Math.max(w.player.zoom, 1.5 + 0.5 * n);
        }
    },
    STATIC_FUR(Tier.UNCOMMON, "STATIC FUR", "KILLS SHOCK CREATURES NEARBY", new String[] {
        "....z.......",
        "...zY.e.e...",
        "..zY.eWeWe..",
        ".zYYeWWWWWe.",
        "..zYYWWWWWe.",
        "...zYWWWWe..",
        "..eYYYWWWe..",
        ".eWWYWWWWe..",
        "..eWYWWWe...",
        "...eYeee....",
        "....Y.......",
        "............",
    }) {
        @Override
        void onKill(World w, Enemy e, int n) {
            w.zapAround(e.centerX(), e.centerY(), 72, 1 + n, w.run.damage(), e);
        }
    },
    BELL_COLLAR(Tier.UNCOMMON, "BELL COLLAR", "25% CHANCE A HIT CHAINS TO MORE FOES", new String[] {
        "............",
        "RRRRRRRRRRRR",
        "rrrrrrrrrrrr",
        ".....yy.....",
        "....yYYy....",
        "...yYzYYy...",
        "...yYYYYy...",
        "..yYYYYYYy..",
        "..yyyyyyyy..",
        ".....KK.....",
        "............",
        "............",
    }) {
        @Override
        void onHit(World w, Enemy target, double damage, int n) {
            if (w.chance(0.25)) {
                w.zapAround(target.centerX(), target.centerY(), 90, 1 + n, damage * 0.8, target);
            }
        }
    },
    POUNCE_PADS(Tier.UNCOMMON, "POUNCE PADS", "JUMPING ON THINGS HITS TWICE AS HARD", new String[] {
        "..hh..hh....",
        "..hh..hh....",
        "hh......hh..",
        "hh.hhhh.hh..",
        "..hhhhhh....",
        ".hhhhhhhh...",
        ".hhhhhhhh...",
        "..hh..hh....",
        "......Y.....",
        "...Y..Y..Y..",
        "....Y.Y.Y...",
        "............",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.stomp += n;
        }
    },
    MOUSE_TROPHY(Tier.UNCOMMON, "MOUSE TROPHY", "EACH KILL: +1 MAX HEALTH, UP TO 40", new String[] {
        "...GG.......",
        "..GpG.......",
        ".GGGGGGG....",
        "GGGGGGKGG...",
        "pGGGGGGGGp..",
        "..YYYYYYY...",
        "..YzYYYYY...",
        "...YYYYY....",
        "....YYY.....",
        ".....Y......",
        "...yyyyy....",
        "..yyyyyyy...",
    }) {
        @Override
        void onKill(World w, Enemy e, int n) {
            if (w.run.trophyHealth < 40 * n) {
                w.run.trophyHealth++;
                w.run.refresh();
                w.heal(1);
            }
        }
    },
    STASH_POUCH(Tier.UNCOMMON, "STASH POUCH", "+2 YARN BOMBS AND ROPES EVERY STAGE", new String[] {
        "....tttt....",
        ".....tt.....",
        "...BBBBBB...",
        "..BBBBBBBB..",
        ".BBMMBBTTBB.",
        ".BMmMMBTtTB.",
        ".BMMmMBTTTB.",
        ".BBMMBBtTtB.",
        ".BBBBBBBBBB.",
        "..BBBBBBBB..",
        "...bbbbbb...",
        "............",
    }) {
        @Override
        void picked(Run run) {
            stage(run, 1);
        }

        @Override
        void stage(Run run, int n) {
            run.bombs += 2 * n;
            run.ropes += 2 * n;
        }
    },

    // ---------------------------------------------------------------- rare
    NINE_LIVES(Tier.RARE, "NINE LIVES", "CHEAT DEATH ONCE, THEN IT IS GONE", new String[] {
        "............",
        ".RRRR..RRRR.",
        "RRWRRRRRRRRr",
        "RRRRWWWRRRRr",
        "RRRWRRRWRRRr",
        "RRRRWWWWRRRr",
        ".RRRRRRWRRr.",
        "..RRRWWRRr..",
        "...RRRRRr...",
        "....RRRr....",
        ".....Rr.....",
        "............",
    }) {
        @Override
        boolean saves(World w, int n) {
            w.run.remove(this);
            return true;
        }
    },
    THUNDER_PURR(Tier.RARE, "THUNDER PURR", "ZAPS NEARBY CREATURES EVERY SECOND", new String[] {
        "...VVVVVV...",
        "..VvvvvvvV..",
        ".VvvzvvvvvV.",
        ".VvvzzvvvvV.",
        "..VVzzzVVV..",
        "....zzz.....",
        ".....zzz....",
        "......zz....",
        ".....zz.....",
        "....zz......",
        "...z........",
        "............",
    }) {
        @Override
        void update(World w, double dt, int n) {
            if (w.itemClock(this, dt, 1)) {
                w.zapAround(w.player.centerX(), w.player.centerY(), 100, 1 + n, w.run.damage() * 1.5, null);
            }
        }
    },
    BIG_ROAR(Tier.RARE, "BIG ROAR", "CLAW HITS BURST FOR 60% DAMAGE AROUND", new String[] {
        "...o..o..o..",
        "....o.o.o...",
        "o...........",
        ".o..KKKK..o.",
        "...KoooOK...",
        "oo.KWKKWK.oo",
        "...KRRRRK...",
        ".o.KRWWRK.o.",
        "o...KRRK....",
        ".....KK....o",
        "....o.o.o...",
        "...o..o..o..",
    }) {
        @Override
        void onHit(World w, Enemy target, double damage, int n) {
            w.burst(target.centerX(), target.centerY(), 36, w.run.damage() * 0.6 * n, target);
        }
    },
    CATS_CRADLE(Tier.RARE, "CAT'S CRADLE", "YOUR YARN BOMBS CAN'T HURT YOU, BLAST WIDER", new String[] {
        "M..........M",
        ".M........M.",
        "..M......M..",
        "...MmmmmM...",
        "...m.MM.m...",
        "...m.MM.m...",
        "...MmmmmM...",
        "..M......M..",
        ".M........M.",
        "M..........M",
        "............",
        "............",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.bombSafe = true;
            s.bombRadius += 0.25 * n;
        }
    },
    FOUR_LEAF(Tier.RARE, "FOUR-LEAF CATNIP", "LUCKY: CHANCE EFFECTS ROLL AGAIN", new String[] {
        "............",
        "...aa..aa...",
        "..aAAa.aAAa.",
        "..aAAaaAAAa.",
        "...aaAAaaa..",
        ".....AA.....",
        "...aaAAaaa..",
        "..aAAaaAAAa.",
        "..aAAa.aAAa.",
        "...aa.A.aa..",
        ".....A......",
        "....A.......",
    }) {
        @Override
        void stats(Stats s, int n) {
            s.luck += n;
        }
    };

    /** Rarity, with the colors Risk of Rain 2 uses: white, green and red. */
    enum Tier {
        COMMON("COMMON", 0xe8e4dc), UNCOMMON("UNCOMMON", 0x6ad45a), RARE("RARE", 0xff5a5a);

        final String title;
        final int color;

        Tier(String title, int color) {
            this.title = title;
            this.color = color;
        }
    }

    final Tier tier;
    final String title, effect;
    final String[] icon;

    Item(Tier tier, String title, String effect, String[] icon) {
        this.tier = tier;
        this.title = title;
        this.effect = effect;
        this.icon = icon;
    }

    // ---------------------------------------------------------------- hooks, all optional

    /** Adds this item's share to the cat's numbers, for n copies. */
    void stats(Stats s, int n) {}

    /** A claw or stomp landed on a creature. */
    void onHit(World w, Enemy target, double damage, int n) {}

    /** A creature died. */
    void onKill(World w, Enemy e, int n) {}

    /** Every step of play. */
    void update(World w, double dt, int n) {}

    /** At the start of each stage. */
    void stage(Run run, int n) {}

    /** Right when the cat picks up a copy. */
    void picked(Run run) {}

    /** The cat would die; true if this item saves it. */
    boolean saves(World w, int n) {
        return false;
    }

    // ---------------------------------------------------------------- picking

    /** A random item of this tier. */
    static Item random(Tier tier, Random random) {
        int count = 0;
        for (Item item : values()) {
            if (item.tier == tier) {
                count++;
            }
        }
        int pick = random.nextInt(count);
        for (Item item : values()) {
            if (item.tier == tier && pick-- == 0) {
                return item;
            }
        }
        throw new IllegalStateException();
    }

    /** Colors of the icons: these letters, then the shared palette in Art. */
    static int color(char c) {
        return switch (c) {
            case 'o' -> 0xff9a3c;
            case 'O' -> 0xb8561c;
            case 'l' -> 0xa8d8ff;
            case 'L' -> 0x3a6ec8;
            case 'e' -> 0xe8e0d0;
            case 'E' -> 0x9a9488;
            case 'h' -> 0xffa8c0;
            case 'v' -> 0x6a3a8a;
            case 'V' -> 0x4a2a6a;
            case 'z' -> 0xfff27a;
            case 'q' -> 0x58d8d0;
            case 'Q' -> 0x1e8a8a;
            case 's' -> 0xd0d8e4;
            case 'S' -> 0x7a8494;
            case 'a' -> 0x9cd85a;
            case 'A' -> 0x3a8a2a;
            case 'i' -> 0x8a5a2a;
            case 'I' -> 0xc89a5a;
            default -> Art.color(c);
        };
    }
}
