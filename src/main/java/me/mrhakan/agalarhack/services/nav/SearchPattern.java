package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;

/** A square spiral outwards: the way that sees all of an area with the least flying, and the near parts first. */
public final class SearchPattern {
    private SearchPattern() { }

    public record Corner(double x, double z) { }

    /**
     * @param radius  how far out to go
     * @param spacing how far apart two passes are, which is as wide as can be seen from one
     */
    public static List<Corner> spiral(double x, double z, double radius, double spacing) {
        if (!(spacing > 0) || !(radius > 0)) throw new IllegalArgumentException("a search needs a radius and a spacing");
        List<Corner> corners = new ArrayList<>();
        int[][] ways = { { 1, 0 }, { 0, 1 }, { -1, 0 }, { 0, -1 } };
        double atX = x, atZ = z;
        for (int leg = 0; leg < 4000; leg++) {
            int[] way = ways[leg % 4];
            double length = (leg / 2 + 1) * spacing;
            // How far out this leg runs. The strip seen from it starts half a spacing further in.
            if (Math.abs(way[0] != 0 ? atZ - z : atX - x) - spacing / 2 >= radius) break;
            atX += way[0] * length;
            atZ += way[1] * length;
            corners.add(new Corner(atX, atZ));
        }
        return corners;
    }
}
