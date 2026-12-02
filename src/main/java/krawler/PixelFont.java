package krawler;

import org.teavm.jso.canvas.CanvasRenderingContext2D;

/** A classic 5 x 7 pixel font covering space through 'Z'. Text is drawn in capitals. */
final class PixelFont {
    // Five columns per character, two hex digits per column, lowest bit at the top.
    private static final String[] GLYPHS = {
        "0000000000", "00005F0000", "0007000700", "147F147F14", "242A7F2A12", "2313086462",
        "3649552250", "0005030000", "001C224100", "0041221C00", "082A1C2A08", "08083E0808",
        "0050300000", "0808080808", "0060600000", "2010080402", "3E5149453E", "00427F4000",
        "4261514946", "2141454B31", "1814127F10", "2745454539", "3C4A494930", "0171090503",
        "3649494936", "064949291E", "0036360000", "0056360000", "0008142241", "1414141414",
        "4122140800", "0201510906", "324979413E", "7E1111117E", "7F49494936", "3E41414122",
        "7F4141221C", "7F49494941", "7F09090101", "3E41415132", "7F0808087F", "00417F4100",
        "2040413F01", "7F08142241", "7F40404040", "7F0204027F", "7F0408107F", "3E4141413E",
        "7F09090906", "3E4151215E", "7F09192946", "4649494931", "01017F0101", "3F4040403F",
        "1F2040201F", "7F2018207F", "6314081463", "0304780403", "6151494543",
    };
    private static final int[][] COLUMNS = new int[GLYPHS.length][5];

    static {
        for (int i = 0; i < GLYPHS.length; i++) {
            for (int col = 0; col < 5; col++) {
                COLUMNS[i][col] = Integer.parseInt(GLYPHS[i].substring(col * 2, col * 2 + 2), 16);
            }
        }
    }

    static int width(String text, int scale) {
        return text.isEmpty() ? 0 : (text.length() * 6 - 1) * scale;
    }

    static void draw(CanvasRenderingContext2D g, String text, int x, int y, int scale, String color) {
        g.setFillStyle(color);
        String upper = text.toUpperCase();
        for (int i = 0; i < upper.length(); i++) {
            int index = upper.charAt(i) - ' ';
            if (index < 0 || index >= COLUMNS.length) {
                continue;
            }
            for (int col = 0; col < 5; col++) {
                int bits = COLUMNS[index][col];
                for (int row = 0; row < 7; row++) {
                    if ((bits & (1 << row)) != 0) {
                        g.fillRect(x + (i * 6 + col) * scale, y + row * scale, scale, scale);
                    }
                }
            }
        }
    }

    /** Text with a dark drop shadow, readable over anything. */
    static void shadowed(CanvasRenderingContext2D g, String text, int x, int y, int scale, String color) {
        draw(g, text, x + scale, y + scale, scale, "#0b0a10");
        draw(g, text, x, y, scale, color);
    }

    /** Shadowed text centered on x. */
    static void centered(CanvasRenderingContext2D g, String text, int x, int y, int scale, String color) {
        shadowed(g, text, x - width(text, scale) / 2, y, scale, color);
    }

    private PixelFont() {}
}
