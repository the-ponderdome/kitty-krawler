package krawler;

import java.util.HashMap;
import java.util.Map;
import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.html.HTMLCanvasElement;

/**
 * A classic 5 x 7 pixel font covering space through 'Z'. Text is drawn in capitals.
 *
 * <p>Each string is painted once, pixel by pixel, into a little canvas of its own and then
 * copied whole every frame after. Painting text a pixel at a time each frame was most of the
 * game's drawing work: a busy HUD came to about 2,500 rectangles a frame.
 */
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
    private static final String SHADOW = "#0b0a10";

    static {
        for (int i = 0; i < GLYPHS.length; i++) {
            for (int col = 0; col < 5; col++) {
                COLUMNS[i][col] = Integer.parseInt(GLYPHS[i].substring(col * 2, col * 2 + 2), 16);
            }
        }
    }

    /** Painted strings: plain, with a shadow, and tiny outlined digits; each by color, then text. */
    private static final int PLAIN = 0, SHADOWED = 1, TINY = 2;
    @SuppressWarnings("unchecked")
    private static final Map<String, Map<String, HTMLCanvasElement>>[] CACHE = new Map[] {
        new HashMap<>(), new HashMap<>(), new HashMap<>(),
    };
    /** Strings painted since the cache was last emptied; a clock or a counter keeps adding new ones. */
    private static int cached;
    private static final int LIMIT = 600;

    static int width(String text, int scale) {
        return text.isEmpty() ? 0 : (text.length() * 6 - 1) * scale;
    }

    static void draw(CanvasRenderingContext2D g, String text, int x, int y, int scale, String color) {
        blit(g, image(PLAIN, text, color), x, y, scale);
    }

    /** Text with a dark drop shadow, readable over anything. */
    static void shadowed(CanvasRenderingContext2D g, String text, int x, int y, int scale, String color) {
        blit(g, image(SHADOWED, text, color), x, y, scale);
    }

    /** Shadowed text centered on x. */
    static void centered(CanvasRenderingContext2D g, String text, int x, int y, int scale, String color) {
        shadowed(g, text, x - width(text, scale) / 2, y, scale, color);
    }

    private static void blit(CanvasRenderingContext2D g, HTMLCanvasElement image, int x, int y, int scale) {
        if (image == null) {
            return;
        }
        if (scale == 1) {
            g.drawImage(image, x, y);
        } else {
            g.drawImage(image, x, y, image.getWidth() * scale, image.getHeight() * scale);
        }
    }

    /** The string painted at scale 1, or null when there is nothing to draw. */
    private static HTMLCanvasElement image(int kind, String text, String color) {
        if (text.isEmpty()) {
            return null;
        }
        Map<String, HTMLCanvasElement> byText = CACHE[kind].get(color);
        if (byText == null) {
            byText = new HashMap<>();
            CACHE[kind].put(color, byText);
        }
        HTMLCanvasElement image = byText.get(text);
        if (image != null) {
            return image;
        }
        if (++cached > LIMIT) {
            for (Map<String, Map<String, HTMLCanvasElement>> m : CACHE) {
                m.clear();
            }
            cached = 1;
            byText = new HashMap<>();
            CACHE[kind].put(color, byText);
        }
        if (kind == TINY) {
            image = Painter.canvas(tinyWidth(text) + 2, 7);
            paintTiny(Painter.context(image), text, 1, 1, color);
        } else {
            int pad = kind == SHADOWED ? 1 : 0;
            image = Painter.canvas(width(text, 1) + pad, 7 + pad);
            CanvasRenderingContext2D c = Painter.context(image);
            if (kind == SHADOWED) {
                paint(c, text, 1, 1, SHADOW);
            }
            paint(c, text, 0, 0, color);
        }
        byText.put(text, image);
        return image;
    }

    private static void paint(CanvasRenderingContext2D g, String text, int x, int y, String color) {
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
                        g.fillRect(x + i * 6 + col, y + row, 1, 1);
                    }
                }
            }
        }
    }

    // 3 x 5 digits for item counts: rows top to bottom, three bits each, left bit first.
    private static final int[] TINY_DIGITS = {
        075557, 026227, 071747, 071717, 055711, 074717, 074757, 071122, 075757, 075717,
    };

    static int tinyWidth(String digits) {
        return digits.isEmpty() ? 0 : digits.length() * 4 - 1;
    }

    /** Little digits with a dark outline, readable over an icon. */
    static void tiny(CanvasRenderingContext2D g, String digits, int x, int y, String color) {
        blit(g, image(TINY, digits, color), x - 1, y - 1, 1);
    }

    private static void paintTiny(CanvasRenderingContext2D g, String digits, int x, int y, String color) {
        for (int pass = 0; pass < 2; pass++) {
            g.setFillStyle(pass == 0 ? SHADOW : color);
            for (int i = 0; i < digits.length(); i++) {
                int d = digits.charAt(i) - '0';
                if (d < 0 || d > 9) {
                    continue;
                }
                for (int row = 0; row < 5; row++) {
                    int bits = (TINY_DIGITS[d] >> (3 * (4 - row))) & 7;
                    for (int col = 0; col < 3; col++) {
                        if ((bits & (4 >> col)) != 0) {
                            int px = x + i * 4 + col, py = y + row;
                            if (pass == 0) {
                                g.fillRect(px - 1, py - 1, 3, 3);
                            } else {
                                g.fillRect(px, py, 1, 1);
                            }
                        }
                    }
                }
            }
        }
    }

    private PixelFont() {}
}
