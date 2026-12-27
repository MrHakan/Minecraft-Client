package me.mrhakan.agalarhack.skin;

/**
 * What a skin does to the colours of the world. Greys go to a scale of the skin's own, by how bright they are; what has a
 * colour keeps it, richer or paler, and a little of the scale. So a wall turns warm while the ore in it stays red.
 *
 * @param scale  colours from dark to bright, evenly spread
 * @param pull   how far a grey goes over to the scale, 0 to 1
 * @param pullToo how far something with a colour does
 * @param rich   what becomes of the strength of a colour, 1 for nothing
 * @param light  what becomes of the brightness, 1 for nothing
 * @param bite   how much more there is between dark and bright, 0 for nothing
 */
record Tone(int[] scale, float pull, float pullToo, float rich, float light, float bite) {
    int of(int argb) {
        if (argb >>> 24 == 0) return argb;
        float red = (argb >> 16 & 255) / 255f, green = (argb >> 8 & 255) / 255f, blue = (argb & 255) / 255f;
        float most = Math.max(red, Math.max(green, blue)), least = Math.min(red, Math.min(green, blue));
        float colourful = most < 0.02f ? 0 : (most - least) / most, own = smooth(colourful, 0.12f, 0.45f);
        float bright = red * 0.3f + green * 0.59f + blue * 0.11f;
        red = bright + (red - bright) * rich; green = bright + (green - bright) * rich; blue = bright + (blue - bright) * rich;
        float to = pull + (pullToo - pull) * own, at = Math.clamp(bright, 0, 1) * (scale.length - 1);
        int low = Math.min((int) at, scale.length - 2);
        float between = at - low;
        red += (mixed(low, between, 16) - red) * to; green += (mixed(low, between, 8) - green) * to; blue += (mixed(low, between, 0) - blue) * to;
        return argb & 0xFF000000 | out(red) << 16 | out(green) << 8 | out(blue);
    }

    private float mixed(int low, float between, int shift) { return ((scale[low] >> shift & 255) * (1 - between) + (scale[low + 1] >> shift & 255) * between) / 255; }

    private int out(float value) {
        float lit = Math.clamp(value * light, 0, 1);
        return Math.round(Math.clamp(lit + bite * (lit * lit * (3 - 2 * lit) - lit), 0, 1) * 255);
    }

    private static float smooth(float x, float a, float b) { float t = Math.clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); }
}
