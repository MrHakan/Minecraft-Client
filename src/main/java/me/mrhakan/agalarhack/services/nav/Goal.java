package me.mrhakan.agalarhack.services.nav;

import java.util.List;

/** Where a route is meant to end: a test for having arrived, and an estimate of what is left. */
public interface Goal {
    boolean reached(int x, int y, int z);

    /** Ticks still to go, never far above the truth, or the search stops finding the best way. */
    double estimate(int x, int y, int z);

    /** One exact cell for the feet. */
    static Goal at(int gx, int gy, int gz) { return new At(gx, gy, gz); }

    /** A column at whatever height its ground turns out to be. */
    static Goal column(int gx, int gz) { return new Column(gx, gz); }

    /** Within a few blocks of a cell. */
    static Goal near(int gx, int gy, int gz, int radius) { return new Near(gx, gy, gz, Math.max(0, radius)); }

    /** Close enough to touch a block: beside it, on top of it, or under it. */
    static Goal touching(int gx, int gy, int gz) { return new Touching(gx, gy, gz); }

    /**
     * Where to stand to pick up what lies in a cell. Something on the edge of a field is held up by the
     * grass beside it, while whoever stands there stands in the farmland, which counts as one cell further
     * down. Nobody ever gets to the cell it lies in, and the search would go on to the end of the world.
     */
    static Goal lying(int gx, int gy, int gz) { return any(List.of(at(gx, gy, gz), at(gx, gy - 1, gz))); }

    /** Whichever of several is cheapest to get to. */
    static Goal any(List<? extends Goal> goals) {
        if (goals.isEmpty()) throw new IllegalArgumentException("a goal needs somewhere to go");
        return goals.size() == 1 ? goals.getFirst() : new Any(List.copyOf(goals));
    }

    record At(int gx, int gy, int gz) implements Goal {
        public boolean reached(int x, int y, int z) { return x == gx && y == gy && z == gz; }
        public double estimate(int x, int y, int z) { return Costs.between(gx - x, gy - y, gz - z); }
    }

    record Column(int gx, int gz) implements Goal {
        public boolean reached(int x, int y, int z) { return x == gx && z == gz; }
        public double estimate(int x, int y, int z) { return Costs.between(gx - x, 0, gz - z); }
    }

    record Near(int gx, int gy, int gz, int radius) implements Goal {
        public boolean reached(int x, int y, int z) {
            int dx = gx - x, dy = gy - y, dz = gz - z;
            return dx * dx + dy * dy + dz * dz <= radius * radius;
        }
        public double estimate(int x, int y, int z) {
            return Math.max(0, Costs.between(gx - x, gy - y, gz - z) - radius * Costs.SPRINT);
        }
    }

    record Touching(int gx, int gy, int gz) implements Goal {
        public boolean reached(int x, int y, int z) {
            int across = Math.abs(gx - x) + Math.abs(gz - z), up = gy - y;
            // The feet, the head, one step to the side of either, straight overhead, or underfoot.
            return across == 0 ? up >= -1 && up <= 3 : across == 1 && up >= 0 && up <= 1;
        }
        public double estimate(int x, int y, int z) {
            int up = gy - y;
            return Math.max(0, Costs.between(gx - x, up > 1 ? up - 1 : Math.min(up, 0), gz - z) - Costs.SPRINT);
        }
    }

    record Any(List<Goal> goals) implements Goal {
        public boolean reached(int x, int y, int z) {
            for (Goal goal : goals) if (goal.reached(x, y, z)) return true;
            return false;
        }
        public double estimate(int x, int y, int z) {
            double least = Double.POSITIVE_INFINITY;
            for (Goal goal : goals) least = Math.min(least, goal.estimate(x, y, z));
            return least;
        }
    }
}
