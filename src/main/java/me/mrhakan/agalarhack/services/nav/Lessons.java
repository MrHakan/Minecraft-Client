package me.mrhakan.agalarhack.services.nav;

import java.util.Arrays;

/**
 * What a journey has found out about how far it still is, cell by cell. A place may look near the goal and be the end of a bay: whoever
 * has searched all of it knows that the way on leads out of there first, and how long that is. Kept from one stretch to the next, it is
 * what stops a journey from being drawn into the same dead end again.
 *
 * <p>The idea is that of Real-Time Adaptive A* (Koenig and Likhachev, 2006). It holds for one goal only.
 */
final class Lessons {
    /** So little is no lesson, and in open country there is nothing else. In ticks. */
    static final double WORTH = 10;
    /** About 24 MB. A journey that finds out more than that starts afresh, which costs it time and nothing else. */
    private static final int MOST = 1 << 20;

    private long[] keys = new long[1024];
    private float[] ticks = new float[1024];
    private int count;

    /** Ticks still to go from a cell at the least, or 0 when nothing has been learned about it. */
    double at(int x, int y, int z) { return count == 0 ? 0 : ticks[place(key(x, y, z))]; }

    void learn(int x, int y, int z, double left) {
        if (count >= MOST) forget();
        if (count * 2 >= keys.length) grow();
        long key = key(x, y, z);
        int at = place(key);
        if (keys[at] == 0) { keys[at] = key; count++; }
        ticks[at] = Math.max(ticks[at], (float) left);
    }

    int count() { return count; }

    void forget() {
        if (count == 0) return;
        keys = new long[1024];
        ticks = new float[1024];
        count = 0;
    }

    private void grow() {
        long[] old = keys;
        float[] were = ticks;
        keys = new long[old.length * 2];
        ticks = new float[keys.length];
        for (int i = 0; i < old.length; i++) if (old[i] != 0) { int at = place(old[i]); keys[at] = old[i]; ticks[at] = were[i]; }
    }

    private int place(long key) {
        long mixed = key * 0x9E3779B97F4A7C15L;
        int at = (int) (mixed >>> 32) & keys.length - 1;
        while (keys[at] != 0 && keys[at] != key) at = at + 1 & keys.length - 1;
        return at;
    }

    /** Never 0, which is an empty place. */
    private static long key(int x, int y, int z) { return 1L << 63 | (x & 0x3ffffffL) << 37 | (z & 0x3ffffffL) << 11 | y & 0x7ffL; }
}
