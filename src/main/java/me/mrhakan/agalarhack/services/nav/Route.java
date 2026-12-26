package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;

/** The way from one cell to another, as the moves it takes. */
public record Route(List<Step> steps, boolean complete, double cost) {
    public enum Move {
        /** Where the route starts. Never something to do. */
        START,
        /** One block along the floor, or up a height that needs no jump. */
        WALK,
        /** Up one block. */
        JUMP,
        /** Over an edge and down. */
        DROP,
        SWIM,
        CLIMB,
        /** Place a block ahead and walk onto it. */
        BRIDGE,
        /** Place a block against the wall further down, and drop onto that: down where it is too deep to drop. */
        LEDGE,
        /** Jump and place a block underneath. */
        PILLAR,
        /** Dig the block underfoot and drop. */
        DIG_DOWN,
        /** Jump across a gap. */
        LEAP
    }

    /**
     * One move and the cell it ends in.
     *
     * @param rise  how far above the bottom of the cell the feet end up, in sixteenths
     * @param cost  what the search expected this move alone to take, in ticks
     */
    public record Step(Move move, int x, int y, int z, int rise, double cost) {
        public double floorY() { return y + rise / 16.0; }
    }

    public Route { steps = List.copyOf(steps); }

    public Step end() { return steps.getLast(); }

    /** This route with another one, starting where this ends, on the end of it. */
    public Route then(Route next) {
        Step end = end(), start = next.steps.getFirst();
        if (end.x() != start.x() || end.y() != start.y() || end.z() != start.z()) {
            throw new IllegalArgumentException("the next route starts somewhere else");
        }
        List<Step> joined = new ArrayList<>(steps);
        joined.addAll(next.steps.subList(1, next.steps.size()));
        return new Route(joined, next.complete, cost + next.cost);
    }
}
