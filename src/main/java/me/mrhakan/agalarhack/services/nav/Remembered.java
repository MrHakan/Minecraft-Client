package me.mrhakan.agalarhack.services.nav;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The ground a traveller has passed and can no longer see, as it was when it was last seen.
 *
 * <p>Without it a bay longer than one can see is a trap: from the end of it the way out is chosen, and from outside, with the end
 * out of sight, straight in looks best again. Ways are only planned over what is remembered. Before a foot is set on it, it has
 * been loaded again and is looked at afresh.
 *
 * <p>What is kept of a chunk is its blocks, the way the game itself packs them: about 25 KB for ordinary country, which is
 * what two bits a block would take as well, and nothing has to be worked out when a whole row of chunks goes at once.
 *
 * @param <G> what is kept of the ground of a chunk
 */
final class Remembered<G> {
    /** About 50 MB of ordinary country. What was left behind longest goes first. */
    static final int MOST = 2048;
    /** How long it is kept with nobody travelling. Whoever works in one place goes back and forth and needs it again. */
    static final int KEPT = 2400;

    private final Map<Long, G> chunks = new LinkedHashMap<>() {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, G> eldest) { return size() > MOST; }
    };
    private int idle = KEPT;

    private static long key(int chunkX, int chunkZ) { return (long) chunkX << 32 ^ chunkZ & 0xffffffffL; }

    /** A chunk goes out of sight. */
    void leaves(int chunkX, int chunkZ, G ground) {
        // Out and in again, so that it counts as the last one seen.
        chunks.remove(key(chunkX, chunkZ));
        chunks.put(key(chunkX, chunkZ), ground);
    }

    /** What a chunk looked like, or null for one that was never seen, or too long ago. */
    G at(int chunkX, int chunkZ) { return chunks.get(key(chunkX, chunkZ)); }

    /** Once a tick. */
    void tick(boolean travelling) {
        if (travelling) idle = 0;
        else if (++idle == KEPT) forget();
    }

    /** Whether anybody might want to know what is going out of sight now. */
    boolean listens() { return idle < KEPT; }

    void forget() { chunks.clear(); idle = KEPT; }

    int size() { return chunks.size(); }
}
