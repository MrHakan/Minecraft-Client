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

    /**
     * What a way that was known all the way to the goal has taught. Not reckoned with as long as it goes without: it says only of what has been looked at how far it is, which
     * sends a search into everything that has not, and through the rock beside the way. A journey through the Nether that was interrupted once went looking for its way in
     * the caves below. But a search that does not get anywhere is most likely in a dead end, and then it is time to remember that.
     */
    private Lessons kept;

    Lessons kept() { return kept == null ? kept = new Lessons() : kept; }

    /** Reckons with what has been kept from now on. False when there is nothing. */
    boolean recall() {
        if (kept == null || kept.count == 0) return false;
        Lessons more = kept;
        kept = null;
        for (int i = 0; i < more.keys.length; i++) if (more.keys[i] != 0) learn(more.keys[i], more.ticks[i]);
        return true;
    }

    private long[] keys = new long[1024];
    private float[] ticks = new float[1024];
    private int count;

    /** Ticks still to go from a cell at the least, or 0 when nothing has been learned about it. */
    double at(int x, int y, int z) { return count == 0 ? 0 : ticks[place(key(x, y, z))]; }

    void learn(int x, int y, int z, double left) { learn(key(x, y, z), left); }

    private void learn(long key, double left) {
        if (count >= MOST) forget();
        if (count * 2 >= keys.length) grow();
        int at = place(key);
        if (keys[at] == 0) { keys[at] = key; count++; }
        ticks[at] = Math.max(ticks[at], (float) left);
    }

    int count() { return count; }

    void forget() {
        kept = null;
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
