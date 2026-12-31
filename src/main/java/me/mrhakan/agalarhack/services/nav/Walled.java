package me.mrhakan.agalarhack.services.nav;

import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Whether a goal is shut in, asked from its own side.
 *
 * <p>From where the player is there is no end to the places that can be got to, least of all for somebody who digs and builds, so a search from there never finds out that
 * the goal is not among them. From inside a bedrock box it takes a moment. What counts here as a way out is anything a body could be in or make room for, whether it could
 * move that way or not: shut in by that measure is shut in by every other.
 */
final class Walled {
    private Walled() { }

    /** Cells after which it is taken to be out. A hall with that much room in it is found out about by trying. */
    private static final int MOST = 20_000;
    /** As far from the goal as this, in blocks, and it is out. */
    private static final int OUT = 48;

    private record Cell(int x, int y, int z, long far) { }

    /** False also when that cannot be told, because the goal is anywhere of a kind or out of sight. */
    static boolean in(Terrain terrain, Goal goal, RouteSearch.Rules rules, int fromX, int fromY, int fromZ) {
        List<int[]> places = goal.places();
        if (places.isEmpty()) return false;
        var queue = new PriorityQueue<Cell>((one, other) -> Long.compare(one.far, other.far));
        Set<Long> seen = new HashSet<>();
        int[] first = places.getFirst();
        for (int[] place : places) {
            for (int up = -1; up <= 1; up++) if ((terrain.at(place[0], place[1] + up, place[2]) & Terrain.UNKNOWN) != 0) return false;
            if (fits(terrain, place[0], place[1], place[2], rules.dig()) && holds(terrain, place[0], place[1], place[2], rules)) enter(queue, seen, place[0], place[1], place[2], fromX, fromY, fromZ);
        }
        while (!queue.isEmpty()) {
            Cell at = queue.poll();
            if (at.far <= 4 || seen.size() > MOST || Math.abs(at.x - first[0]) > OUT || Math.abs(at.y - first[1]) > OUT || Math.abs(at.z - first[2]) > OUT) return false;
            for (int side = 0; side < 6; side++) {
                int sign = (side & 1) * 2 - 1, x = at.x + (side >> 1 == 0 ? sign : 0), y = at.y + (side >> 1 == 1 ? sign : 0), z = at.z + (side >> 1 == 2 ? sign : 0);
                if ((terrain.at(x, y, z) & Terrain.UNKNOWN) != 0) return false;
                if (fits(terrain, x, y, z, rules.dig())) enter(queue, seen, x, y, z, fromX, fromY, fromZ);
            }
        }
        return true;
    }

    private static void enter(PriorityQueue<Cell> queue, Set<Long> seen, int x, int y, int z, int fromX, int fromY, int fromZ) {
        if (!seen.add((long) (x & 0x3ffffff) << 38 | (long) (z & 0x3ffffff) << 12 | y & 0xfff)) return;
        long dx = x - fromX, dy = y - fromY, dz = z - fromZ;
        queue.add(new Cell(x, y, z, dx * dx + dy * dy + dz * dz));
    }

    /** Whether there is room for a body, or some can be made. */
    private static boolean fits(Terrain terrain, int x, int y, int z, boolean dig) {
        int feet = terrain.at(x, y, z), head = terrain.at(x, y + 1, z);
        // Half a block may be stood on in the cell that it is in.
        boolean on = (feet & (Terrain.OBSTACLE | Terrain.UNSAFE)) == 0 && Terrain.top(feet) < Terrain.FULL;
        return (on || gives(feet, dig)) && (Terrain.open(head) || gives(head, dig));
    }

    private static boolean gives(int cell, boolean dig) { return dig && (cell & (Terrain.KEEP | Terrain.UNSAFE)) == 0; }

    /** Whether anybody could stay there: on something, in something, or on a block of their own. */
    private static boolean holds(Terrain terrain, int x, int y, int z, RouteSearch.Rules rules) {
        return rules.blocks() > 0 || RouteSearch.stand(terrain, x, y, z) >= 0 || Terrain.floor(terrain.at(x, y - 1, z)) || Terrain.searing(terrain.at(x, y - 1, z));
    }
}
