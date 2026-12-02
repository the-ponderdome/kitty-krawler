package krawler;

/**
 * All the pixel art, typed out as text: one character per pixel, '.' for transparent. Each
 * sprite faces right; the renderer mirrors it for facing left.
 */
final class Art {
    // ---------------------------------------------------------------- the cats
    // O outline, F fur (patterned per cat), W white, E eye, N nose, I inner ear,
    // U ear tuft (Puma only), S tail base, t tail tip, L long tail (Claude only), X shut eye.

    static final String[] CAT_STAND = {
        "..........U...U.",
        ".L.......OIO.OIO",
        ".L.......OFFFFFO",
        ".L......OFFEFFEO",
        ".t......OFFFWNWO",
        "..SOOOOOOFFWWWO.",
        "..OFFFFFFFFFWO..",
        "..OFFFFFFFFFWO..",
        "..OFFWWWWWWFFO..",
        "..OFFOOOOOOFFO..",
        "..OFO......OFO..",
        "..OWO......OWO..",
    };

    static final String[] CAT_WALK_A = {
        "..........U...U.",
        ".L.......OIO.OIO",
        ".L.......OFFFFFO",
        ".L......OFFEFFEO",
        ".t......OFFFWNWO",
        "..SOOOOOOFFWWWO.",
        "..OFFFFFFFFFWO..",
        "..OFFFFFFFFFWO..",
        "..OFFWWWWWWFFO..",
        ".OFFOOOOOOOOFFO.",
        "OFO..........OFO",
        "OWO..........OWO",
    };

    static final String[] CAT_WALK_B = {
        "................",
        "..........U...U.",
        ".L.......OIO.OIO",
        ".L.......OFFFFFO",
        ".L......OFFEFFEO",
        ".t......OFFFWNWO",
        "..SOOOOOOFFWWWO.",
        "..OFFFFFFFFFWO..",
        "..OFFWWWWWWFFO..",
        "..OOFFOOOOFFOO..",
        "...OFO....OFO...",
        "...OWO....OWO...",
    };

    static final String[] CAT_JUMP = {
        "..........U...U.",
        "L........OIO.OIO",
        ".L.......OFFFFFO",
        ".t......OFFEFFEO",
        "..S.....OFFFWNWO",
        "..OOOOOOOFFWWWO.",
        ".OFFFFFFFFFFWOO.",
        ".OFFFFFFFFFFFWWO",
        "OFFWWWWWWWWFFOO.",
        "OWOOOOOOOOOOO...",
        "OO..............",
        "................",
    };

    static final String[] CAT_CROUCH = {
        "................",
        "................",
        "................",
        "..........U...U.",
        "L........OIO.OIO",
        ".L.......OFFFFFO",
        ".t......OFFEFFEO",
        "..SOOOOOOFFFWNWO",
        "..OFFFFFFFFWWWO.",
        "..OFFFWWWWWWWO..",
        "..OFFOOOOOOFFO..",
        "..OWO......OWO..",
    };

    static final String[] CAT_CLIMB = {
        ".....U....U.....",
        "....OIO..OIO....",
        "...WOFFFFFFO....",
        "...OOFFFFFFO....",
        "....OFFFFFFOW...",
        "....OFFFFFFOO...",
        "....OFFFFFFO....",
        "....OFFFFFFO....",
        "....OFFFFFFO....",
        "....OFFSSFFO....",
        "...OWO.t..OWO...",
        "...OO..L...OO...",
    };

    static final String[] CAT_HANG = {
        "....OWO..OWO....",
        "....OFO..OFO....",
        "....OFU..UFO....",
        "....OIOOOOIO....",
        "....OFFFFFFO....",
        "....OFFFFFFO....",
        "....OFFFFFFO....",
        "....OFFFFFFO....",
        "....OFFFFFFO....",
        "....OFFSSFFO....",
        "....OO.t..OO....",
        ".......L........",
    };

    static final String[] CAT_LIE = {
        "................",
        "................",
        "................",
        "................",
        "...OWO...OWO....",
        "...OFO...OFO....",
        "..OOFFOOOFFOOIO.",
        ".SOFFFFFFFFFOFFO",
        "tLOWWWWWWWWFFXFO",
        "..OFFFFFFFFFFFNO",
        "...OOOOOOOOOOOO.",
        "................",
    };

    // ---------------------------------------------------------------- creatures

    static final String[] MOUSE_A = {
        "......GG...",
        ".....GpG...",
        "..GGGGGGGG.",
        ".GGGGGGGKGG",
        "pGGGGGGGGGp",
        "p.GGGGGGGG.",
        "...g....g..",
    };

    static final String[] MOUSE_B = {
        "......GG...",
        ".....GpG...",
        "..GGGGGGGG.",
        ".GGGGGGGKGG",
        ".GGGGGGGGGp",
        "ppGGGGGGGG.",
        "....g..g...",
    };

    static final String[] SNAKE_A = {
        "..........nnn...",
        ".........nNNNn..",
        ".........nNKNNR.",
        "..........nNNn..",
        "...........nNn..",
        "..nnnn....nNNn..",
        ".nNNNNnnnnNNn...",
        "nNYYYNNNNNNYn...",
        ".nnnnnnnnnnnn...",
    };

    static final String[] SNAKE_B = {
        "................",
        "..........nnn...",
        ".........nNNNn..",
        ".........nNKNNn.",
        "..........nNNn..",
        "...nnn....nNNn..",
        "..nNNNnnnnNNn...",
        ".nNYYNNNNNNYn...",
        "nnnnnnnnnnnnn...",
    };

    static final String[] BAT_A = {
        "P..........P",
        "PP..p..p..PP",
        "PPP.pppp.PPP",
        "PPPPpRpRpPPP",
        ".PPPppppPPP.",
        "..P.pppp.P..",
        "....p..p....",
        "............",
    };

    static final String[] BAT_B = {
        "............",
        "....p..p....",
        "....pppp....",
        "...pRpRpp...",
        ".PPPppppPPP.",
        "PPPPppppPPPP",
        "PP..p..p..PP",
        "P..........P",
    };

    static final String[] BAT_SLEEP = {
        "....p..p....",
        "...PpppppP..",
        "...PPppPPP..",
        "...PPppPPP..",
        "...PPppPPP..",
        "....PppPP...",
        ".....pp.....",
        "............",
    };

    static final String[] SPIDER_A = {
        "..........",
        "k..KKKK..k",
        ".k.KKKK.k.",
        "kkKKKKKKkk",
        "..KRKKRK..",
        ".k.KKKK.k.",
        "k..k..k..k",
        "..........",
    };

    static final String[] SPIDER_B = {
        "..........",
        "...KKKK...",
        "kk.KKKK.kk",
        "..KKKKKK..",
        "kkKRKKRKkk",
        "...KKKK...",
        ".kk.kk.kk.",
        "k........k",
    };

    static final String[] FROG_SIT = {
        "............",
        "........uu..",
        ".......uWKu.",
        "....uuuUUUUu",
        "..uuUUUUUUUu",
        ".uUUUUUUYYYu",
        "uUUUUUUYYYu.",
        "uUUuuUUUUu..",
        ".uu..uUuuUu.",
    };

    static final String[] FROG_JUMP = {
        "........uu..",
        ".......uWKu.",
        "....uuuUUUUu",
        "..uuUUUUUUUu",
        ".uUUUUUUYYYu",
        "uUUUUUUYYYu.",
        "uuUUuuUUuu..",
        "uu...uu.uu..",
        "u.....u..u..",
    };

    // ---------------------------------------------------------------- things

    static final String[] GOLD = {
        "..YY..",
        ".YWYY.",
        "YYYYyY",
        "yYYYYy",
        ".yyyy.",
    };

    static final String[] BIG_GOLD = {
        "...YY...",
        "..YWYY..",
        ".YWYYYy.",
        "YYYYYYYy",
        "yYYYyYYy",
        "YYWYYYYY",
        "yYYYYYyy",
        ".yyyyyy.",
    };

    static final String[] GEM = {
        "..CCCC..",
        ".CWCCCC.",
        "CWCCCCcC",
        "cCCCCCCc",
        ".cCCCCc.",
        "..cCCc..",
        "...cc...",
        "........",
    };

    static final String[] POT = {
        "...dddddd...",
        "....dTTd....",
        "...dDDDDd...",
        "..dDTDDDDd..",
        ".dDTDDDDDDd.",
        ".dDTDDDDDDd.",
        ".dDDDDDDDDd.",
        ".dDDddddDDd.",
        ".dDDDDDDDDd.",
        "..dDDDDDDd..",
        "...dDDDDd...",
        "....dddd....",
    };

    static final String[] CRATE = {
        "bbbbbbbbbbbb",
        "bBBBBBBBBBBb",
        "bBbBBBBBBbBb",
        "bBBbBBBBbBBb",
        "bBBBbBBbBBBb",
        "bBBBBbbBBBBb",
        "bBBBBbbBBBBb",
        "bBBBbBBbBBBb",
        "bBBbBBBBbBBb",
        "bBbBBBBBBbBb",
        "bBBBBBBBBBBb",
        "bbbbbbbbbbbb",
    };

    static final String[] YARN = {
        "..MMMM..",
        ".MmMMmM.",
        "MMMmmMMM",
        "MmMMMMmM",
        "MMmMMmMM",
        "MMMmmMMM",
        ".MmMMmM.",
        "..MMMM..",
    };

    static final String[] YARN_BAG = {
        "...MM...",
        "..MmmM..",
        "..MMMM..",
        "MM.MM.MM",
        "MmMMmMmM",
        "MMMmMMMM",
        "MmMMmMmM",
        ".MM..MM.",
    };

    static final String[] ROPE_PILE = {
        "..TTTT..",
        ".TttttT.",
        "TtTTTTtT",
        "TtT..TtT",
        "TtTTTTtT",
        ".TttttT.",
        "..TTTTt.",
        "......tt",
    };

    static final String[] ARROW = {
        "t.......G.",
        "tTTTTTTTGG",
        "t.......G.",
    };

    static final String[] ROCK = {
        "..gggggggg..",
        ".gGGGGGGGGg.",
        "gGwwGGGGGGGg",
        "gGwGGGGgGGGg",
        "gGGGGGGGGGgg",
        ".gGGGgGGGGg.",
        ".gGGGGGGGg..",
        "..gGGGGGg...",
        "...gGGGg....",
        "....ggg.....",
    };

    static final String[] SKULL = {
        ".WWWWW.",
        "WWWWWWW",
        "WKKWKKW",
        "WKKWKKW",
        "WWWKWWW",
        ".WWWWW.",
        ".W.W.W.",
    };

    static final String[] COIN = {
        ".yYYy.",
        "yYWYYy",
        "YWYYYY",
        "YYYYYY",
        "yYYYyy",
        ".yyyy.",
    };

    static final String[] TORCH = {
        "..y.",
        ".yYy",
        ".YWY",
        "..b.",
        "..b.",
        "..b.",
        "bbbb",
    };

    // ---------------------------------------------------------------- chests and the lucky cat

    static final String[] CHEST = {
        "..bbbbbbbbbb..",
        ".bBBBBBBBBBBb.",
        "bBTBBBBBBBBBBb",
        "bbbbbbYYbbbbbb",
        "bBBBBbyybBBBBb",
        "bBBBBBbbBBBBBb",
        "bBBBBBBBBBBBBb",
        "bBTBBBBBBBBBBb",
        "bBBBBBBBBBBBBb",
        "bbbbbbbbbbbbbb",
    };

    static final String[] CHEST_OPEN = {
        "..bbbbbbbbbb..",
        ".bBBBBBBBBBBb.",
        ".bbbbbbbbbbbb.",
        "bKKKKKKKKKKKKb",
        "bBBBBBBBBBBBBb",
        "bBBBBBBBBBBBBb",
        "bBBBBBBBBBBBBb",
        "bBTBBBBBBBBBBb",
        "bBBBBBBBBBBBBb",
        "bbbbbbbbbbbbbb",
    };

    static final String[] BIG_CHEST = {
        "...bbbbbbbbbbbb...",
        "..bBBBBBBBBBBBBb..",
        ".bBBGBBBBBBBBGBBb.",
        "bBTBGBBBBBBBBGBBBb",
        "bbbbgbbbYYbbbgbbbb",
        "bBBBGBBbyybBBGBBBb",
        "bBBBGBBBbbBBBGBBBb",
        "bBBBGBBBBBBBBGBBBb",
        "bBTBGBBBBBBBBGBBBb",
        "bBBBGBBBBBBBBGBBBb",
        "bBBBGBBBBBBBBGBBBb",
        "bBBBgBBBBBBBBgBBBb",
        "bbbbbbbbbbbbbbbbbb",
    };

    static final String[] BIG_CHEST_OPEN = {
        "...bbbbbbbbbbbb...",
        "..bBBBBBBBBBBBBb..",
        ".bBBGBBBBBBBBGBBb.",
        ".bbbgbbbbbbbbgbbb.",
        "bKKKKKKKKKKKKKKKKb",
        "bBBBGBBBBBBBBGBBBb",
        "bBBBGBBBBBBBBGBBBb",
        "bBBBGBBBBBBBBGBBBb",
        "bBTBGBBBBBBBBGBBBb",
        "bBBBGBBBBBBBBGBBBb",
        "bBBBGBBBBBBBBGBBBb",
        "bBBBgBBBBBBBBgBBBb",
        "bbbbbbbbbbbbbbbbbb",
    };

    static final String[] GOLD_CHEST = {
        "..yyyyyyyyyyyy..",
        ".yYYYYYYYYYYYYy.",
        "yYWYYYYYYYYYYYYy",
        "yyyyyyyRRyyyyyyy",
        "yYYYYYyrryYYYYYy",
        "yYYYYYYyyYYYYYYy",
        "yYYYYYYYYYYYYYYy",
        "yYWYYYYYYYYYYYYy",
        "yYYYYYYYYYYYYYYy",
        "yYYYYYYYYYYYYYYy",
        "yYYYYYYYYYYYYYYy",
        "yyyyyyyyyyyyyyyy",
    };

    static final String[] GOLD_CHEST_OPEN = {
        "..yyyyyyyyyyyy..",
        ".yYYYYYYYYYYYYy.",
        ".yyyyyyyyyyyyyy.",
        "yKKKKKKKKKKKKKKy",
        "yYYYYYYYYYYYYYYy",
        "yYYYYYYYYYYYYYYy",
        "yYYYYYYYYYYYYYYy",
        "yYWYYYYYYYYYYYYy",
        "yYYYYYYYYYYYYYYy",
        "yYYYYYYYYYYYYYYy",
        "yYYYYYYYYYYYYYYy",
        "yyyyyyyyyyyyyyyy",
    };

    /** A beckoning lucky cat on a little stand. */
    static final String[] LUCKY_CAT = {
        ".........WW.",
        "........WWWW",
        "..W...W.WWWW",
        ".WpW.WpW.WW.",
        ".WWWWWWW.W..",
        ".WKWWWKWWW..",
        ".WWWpWWWW...",
        ".WWWWWWWW...",
        "..RRRRRR....",
        "..WWYYWWW...",
        ".WWWYyWWWW..",
        ".WWWWWWWWW..",
        ".WWWWWWWWW..",
        "..WWWWWWW...",
        "tttttttttttt",
        "tTTTTTTTTTTt",
    };

    // ---------------------------------------------------------------- the big dog, drawn at double size

    static final String[] DOG_A = {
        "...........bb....",
        "...........bBBBB.",
        "t..........bBKBBB",
        ".t.........bBBBBK",
        "..tBBBBBBBBRBBBB.",
        "..BBBBBBBBBRYBB..",
        "..BBBBBBBBBBBBB..",
        "..BBBBBBBBBBBBB..",
        "..BBBTTTTTTTBBB..",
        "...BB.....BB.....",
        "...bb.....bb.....",
    };

    static final String[] DOG_B = {
        "...........bb....",
        "...........bBBBB.",
        "t..........bBKBBB",
        ".t.........bBBBBK",
        "..tBBBBBBBBRBBBB.",
        "..BBBBBBBBBRYBB..",
        "..BBBBBBBBBBBBB..",
        "..BBBBBBBBBBBBB..",
        "..BBBTTTTTTTBBB..",
        "..BB.......BB....",
        "..bb.......bb....",
    };

    /** Mouth open: barking. */
    static final String[] DOG_BARK = {
        "...........bb....",
        "...........bBBBB.",
        "t..........bBKBBB",
        ".t.........bBBBBK",
        "..tBBBBBBBBRBBK..",
        "..BBBBBBBBBRYBBRR",
        "..BBBBBBBBBBBBB..",
        "..BBBBBBBBBBBBB..",
        "..BBBTTTTTTTBBB..",
        "...BB.....BB.....",
        "...bb.....bb.....",
    };

    /** The fixed colors used by everything but the cats and the cave itself. */
    static int color(char c) {
        return switch (c) {
            case 'G' -> 0x8c8c96;
            case 'g' -> 0x4a4a54;
            case 'w' -> 0xc8c8d0;
            case 'p' -> 0xe89aa8;
            case 'K' -> 0x141018;
            case 'k' -> 0x3a3440;
            case 'R' -> 0xe8394a;
            case 'r' -> 0x9a1e30;
            case 'N' -> 0x5cae46;
            case 'n' -> 0x2c5a26;
            case 'Y' -> 0xffd24a;
            case 'y' -> 0xb88a1e;
            case 'W' -> 0xffffff;
            case 'P' -> 0x7a4ea8;
            case 'D' -> 0xb8683c;
            case 'd' -> 0x6e3420;
            case 'T' -> 0xd8b47a;
            case 't' -> 0x8a6a3e;
            case 'B' -> 0xa8743e;
            case 'b' -> 0x5e3a1c;
            case 'M' -> 0xf06a9a;
            case 'm' -> 0xa83462;
            case 'U' -> 0x3a9ae8;
            case 'u' -> 0x14305e;
            case 'C' -> 0x44d878;
            case 'c' -> 0x1e7a44;
            default -> -1;
        };
    }

    private Art() {}
}
