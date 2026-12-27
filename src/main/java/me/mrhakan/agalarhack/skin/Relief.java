package me.mrhakan.agalarhack.skin;

/**
 * Redraws a small picture of a surface several times as large, as a painter would who had seen the real thing: edges
 * that run on instead of going in steps, light from the upper left on whatever stands out, and the grain of the stuff.
 *
 * <p>What goes in is the player's own picture, out of the game that is running. Plain numbers in and out, so it can be
 * tested and looked at without a game. Everything that is added repeats with the picture, so that blocks still join.
 */
final class Relief {
    /** What a surface is made of, as far as its grain goes. */
    enum Grain { SMOOTH, STONE, EARTH, WOOD, BOARDS, LEAF, PLANT, METAL, GEM, CLOTH, HIDE }

    /**
     * How to redraw a picture.
     *
     * @param scale how many times as large, 1, 2 or 4
     * @param depth how much the light makes of what stands out, about 0 to 1
     * @param rough how much grain there is, about 0 to 1
     * @param tiles whether the picture goes on at its own other side
     */
    record Cut(Grain grain, int scale, float depth, float rough, boolean tiles) { }

    /** How different two colours may be, in all, to belong to the same shape. */
    private static final int ALIKE = 30;

    private Relief() { }

    /** One frame of {@code width} by {@code height}. @param seed whatever makes this picture's grain its own */
    static int[] redraw(int[] pixels, int width, int height, Cut cut, int seed) {
        int[] drawn = pixels;
        int w = width, h = height;
        for (int scale = cut.scale(); scale > 1; scale /= 2, w *= 2, h *= 2) drawn = twice(drawn, w, h, cut.tiles());
        if (cut.scale() > 2) drawn = softened(drawn, w, h, cut.tiles());
        if (cut.scale() > 2 && cut.grain() == Grain.LEAF) drawn = ragged(drawn, w, h, seed);
        float[] grain = new float[drawn.length];
        if (cut.grain() != Grain.SMOOTH) for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (drawn[y * w + x] >>> 24 != 0) grain[y * w + x] = cut.rough() * grain(cut.grain(), x, y, w, h, seed);
        return lit(drawn, heights(drawn, w, h, cut, grain), grain, w, h, cut);
    }

    /** Twice as large, with corners cut where the colours on both sides of one agree. */
    private static int[] twice(int[] from, int w, int h, boolean tiles) {
        int[] to = new int[w * h * 4];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int here = from[y * w + x], up = at(from, w, h, x, y - 1, tiles), down = at(from, w, h, x, y + 1, tiles), left = at(from, w, h, x - 1, y, tiles), right = at(from, w, h, x + 1, y, tiles);
            boolean upLeft = alike(up, left), upRight = alike(up, right), downLeft = alike(down, left), downRight = alike(down, right);
            int at = y * 2 * w * 2 + x * 2;
            to[at] = upLeft && !upRight && !downLeft ? up : here;
            to[at + 1] = upRight && !upLeft && !downRight ? right : here;
            to[at + w * 2] = downLeft && !downRight && !upLeft ? left : here;
            to[at + w * 2 + 1] = downRight && !downLeft && !upRight ? down : here;
        }
        return to;
    }

    private static boolean alike(int one, int other) {
        if (one == other) return true;
        if ((one >>> 24 < 128) != (other >>> 24 < 128)) return false;
        if (one >>> 24 < 128) return true;
        return Math.abs((one >> 16 & 255) - (other >> 16 & 255)) + Math.abs((one >> 8 & 255) - (other >> 8 & 255)) + Math.abs((one & 255) - (other & 255)) <= ALIKE;
    }

    /** Colours run into each other a little; what is see-through and what is not stays as sharp as it was. */
    private static int[] softened(int[] from, int w, int h, boolean tiles) {
        int[] to = new int[from.length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int here = from[y * w + x];
            if (here >>> 24 == 0) continue;
            int red = 0, green = 0, blue = 0, all = 0;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int near = at(from, w, h, x + dx, y + dy, tiles), weight = dx == 0 && dy == 0 ? 4 : dx == 0 || dy == 0 ? 2 : 1;
                if (near >>> 24 == 0) continue;
                red += (near >> 16 & 255) * weight; green += (near >> 8 & 255) * weight; blue += (near & 255) * weight; all += weight;
            }
            to[y * w + x] = here & 0xFF000000 | red / all << 16 | green / all << 8 | blue / all;
        }
        return to;
    }

    /** Single leaves at the edges of what is see-through, where there were large round shapes. */
    private static int[] ragged(int[] from, int w, int h, int seed) {
        int[] to = new int[from.length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int red = 0, green = 0, blue = 0, there = 0;
            for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
                int near = at(from, w, h, x + dx, y + dy, true);
                if (near >>> 24 < 128) continue;
                red += near >> 16 & 255; green += near >> 8 & 255; blue += near & 255; there++;
            }
            float bite = 0.55f * noise(x, y, w, h, 4, seed + 20) + 0.6f * noise(x, y, w, h, 2, seed + 21);
            if (there == 0 || there / 25f + bite * 0.42f < 0.5f) continue;
            int here = from[y * w + x];
            to[y * w + x] = here >>> 24 >= 128 ? here : 0xFF000000 | red / there << 16 | green / there << 8 | blue / there;
        }
        return to;
    }

    /** How far every point stands out, from how bright it is and from what the stuff is like. */
    private static float[] heights(int[] pixels, int w, int h, Cut cut, float[] grain) {
        float[] high = new float[pixels.length];
        for (int i = 0; i < pixels.length; i++) high[i] = pixels[i] >>> 24 == 0 ? 0 : bright(pixels[i]);
        // Twice round with a small brush: what the light plays on are shapes, not single points.
        for (int turn = 0; turn < 2 && cut.scale() > 1; turn++) high = blurred(high, w, h, cut.tiles());
        for (int i = 0; i < high.length; i++) high[i] += grain[i] * 0.11f;
        return high;
    }

    private static float bright(int argb) { return ((argb >> 16 & 255) * 0.3f + (argb >> 8 & 255) * 0.59f + (argb & 255) * 0.11f) / 255; }

    private static float[] blurred(float[] from, int w, int h, boolean tiles) {
        float[] to = new float[from.length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            float sum = 0;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) sum += from[place(y + dy, h, tiles) * w + place(x + dx, w, tiles)] * (dx == 0 && dy == 0 ? 4 : dx == 0 || dy == 0 ? 2 : 1);
            to[y * w + x] = sum / 16;
        }
        return to;
    }

    /** The grain of the stuff at a point, about -1 to 1. */
    private static float grain(Grain grain, int x, int y, int w, int h, int seed) {
        return switch (grain) {
            case SMOOTH -> 0;
            case STONE -> 0.55f * noise(x, y, w, h, 16, seed) + 0.5f * noise(x, y, w, h, 6, seed + 1) + 0.3f * noise(x, y, w, h, 2, seed + 2) - 1.4f * crack(x, y, w, h, seed);
            case EARTH -> 0.5f * noise(x, y, w, h, 8, seed) + 0.8f * pebble(x, y, w, h, seed);
            case BOARDS -> 0.8f * noise(x, y * 4, w, h * 4, 12, seed) + 0.3f * noise(x, y, w, h, 3, seed + 1);
            case WOOD -> 0.9f * noise(x * 4, y, w * 4, h, 10, seed) + 0.35f * noise(x, y, w, h, 3, seed + 1);
            case LEAF -> 0.6f * noise(x, y, w, h, 6, seed) + 0.7f * noise(x, y, w, h, 3, seed + 1) + 0.4f * noise(x, y, w, h, 2, seed + 2);
            case PLANT -> 0.4f * noise(x * 3, y, w * 3, h, 6, seed);
            case METAL -> 0.3f * noise(x, y * 5, w, h * 5, 12, seed) + 0.25f * noise(x, y, w, h, 14, seed + 1);
            case GEM -> 0.9f * facet(x, y, w, h, seed);
            case CLOTH -> 0.5f * ((x + y & 3) < 2 ? 1 : -1) * ((x - y & 3) < 2 ? 1 : -1) + 0.4f * noise(x, y, w, h, 9, seed);
            case HIDE -> 0.55f * noise(x, y, w, h, 4, seed) + 0.35f * noise(x, y, w, h, 2, seed + 1);
        };
    }

    private static int[] lit(int[] pixels, float[] high, float[] grain, int w, int h, Cut cut) {
        int[] to = new int[pixels.length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int here = pixels[y * w + x];
            if (here >>> 24 == 0) continue;
            float self = high[y * w + x];
            // Next to nothing at all there is no slope, or every edge of a leaf would shine.
            float left = solid(pixels, w, h, x - 1, y, cut.tiles()) ? high[y * w + place(x - 1, w, cut.tiles())] : self, right = solid(pixels, w, h, x + 1, y, cut.tiles()) ? high[y * w + place(x + 1, w, cut.tiles())] : self;
            float up = solid(pixels, w, h, x, y - 1, cut.tiles()) ? high[place(y - 1, h, cut.tiles()) * w + x] : self, down = solid(pixels, w, h, x, y + 1, cut.tiles()) ? high[place(y + 1, h, cut.tiles()) * w + x] : self;
            float slope = (right - left) * 0.6f + (down - up) * 0.8f;
            float light = 1 + Math.clamp(slope * 5.5f * cut.depth(), -0.38f, 0.42f) + 0.08f * grain[y * w + x];
            to[y * w + x] = here & 0xFF000000 | channel(here >> 16 & 255, light) << 16 | channel(here >> 8 & 255, light) << 8 | channel(here & 255, light);
        }
        return to;
    }

    private static int channel(int value, float light) { return Math.clamp(Math.round(value * light + (light > 1 ? (light - 1) * 14 : 0)), 0, 255); }

    private static boolean solid(int[] pixels, int w, int h, int x, int y, boolean tiles) { return pixels[place(y, h, tiles) * w + place(x, w, tiles)] >>> 24 != 0; }

    private static int at(int[] pixels, int w, int h, int x, int y, boolean tiles) { return pixels[place(y, h, tiles) * w + place(x, w, tiles)]; }

    private static int place(int x, int size, boolean tiles) { return tiles ? Math.floorMod(x, size) : Math.clamp(x, 0, size - 1); }

    // ---------------------------------------------------------------- what repeats with the picture

    /** Smooth noise between -1 and 1 in cells of about this size. As many of them as fit, so that it repeats. */
    private static float noise(int x, int y, int w, int h, int cell, int seed) {
        int across = Math.max(1, Math.round(w / (float) cell)), down = Math.max(1, Math.round(h / (float) cell));
        float fx = (x + 0.5f) * across / w, fy = (y + 0.5f) * down / h;
        int left = (int) Math.floor(fx), top = (int) Math.floor(fy);
        float tx = ease(fx - left), ty = ease(fy - top);
        float high = mix(value(left, top, across, down, seed), value(left + 1, top, across, down, seed), tx), low = mix(value(left, top + 1, across, down, seed), value(left + 1, top + 1, across, down, seed), tx);
        return mix(high, low, ty);
    }

    private static float ease(float t) { return t * t * (3 - 2 * t); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float value(int x, int y, int across, int down, int seed) { return (hash(Math.floorMod(x, across), Math.floorMod(y, down), seed) & 0xFFFF) / 32767.5f - 1; }

    /** Nearest and second nearest of some points strewn over the picture, one to a cell, and which one is nearest. */
    private static float[] strewn(int x, int y, int w, int h, int cell, int seed) {
        int across = Math.max(2, Math.round(w / (float) cell)), down = Math.max(2, Math.round(h / (float) cell));
        float fx = (x + 0.5f) * across / w, fy = (y + 0.5f) * down / h, near = 9, next = 9;
        int left = (int) Math.floor(fx), top = (int) Math.floor(fy), which = 0;
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
            int found = hash(Math.floorMod(left + dx, across), Math.floorMod(top + dy, down), seed);
            float px = left + dx + 0.15f + 0.7f * (found & 255) / 255, py = top + dy + 0.15f + 0.7f * (found >> 8 & 255) / 255, far = (float) Math.hypot(px - fx, py - fy);
            if (far < near) { next = near; near = far; which = found; } else if (far < next) next = far;
        }
        return new float[] { near, next, which & 0xFFFF };
    }

    /** A few thin cracks, 1 in the middle of one, that come and go. */
    private static float crack(int x, int y, int w, int h, int seed) {
        float[] near = strewn(x, y, w, h, 24, seed + 7);
        float there = noise(x, y, w, h, 12, seed + 8);
        return there < 0.25f ? 0 : Math.max(0, 1 - (near[1] - near[0]) * 14) * Math.min(1, (there - 0.25f) * 4);
    }

    private static float pebble(int x, int y, int w, int h, int seed) {
        float[] near = strewn(x, y, w, h, 7, seed + 9);
        return Math.max(-0.4f, 0.75f - near[0] * 2.2f) * ((int) near[2] % 3 == 0 ? 1 : 0.35f);
    }

    /** Flat faces at different angles. */
    private static float facet(int x, int y, int w, int h, int seed) {
        float[] near = strewn(x, y, w, h, 11, seed + 11);
        return ((int) near[2] % 200) / 100f - 1 + (near[1] - near[0] < 0.06f ? 0.8f : 0);
    }

    static int hash(int x, int y, int salt) {
        int mixed = x * 374761393 + y * 668265263 + salt * 1274126177;
        mixed = (mixed ^ mixed >>> 13) * 1103515245;
        return (mixed ^ mixed >>> 16) & 0x7FFFFFFF;
    }
}
