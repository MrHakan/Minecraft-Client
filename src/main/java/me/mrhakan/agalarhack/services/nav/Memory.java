package me.mrhakan.agalarhack.services.nav;

import java.util.LinkedHashMap;
import java.util.Map;

import static me.mrhakan.agalarhack.services.nav.Terrain.*;

/**
 * The ground a journey has looked at, for when it is no longer loaded. Without it, whoever comes out of a dead end
 * longer than they can see forgets the end of it and goes straight back in.
 *
 * <p>Half a byte for each block: what a way is planned by, and not what it takes to walk it. So a way may lead over what is
 * remembered, but nobody sets foot on it before it has been seen again. Free of Minecraft types.
 */
final class Memory {
    /** Two kilobytes each, so 16 MB at the most. What was looked at longest ago goes first. */
    private static final int MOST = 8192;
    /** Ticks to dig something of which only is known that it can be dug. */
    static final double DIG = 40;

    private static final int NOTHING = 0, OPEN = 1, WET = 2, SOLID = 3, KEPT = 4, BARRED = 5, MOLTEN = 6, HARMFUL = 7, RUNGS = 8, BURNING = 9, LOW = 10, LOOSE = 11;
    private static final int[] CELLS = new int[16];
    static {
        CELLS[NOTHING] = UNKNOWN | KEEP;
        CELLS[OPEN] = REPLACEABLE;
        CELLS[WET] = WATER | REPLACEABLE;
        CELLS[SOLID] = FULL;
        CELLS[KEPT] = FULL | KEEP;
        CELLS[BARRED] = 24 | OBSTACLE | KEEP;
        CELLS[MOLTEN] = LAVA | REPLACEABLE;
        CELLS[HARMFUL] = HURTS | KEEP;
        CELLS[RUNGS] = CLIMB;
        CELLS[BURNING] = FULL | HOT | KEEP;
        CELLS[LOW] = FULL / 2 | KEEP;
        CELLS[LOOSE] = FULL | FALLS;
    }

    private final Map<Long, byte[]> sections = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, byte[]> eldest) { return size() > MOST; }
    };

    void forget() { sections.clear(); }
    boolean empty() { return sections.isEmpty(); }

    /** @param index of the block in its section, y before z before x, as {@link LiveTerrain} counts them */
    int at(long section, int index) {
        byte[] kinds = sections.get(section);
        return CELLS[kinds == null ? NOTHING : kinds[index >> 1] >> ((index & 1) << 2) & 15];
    }

    /** Takes over what has been read of a section. Cells that are {@code skip} have not been, and what was known of them stays. */
    void keep(long section, int[] cells, int skip) {
        byte[] kinds = sections.computeIfAbsent(section, missing -> new byte[2048]);
        for (int index = 0; index < cells.length; index++) {
            if (cells[index] == skip) continue;
            int kind = kind(cells[index]);
            if (kind == NOTHING) continue;
            int shift = (index & 1) << 2;
            kinds[index >> 1] = (byte) (kinds[index >> 1] & ~(15 << shift) | kind << shift);
        }
    }

    /** What a cell is remembered as: whatever matters most about it. */
    static int kind(int cell) {
        if ((cell & UNKNOWN) != 0) return NOTHING;
        if ((cell & LAVA) != 0) return MOLTEN;
        if ((cell & HURTS) != 0) return HARMFUL;
        if ((cell & HOT) != 0) return BURNING;
        // One that opens by hand is no obstacle for a plan. One that does not is.
        if ((cell & OBSTACLE) != 0 || (cell & (SHUT_X | SHUT_Z)) != 0 && (cell & OPENS) == 0) return BARRED;
        if (top(cell) >= FULL) return (cell & KEEP) != 0 ? top(cell) > FULL ? BARRED : KEPT : (cell & FALLS) != 0 ? LOOSE : SOLID;
        if ((cell & WATER) != 0) return WET;
        if ((cell & CLIMB) != 0) return RUNGS;
        return top(cell) > 3 ? LOW : OPEN;
    }

    static int recall(int kind) { return CELLS[kind]; }
}
