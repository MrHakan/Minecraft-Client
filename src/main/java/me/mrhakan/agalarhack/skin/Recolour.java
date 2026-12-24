package me.mrhakan.agalarhack.skin;

/**
 * Turns Minecraft's grey container pictures into paper and ink.
 *
 * <p>The pictures are the player's own, out of the game that is running; this mod ships none of them.
 * What is known about them is that a panel is pale grey, a slot darker, and the lines darker still, so
 * greys go through one curve that makes those paper, ink wells and ink. Anything with a colour of its
 * own, a flame or an arrow of experience, keeps it.
 *
 * <p>Plain numbers in and out, so it can be tested without a game.
 */
public final class Recolour {
    /** From a grey to its brightness in the new picture: ink, ink, a slot, ..., paper, its lit edge. */
    private static final int[][] CURVE = { { 0, 10 }, { 85, 16 }, { 139, 40 }, { 172, 112 }, { 198, 184 }, { 255, 224 } };
    /** Pixels between the points the wobble of a line is worked out at. */
    private static final int WAVE = 9;

    private Recolour() { }

    public static int tone(int argb) {
        int red = argb >> 16 & 255, green = argb >> 8 & 255, blue = argb & 255;
        int most = Math.max(red, Math.max(green, blue)), least = Math.min(red, Math.min(green, blue));
        if (most - least > 28) return argb;
        int grey = curve((red + green + blue) / 3);
        // Paper is a little green, and less so the closer it gets to ink.
        int warm = grey * 13 / 184;
        return argb & 0xFF000000 | grey << 16 | Math.min(255, grey + 2 * grey / 184) << 8 | Math.max(0, grey - warm);
    }

    /** What stands in an empty slot, which is ink now, so it has to be paler than that. */
    public static int faint(int argb) { return argb >>> 24 == 0 ? argb : argb & 0xFF000000 | 0x64645F; }

    private static int curve(int grey) {
        for (int i = 1; i < CURVE.length; i++) {
            int[] low = CURVE[i - 1], high = CURVE[i];
            if (grey <= high[0]) return low[1] + (high[1] - low[1]) * (grey - low[0]) / (high[0] - low[0]);
        }
        return 255;
    }

    /**
     * Redraws a picture {@code scale} times as large with lines that were drawn by hand: where a pixel
     * looks for its colour wanders a little, and what turns out as paper gets a grain.
     */
    public static int[] drawn(int[] pixels, int width, int height, int scale) {
        int wide = width * scale, tall = height * scale;
        int[] out = new int[wide * tall];
        float reach = scale * 0.3f;
        for (int y = 0; y < tall; y++) {
            for (int x = 0; x < wide; x++) {
                int fromX = Math.clamp((int) Math.floor((x + 0.5f + reach * wave(x, y, 1)) / scale), 0, width - 1);
                int fromY = Math.clamp((int) Math.floor((y + 0.5f + reach * wave(x, y, 2)) / scale), 0, height - 1);
                int colour = tone(pixels[fromY * width + fromX]);
                if (colour >>> 24 != 0 && (colour >> 16 & 255) > 150 && (colour >> 16 & 255) - (colour & 255) < 40) colour = grained(colour, x, y);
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
