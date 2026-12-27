package me.mrhakan.agalarhack.skin;

/** Mixing colours, for what a skin does to a picture last. */
final class Pigment {
    private Pigment() { }

    /** @param much how much of the other colour, 0 to 1; what is see-through stays that */
    static int mix(int argb, int rgb, float much) {
        float t = Math.clamp(much, 0, 1);
        return argb & 0xFF000000 | part(argb, rgb, 16, t) << 16 | part(argb, rgb, 8, t) << 8 | part(argb, rgb, 0, t);
    }

    private static int part(int from, int to, int shift, float t) { return Math.round((from >> shift & 255) * (1 - t) + (to >> shift & 255) * t); }

    static int lit(int argb, float light) {
        return argb & 0xFF000000 | Math.clamp(Math.round((argb >> 16 & 255) * light), 0, 255) << 16 | Math.clamp(Math.round((argb >> 8 & 255) * light), 0, 255) << 8 | Math.clamp(Math.round((argb & 255) * light), 0, 255);
    }

    /** How much of a colour there is, 0 for a grey. */
    static float rich(int argb) {
        int red = argb >> 16 & 255, green = argb >> 8 & 255, blue = argb & 255, most = Math.max(red, Math.max(green, blue));
        return most == 0 ? 0 : (most - Math.min(red, Math.min(green, blue))) / (float) most;
    }

    /** 0 up to a, 1 from b on, and smooth between. */
    static float step(float x, float a, float b) { float t = Math.clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); }
}
