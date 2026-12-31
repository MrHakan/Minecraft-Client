package me.mrhakan.agalarhack.services.nav;

import java.util.HashMap;
import java.util.Map;

/**
 * A world drawn as text, for search tests: one string per row, west to east, rows north to south,
 * layers added bottom up.
 *
 * <pre>
 * #  stone          .  air            ~  water         L  lava
 * =  a chest        s  bottom slab    H  ladder        f  fence
 * D  shut door across the x axis      I  the same in iron
 * v  sand           *  fire           ?  not loaded
 * B  bedrock        >  water running east, and < west
 * t  a stalactite
 * m  magma          c  cactus          h  hay            j  slime          b  bed
 * i  ice
 * </pre>
 */
final class Sketch implements Terrain {
    private final Map<Long, Character> blocks = new HashMap<>();
    private final char outside;
    private final Map<Long, Double> blamed = new HashMap<>();
    private int layers;

    /** @param outside what everything not drawn is made of */
    Sketch(char outside) { this.outside = outside; }

    static Sketch inTheAir() { return new Sketch('.'); }

    /** Adds the next layer up; the first one is y = 0. */
    Sketch layer(String... rows) {
        for (int z = 0; z < rows.length; z++) for (int x = 0; x < rows[z].length(); x++) set(x, layers, z, rows[z].charAt(x));
        layers++;
        return this;
    }

    Sketch set(int x, int y, int z, char block) { blocks.put(key(x, y, z), block); return this; }

    Sketch box(int x0, int y0, int z0, int x1, int y1, int z1, char block) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, block);
        return this;
    }

    /** A cell that did not work out before. */
    Sketch blame(int x, int y, int z, double cost) { blamed.put(key(x, y, z), cost); return this; }

    private Faults faults = new Faults();
    /** What went wrong before, step by step. */
    Sketch after(Faults faults) { this.faults = faults; return this; }
    @Override public double blame(int fromX, int fromY, int fromZ, int x, int y, int z) { return faults.way(fromX, fromY, fromZ, x, y, z); }

    @Override public double blame(int x, int y, int z) { return blamed.getOrDefault(key(x, y, z), 0.0) + faults.cell(x, y, z); }

    char block(int x, int y, int z) { return blocks.getOrDefault(key(x, y, z), outside); }

    private static long key(int x, int y, int z) { return (long) (x + 100_000) << 40 | (long) (z + 100_000) << 20 | y + 100_000; }

    @Override public int at(int x, int y, int z) {
        return switch (block(x, y, z)) {
            case '#' -> FULL;
            case 'B' -> FULL | KEEP;
            case '.' -> REPLACEABLE;
            case '~' -> WATER | REPLACEABLE;
            case '>' -> WATER | REPLACEABLE | Terrain.flowing(1, 0);
            case '<' -> WATER | REPLACEABLE | Terrain.flowing(-1, 0);
            case 'L' -> LAVA | REPLACEABLE;
            case '=' -> 14 | KEEP;
            case 's' -> 8 | KEEP;
            case 'H' -> CLIMB;
            case 'f' -> 24 | OBSTACLE | KEEP;
            case 'D' -> SHUT_X | OPENS | KEEP;
            case 'I' -> SHUT_X | KEEP;
            case 'v' -> FULL | FALLS;
            case '*' -> HURTS | REPLACEABLE;
            case '?' -> UNKNOWN;
            case 'm' -> FULL | HOT | SEARS;
            case 'c' -> 15 | HOT;
            case 't' -> FULL | OBSTACLE | HOT | FALLS;
            case 'h' -> FULL | SOFT;
            case 'j' -> FULL | BOUNCY;
            case 'b' -> 9 | HALVES_FALLS | KEEP;
            case 'i' -> FULL | MELTS;
            default -> throw new IllegalArgumentException("nothing is drawn as " + block(x, y, z));
        };
    }

    @Override public double digTicks(int x, int y, int z) { return block(x, y, z) == 'v' ? 12 : 30; }
}
