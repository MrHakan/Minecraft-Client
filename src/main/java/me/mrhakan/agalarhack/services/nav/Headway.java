package me.mrhakan.agalarhack.services.nav;

/**
 * Whether a journey still gets nearer to its goal. Whoever digs and builds never runs out of places to go, and so never finds out by
 * themselves that none of them is on the way.
 */
final class Headway {
    /** Out of a bay one goes away from the goal for a while, and through a maze for longer: seven stretches at the most in all that LessonsTest has of both. */
    static final int MOST_AIMLESS = 20;
    /** So much nearer, in ticks, is progress. */
    private static final double NEARER = 20;

    private double closest;
    private int aimless;

    Headway() { begin(); }

    void begin() {
        closest = Double.POSITIVE_INFINITY;
        aimless = 0;
    }

    /** Told where a stretch ends that does not reach the goal, in ticks still to go from there at the least. False when there have been too many of them for nothing. */
    boolean goesOn(double left) {
        if (left < closest - NEARER) { closest = left; aimless = 0; } else aimless++;
        return aimless <= MOST_AIMLESS;
    }

    int aimless() { return aimless; }
}
