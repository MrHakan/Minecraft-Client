package me.mrhakan.agalarhack.ui;

/** The arithmetic behind the client's two shapes, free of Minecraft types so it is tested directly. */
final class PixelShapes {
    private PixelShapes() { }

    /**
     * How far a corner row is cut in from the edge, for the rows above the straight part.
     *
     * @param row counted from the outer edge; anything at or past the radius is not cut
     */
    static int cornerInset(int radius, int row) {
        if (row >= radius) return 0;
        double rise = radius - row - 0.5;
        return radius - (int) Math.floor(Math.sqrt(radius * (double) radius - rise * rise) + 0.5);
    }

    /**
     * Half the width of the star's row {@code row} pixels from its middle, or -1 outside it.
     *
     * <p>The union of a square and the same square on its point: the diamond reaches {@code size}
     * along the axes, the square reaches {@code size / sqrt 2}. Rounded down, because the points are
     * what makes it a star; at size 4 that leaves only the diamond, so nothing is drawn at 4.
     */
    static int starHalfWidth(int size, int row) {
        int distance = Math.abs(row);
        if (distance > size) return -1;
        int square = (int) (size / Math.sqrt(2));
        return Math.max(distance <= square ? square : -1, size - distance);
    }
}
