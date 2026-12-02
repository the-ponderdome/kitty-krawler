package krawler;

import java.util.HashMap;
import java.util.Map;
import org.teavm.jso.JSBody;
import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.html.HTMLCanvasElement;
import org.teavm.jso.dom.html.HTMLDocument;

/** Off-screen canvases and sprites painted once from the text art. */
final class Painter {
    /** Gives the color of one pixel of a sprite, or -1 for transparent. */
    interface Colors {
        int at(char c, int x, int y);
    }

    static final Colors FIXED = (c, x, y) -> Art.color(c);

    private static final Map<Integer, String> CSS = new HashMap<>();

    /** A color as "#rrggbb", remembered so frames don't build the same strings over and over. */
    static String css(int rgb) {
        String s = CSS.get(rgb);
        if (s == null) {
            String hex = Integer.toHexString(rgb & 0xffffff);
            while (hex.length() < 6) {
                hex = "0" + hex;
            }
            s = "#" + hex;
            CSS.put(rgb, s);
        }
        return s;
    }

    static HTMLCanvasElement canvas(int width, int height) {
        HTMLCanvasElement c = (HTMLCanvasElement) HTMLDocument.current().createElement("canvas");
        c.setWidth(width);
        c.setHeight(height);
        return c;
    }

    static CanvasRenderingContext2D context(HTMLCanvasElement c) {
        CanvasRenderingContext2D g = (CanvasRenderingContext2D) c.getContext("2d");
        keepPixelsSharp(g);
        return g;
    }

    @JSBody(params = "context", script = "context.imageSmoothingEnabled = false;")
    static native void keepPixelsSharp(CanvasRenderingContext2D context);

    static void rect(CanvasRenderingContext2D g, int rgb, double x, double y, double w, double h) {
        g.setFillStyle(css(rgb));
        g.fillRect(x, y, w, h);
    }

    /**
     * A sprite as four canvases: facing right, facing left, and the same two as plain white
     * silhouettes for hit flashes.
     */
    static HTMLCanvasElement[] sprite(String[] rows, Colors colors) {
        return new HTMLCanvasElement[] {
            paint(rows, colors, false, false), paint(rows, colors, true, false),
            paint(rows, colors, false, true), paint(rows, colors, true, true),
        };
    }

    static HTMLCanvasElement paint(String[] rows, Colors colors, boolean mirror, boolean white) {
        int width = 0;
        for (String row : rows) {
            width = Math.max(width, row.length());
        }
        HTMLCanvasElement c = canvas(width, rows.length);
        CanvasRenderingContext2D g = context(c);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                int color = colors.at(rows[y].charAt(x), x, y);
                if (color >= 0) {
                    rect(g, white ? 0xffffff : color, mirror ? width - 1 - x : x, y, 1, 1);
                }
            }
        }
        return c;
    }

    /** A stable pseudo-random number for a position, so painted details never flicker. */
    static int hash(int x, int y, int salt) {
        int h = x * 374761393 + y * 668265263 + salt * 982451653;
        h = (h ^ (h >>> 13)) * 1274126177;
        return (h ^ (h >>> 16)) & 0x7fffffff;
    }

    /** Mixes two colors; t = 0 gives a, 1 gives b. */
    static int mix(int a, int b, double t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private Painter() {}
}
