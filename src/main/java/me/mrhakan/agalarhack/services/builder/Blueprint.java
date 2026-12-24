package me.mrhakan.agalarhack.services.builder;

import java.util.List;

/**
 * What a schematic file says: a box of block states, each written the way commands write them.
 *
 * @param palette the different states, such as {@code minecraft:oak_stairs[facing=east,half=bottom]}
 * @param cells   an index into the palette for every cell, by x first, then z, then y
 * @param version the data version of the game that wrote it, or 0 when the file does not say
 */
public record Blueprint(int width, int height, int length, List<String> palette, int[] cells, int version) {
    /** Bigger than anybody builds by hand, and small enough to keep. */
    public static final int MOST = 8_000_000;

    public Blueprint {
        long size = (long) width * height * length;
        if (width <= 0 || height <= 0 || length <= 0 || size > MOST) throw new IllegalArgumentException("a schematic of " + width + " by " + height + " by " + length + " blocks");
        if (cells.length != size) throw new IllegalArgumentException(cells.length + " cells for a box of " + size);
        for (int cell : cells) if (cell < 0 || cell >= palette.size()) throw new IllegalArgumentException("a cell points outside the palette");
        palette = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(palette));
    }

    public String at(int x, int y, int z) { return palette.get(cells[(y * length + z) * width + x]); }
}
