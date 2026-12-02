package krawler;

/**
 * The cats' coats. Puma is a bobcat: tawny grey-brown with dark spots and bars, tufted ears, a
 * white chin and belly, and a short bobbed tail with a black tip. Claude is a tortoiseshell
 * and white cat: patches of black, orange and brown over white, with a long tail.
 */
final class Coat {
    static final int PUMA_FUR = 0xb48a5a, PUMA_GREY = 0x9c8670, PUMA_SPOT = 0x4e3622;
    static final int TORTIE_BLACK = 0x2b2428, TORTIE_ORANGE = 0xd9802c, TORTIE_BROWN = 0x8a5430;
    static final int WHITE = 0xf3ede4;

    /** The color of one pixel of a cat sprite, or -1 for none. */
    static int color(CatType cat, char c, int x, int y) {
        boolean puma = cat == CatType.PUMA;
        switch (c) {
            case 'O':
            case 'X':
                return puma ? 0x2a1c12 : 0x1a1418;
            case 'W':
                return WHITE;
            case 'E':
                return puma ? 0xd6e05a : 0xf0b83a;
            case 'N':
            case 'I':
                return 0xe08f96;
            case 'U':
                return puma ? 0x1a120c : -1;
            case 'L':
                return puma ? -1 : tortie(x, y);
            case 't':
                return puma ? 0x1a120c : tortie(x, y + 3);
            case 'S':
            case 'F':
                return puma ? bobcat(x, y) : tortieOrWhite(x, y);
            default:
                return -1;
        }
    }

    /** Tawny with a grey cast, dark spots on the body and bars low on the legs. */
    private static int bobcat(int x, int y) {
        if (y >= 10 && x % 2 == 0) {
            return PUMA_SPOT;
        }
        if ((x * 5 + y * 3) % 7 == 0 || (x + y * 2) % 9 == 4 && y > 5) {
            return PUMA_SPOT;
        }
        return (x + y) % 5 == 0 ? PUMA_GREY : PUMA_FUR;
    }

    /** Big patches of black, orange and brown, plus a white blaze and bib. */
    private static int tortieOrWhite(int x, int y) {
        if (x == 12 && y <= 4 || x == 3 && y == 7) {
            return WHITE;
        }
        return tortie(x, y);
    }

    private static int tortie(int x, int y) {
        int patch = Math.floorMod((x / 3) * 7 + (y / 3) * 5 + (x / 3) * (y / 3), 6);
        int color = patch < 3 ? TORTIE_BLACK : patch < 5 ? TORTIE_ORANGE : TORTIE_BROWN;
        // A few flecks of the other colors, as tortoiseshell coats have.
        if ((x * 3 + y * 7) % 11 == 0) {
            color = color == TORTIE_BLACK ? TORTIE_ORANGE : TORTIE_BLACK;
        }
        return color;
    }

    private Coat() {}
}
