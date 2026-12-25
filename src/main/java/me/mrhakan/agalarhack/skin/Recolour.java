package me.mrhakan.agalarhack.skin;

/**
 * Turns Minecraft's grey container pictures into what a skin is made of.
 *
 * <p>The pictures are the player's own, out of the game that is running; this mod ships none of them.
 * What is known about them is that a panel is pale grey, a slot darker, and the lines darker still, so
 * greys go through one curve that makes those paper and ink, or glass and gold. Anything with a colour
 * of its own, a flame or an arrow of experience, keeps it.
 *
 * <p>Plain numbers in and out, so it can be tested without a game.
 */
public final class Recolour {
    /** Paper a little green, ink wells for slots, and lines that were drawn by hand. */
    public static final Recolour PAPER = new Recolour(new int[][] { { 0, 10 }, { 85, 16 }, { 139, 40 }, { 172, 112 }, { 198, 184 }, { 255, 224 } },
            1.011, 0.93, 255, 0x64645F, true);
    /** Dark glass that lets a little of the world through, darker slots, and edges with a shine of gold. */
    public static final Recolour GLASS = new Recolour(new int[][] { { 0, 6 }, { 55, 9 }, { 85, 12 }, { 139, 17 }, { 172, 28 }, { 198, 33 }, { 226, 58 }, { 255, 104 } },
            0.95, 0.74, 238, 0x4E4837, false);
    /** One colour of phosphor: the edges of panels and slots turn into lit lines, light and shadow alike, and what is between them into dark glass, the brown fields of some containers too. */
    public static final Recolour PHOSPHOR = new Recolour(new int[][] { { 0, 4 }, { 30, 8 }, { 55, 54 }, { 62, 13 }, { 78, 13 }, { 85, 50 }, { 92, 16 }, { 139, 20 }, { 172, 9 }, { 198, 8 }, { 226, 34 }, { 255, 56 } },
            1.9, 0.92, 240, 0x3A6E38, false);

    /** Pixels between the points the wobble of a line is worked out at. */
    private static final int WAVE = 9;

    /** From a grey to its brightness in the new picture. */
    private final int[][] curve;
    /** How much of the red there is in the green and in the blue. */
    private final double green, blue;
    private final int solid, faint;
    private final boolean byHand;
    /** From a grey to a colour, for a skin whose panels and slots are not of one hue, or null. */
    private int[][] colours;

    private Recolour(int[][] curve, double green, double blue, int solid, int faint, boolean byHand) {
        this.curve = curve; this.green = green; this.blue = blue; this.solid = solid; this.faint = faint; this.byHand = byHand;
    }

    /** @param colours points of a scale, each a grey and the colour that takes its place */
    static Recolour coloured(int[][] colours, int solid, int faint) {
        Recolour paint = new Recolour(new int[0][], 1, 1, solid, faint, false);
        paint.colours = colours;
        return paint;
    }

    public int tone(int argb) {
        int red = argb >> 16 & 255, second = argb >> 8 & 255, third = argb & 255;
        int most = Math.max(red, Math.max(second, third)), least = Math.min(red, Math.min(second, third));
        if (most - least > 28) return argb;
        int alpha = (argb >>> 24) * solid / 255;
        if (colours != null) return alpha << 24 | colour((red + second + third) / 3);
        int grey = curve((red + second + third) / 3);
        return alpha << 24 | grey << 16 | Math.min(255, (int) Math.round(grey * green)) << 8 | (int) Math.round(grey * blue);
    }

    /** What stands in an empty slot, which is about as dark as it used to be itself. */
    public int faint(int argb) { return argb >>> 24 == 0 ? argb : argb & 0xFF000000 | faint; }

    private int colour(int grey) {
        int i = 1;
        while (i < colours.length - 1 && grey > colours[i][0]) i++;
        int[] low = colours[i - 1], high = colours[i];
        int made = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = low[1] >> shift & 255, to = high[1] >> shift & 255;
            made |= from + (to - from) * (grey - low[0]) / (high[0] - low[0]) << shift;
        }
        return made;
    }

    private int curve(int grey) {
        for (int i = 1; i < curve.length; i++) {
            int[] low = curve[i - 1], high = curve[i];
            if (grey <= high[0]) return low[1] + (high[1] - low[1]) * (grey - low[0]) / (high[0] - low[0]);
        }
        return 255;
    }

    /**
     * Redraws a picture {@code scale} times as large. By hand, that is with lines that wander a little,
     * because where a pixel looks for its colour does, and with a grain in what turns out as paper.
     */
    public int[] drawn(int[] pixels, int width, int height, int scale) {
        int wide = width * scale, tall = height * scale;
        int[] out = new int[wide * tall];
        float reach = byHand ? scale * 0.3f : 0;
        for (int y = 0; y < tall; y++) {
            for (int x = 0; x < wide; x++) {
                int fromX = x / scale, fromY = y / scale;
                if (byHand) {
                    fromX = Math.clamp((int) Math.floor((x + 0.5f + reach * wave(x, y, 1)) / scale), 0, width - 1);
                    fromY = Math.clamp((int) Math.floor((y + 0.5f + reach * wave(x, y, 2)) / scale), 0, height - 1);
                }
                int colour = tone(pixels[fromY * width + fromX]);
                if (byHand && colour >>> 24 != 0 && (colour >> 16 & 255) > 150 && (colour >> 16 & 255) - (colour & 255) < 40) colour = grained(colour, x, y);
                out[y * wide + x] = colour;
            }
        }
        return out;
    }

    private static int grained(int colour, int x, int y) {
        int shade = Math.round(6 * wave(x / 5, y / 5, 3)) + (hash(x / 2, y / 2, 4) & 7) - 3;
        int red = Math.clamp((colour >> 16 & 255) + shade, 0, 255), green = Math.clamp((colour >> 8 & 255) + shade, 0, 255), blue = Math.clamp((colour & 255) + shade, 0, 255);
        return colour & 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /** Smooth noise between -1 and 1. */
    private static float wave(int x, int y, int salt) {
        int left = Math.floorDiv(x, WAVE), top = Math.floorDiv(y, WAVE);
        float across = (x - left * WAVE) / (float) WAVE, down = (y - top * WAVE) / (float) WAVE;
        float high = at(left, top, salt) + (at(left + 1, top, salt) - at(left, top, salt)) * across;
        float low = at(left, top + 1, salt) + (at(left + 1, top + 1, salt) - at(left, top + 1, salt)) * across;
        return high + (low - high) * down;
    }

    private static float at(int x, int y, int salt) { return (hash(x, y, salt) & 0xFFFF) / 32767.5f - 1; }

    private static int hash(int x, int y, int salt) {
        int mixed = x * 374761393 + y * 668265263 + salt * 1274126177;
        mixed = (mixed ^ mixed >>> 13) * 1103515245;
        return (mixed ^ mixed >>> 16) & 0x7FFFFFFF;
    }
}
