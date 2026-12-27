package me.mrhakan.agalarhack.services.nav;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What did not work out on a journey, and how much to hold it against the place. A step that failed says something about the way from
 * one cell to the next: a jump that catches on a corner is no reason to keep away from the cell behind it, which may be reached from the
 * side without any trouble. Only when it fails from elsewhere as well is it the cell.
 *
 * <p>That it is the step and not the cell is an idea of soprano, a fork of Baritone. Free of Minecraft types.
 */
final class Faults {
    /** In ticks: what a step is dearer by each time it fails, what its cell is at first, and what that is from the second time on. */
    static final double STEP = 120, HINT = 15, CELL = 60;

    private record Cell(int x, int y, int z) { }
    private record Way(Cell from, Cell to) { }

    private final Map<Way, Double> ways = new HashMap<>();
    private final Map<Cell, Double> cells = new HashMap<>();
    private final Set<Cell> behind = new HashSet<>();

    void failed(Route.Step from, Route.Step to) {
        Cell there = new Cell(to.x(), to.y(), to.z());
        ways.merge(new Way(new Cell(from.x(), from.y(), from.z()), there), STEP, Double::sum);
        cells.merge(there, behind.add(there) ? HINT : CELL, Double::sum);
    }

    boolean none() { return ways.isEmpty(); }
    /** Extra cost of getting into a cell from wherever. */
    double cell(int x, int y, int z) { return cells.isEmpty() ? 0 : cells.getOrDefault(new Cell(x, y, z), 0.0); }
    /** Extra cost of getting there from just this one. */
    double way(int fromX, int fromY, int fromZ, int x, int y, int z) {
        if (behind.isEmpty()) return 0;
        Cell there = new Cell(x, y, z);
        return behind.contains(there) ? ways.getOrDefault(new Way(new Cell(fromX, fromY, fromZ), there), 0.0) : 0;
    }

    void forget() { ways.clear(); cells.clear(); behind.clear(); }
}
