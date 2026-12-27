package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.services.nav.Route.Move;
import me.mrhakan.agalarhack.services.nav.Route.Step;

import static me.mrhakan.agalarhack.services.nav.Terrain.*;

/**
 * Lays the level stretches of a route along the straight line. Over open ground there are many ways of the same length from cell to cell, and
 * a search takes any of them, which is all of the slant first and then all of the straight. Somebody who walks that goes round a corner in the middle of a meadow. The
 * one that keeps to the line costs as much by cells, and is up to a twentieth shorter to walk.
 */
final class Straight {
    /** Shorter than this, the navigator sees from one end to the other anyway. In steps. */
    private static final int WORTHWHILE = 10;

    private Straight() { }

    /** @param run what the search took a block of level ground for */
    static List<Step> of(Terrain terrain, List<Step> steps, double run) {
        List<Step> made = null;
        for (int from = 0; from < steps.size() - 1; ) {
            int to = from;
            while (to + 1 < steps.size() && level(steps.get(from), steps.get(to + 1), run)) to++;
            if (to - from >= WORTHWHILE) {
                if (made == null) made = new ArrayList<>(steps);
                lay(terrain, made, from, to, run);
            }
            from = Math.max(to, from + 1);
        }
        return made == null ? steps : made;
    }

    /** A step over nothing but ordinary floor: whatever is slow, dangerous or has failed before was priced higher. */
    private static boolean level(Step start, Step step, double run) {
        return step.move() == Move.WALK && step.y() == start.y() && step.rise() == 0 && start.rise() == 0 && step.cost() < run * Costs.DIAGONAL + 0.01;
    }

    /** All of it in one line, or each half when something is in the way. The number of steps never changes, because no search takes more than it needs. */
    private static void lay(Terrain terrain, List<Step> steps, int from, int to, double run) {
        if (to - from < WORTHWHILE) return;
        Step a = steps.get(from), b = steps.get(to);
        int dx = b.x() - a.x(), dz = b.z() - a.z(), n = Math.max(Math.abs(dx), Math.abs(dz));
        List<Step> line = n == to - from ? line(terrain, a, dx, dz, n, run) : null;
        if (line == null) {
            int middle = (from + to) / 2;
            lay(terrain, steps, from, middle, run);
            lay(terrain, steps, middle, to, run);
        } else for (int i = 0; i < n; i++) steps.set(from + 1 + i, line.get(i));
    }

    private static List<Step> line(Terrain terrain, Step a, int dx, int dz, int n, double run) {
        List<Step> line = new ArrayList<>(n);
        int x = a.x(), z = a.z();
        for (int i = 1; i <= n; i++) {
            int tx = a.x() + (int) Math.round(dx * (double) i / n), tz = a.z() + (int) Math.round(dz * (double) i / n);
            boolean aslant = tx != x && tz != z;
            if (!plain(terrain, tx, a.y(), tz) || aslant && !(plain(terrain, tx, a.y(), z) && plain(terrain, x, a.y(), tz))) return null;
            if (terrain.blame(x, a.y(), z, tx, a.y(), tz) > 0) return null;
            line.add(new Step(Move.WALK, tx, a.y(), tz, 0, run * (aslant ? Costs.DIAGONAL : 1)));
            x = tx;
            z = tz;
        }
        return line;
    }

    private static boolean plain(Terrain terrain, int x, int y, int z) {
        int feet = terrain.at(x, y, z), head = terrain.at(x, y + 1, z), floor = terrain.at(x, y - 1, z);
        if (top(feet) != 0 || !open(feet) || !open(head) || !floor(floor) || ((feet | floor) & SLOW) != 0 || ((feet | head) & (WATER | CLIMB | SHUT_X | SHUT_Z)) != 0) return false;
        int around = terrain.at(x + 1, y, z) | terrain.at(x - 1, y, z) | terrain.at(x, y, z + 1) | terrain.at(x, y, z - 1)
                | terrain.at(x + 1, y - 1, z) | terrain.at(x - 1, y - 1, z) | terrain.at(x, y - 1, z + 1) | terrain.at(x, y - 1, z - 1);
        return (around & LAVA) == 0 && terrain.danger(x, y, z) + terrain.blame(x, y, z) == 0;
    }
}
