package me.mrhakan.agalarhack.skin;

/** The line of a heart on an instrument. Numbers in and numbers out, for tests. */
final class Pulse {
    private static final int STEPS = 64;
    private static final float[] BEAT = new float[STEPS];

    static {
        for (int i = 0; i < STEPS; i++) {
            float at = i / (float) STEPS;
            BEAT[i] = 0.16f * bump(at, 0.20f, 0.05f) - 0.16f * bump(at, 0.33f, 0.018f) + bump(at, 0.38f, 0.022f) - 0.34f * bump(at, 0.43f, 0.022f) + 0.26f * bump(at, 0.64f, 0.07f);
        }
    }

    private Pulse() { }

    private static float bump(float at, float middle, float width) {
        float off = (at - middle) / width;
        return (float) Math.exp(-off * off);
    }

    /** How high the line is, {@code beats} after the first: about -0.3 to 1. */
    static float at(double beats) { return BEAT[(int) ((beats - Math.floor(beats)) * STEPS) % STEPS]; }

    /** How many beats a second: a calm one while all is well, and more than twice as many close to the end. */
    static double rate(int now, int most) { return now <= 0 ? 0 : 1 + 1.4 * (1 - Math.min(1, now / (double) Math.max(1, most))); }
}
