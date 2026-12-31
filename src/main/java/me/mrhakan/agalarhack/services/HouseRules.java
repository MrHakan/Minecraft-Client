package me.mrhakan.agalarhack.services;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

/**
 * Tells what somebody has built from what grew or lay there, for whoever goes and gets logs and stone without being shown which.
 * Where that is in doubt the block is taken to be somebody's: there is always another tree, and nobody wants a hole in the wall.
 *
 * <p>A log says nothing about it by itself, for people build with the very logs that trees are made of. So a log is looked at
 * together with every log it hangs together with. That is a tree when it carries leaves that have grown there, and nothing that
 * people put up touches it, and the logs stand in no wall and round no room. Leaves alone are not enough: those of the tree in the
 * garden touch the house as well. And that they touch the house is nothing against the tree.
 *
 * <p>Stone is ground when it is more than one block thick in every direction and nothing built is near. A wall is one thick.
 *
 * <p>Knows nothing of Minecraft; {@link Buildings} asks it about the world the player is in.
 */
final class HouseRules {
    private HouseRules() { }

    /** What a block says about who put it there. */
    enum What {
        /** Nothing one could take: air, water, grass. */
        OPEN,
        GROUND,
        /** Grown there, and not planted as a hedge. */
        LEAVES,
        LOG,
        /** Lies about in the wild as well, or is left everywhere by whoever goes mining. Next to a log it is somebody's all the same. */
        LAID,
        BUILT
    }

    interface Look {
        What at(int x, int y, int z);

        /** Whether anything built is at most so far from here in every direction. */
        default boolean builtWithin(int x, int y, int z, int range) {
            for (int dx = -range; dx <= range; dx++) for (int dy = -range; dy <= range; dy++) for (int dz = -range; dz <= range; dz++)
                if (at(x + dx, y + dy, z + dz) == What.BUILT) return true;
            return false;
        }
    }

    record Cell(int x, int y, int z) { }

    /** How far from a log the ones it hangs together with are followed, to the side and up and down, and how many at the most. */
    private static final int ASIDE = 8, UP = 32, MOST = 600;
    /** So many leaves touch the logs of any tree. */
    private static final int CROWN = 4;
    /** So long a row of logs with another on top of it is a wall. The thickest trunk is two wide, with a stump of a branch on either side. */
    private static final int WALL = 5;
    /** How wide a room may be. */
    private static final int ROOM = 8;
    /** How far from anything built the ground is left alone. */
    static final int BESIDE = 3;

    private static final int[][] SIDES = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };

    /** The logs that this one hangs together with, itself among them. A branch goes off across a corner as often as not. */
    static Set<Cell> logs(Look look, int x, int y, int z) {
        Set<Cell> logs = new HashSet<>();
        Deque<Cell> open = new ArrayDeque<>();
        Cell first = new Cell(x, y, z);
        logs.add(first);
        open.add(first);
        while (!open.isEmpty() && logs.size() < MOST) {
            Cell cell = open.poll();
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                Cell next = new Cell(cell.x() + dx, cell.y() + dy, cell.z() + dz);
                if (Math.abs(next.x() - x) > ASIDE || Math.abs(next.z() - z) > ASIDE || Math.abs(next.y() - y) > UP || logs.contains(next)) continue;
                if (look.at(next.x(), next.y(), next.z()) == What.LOG) { logs.add(next); open.add(next); }
            }
        }
        return logs;
    }

    /** Whether logs that hang together are a tree, or what is left of one that is being felled. */
    static boolean tree(Look look, Set<Cell> logs) {
        int leaves = 0;
        boolean crowned = false;
        for (Cell log : logs) {
            for (int[] side : SIDES) {
                What there = look.at(log.x() + side[0], log.y() + side[1], log.z() + side[2]);
                if (there == What.BUILT || there == What.LAID) return false;
                if (there == What.LEAVES) { leaves++; crowned |= side[1] > 0; }
            }
        }
        return crowned && leaves >= CROWN && logs.stream().noneMatch(log -> wall(logs, log) || room(logs, log));
    }

    private static boolean wall(Set<Cell> logs, Cell log) {
        return row(logs, log, 1, 0) || row(logs, log, 0, 1);
    }

    private static boolean row(Set<Cell> logs, Cell log, int dx, int dz) {
        for (int along = 0; along < WALL; along++) for (int up = 0; up <= 1; up++)
            if (!logs.contains(new Cell(log.x() + dx * along, log.y() + up, log.z() + dz * along))) return false;
        return true;
    }

    /** Whether there is a place next to this log with more of them all around it. */
    private static boolean room(Set<Cell> logs, Cell log) {
        for (int[] side : SIDES) {
            if (side[1] != 0) continue;
            Cell inside = new Cell(log.x() + side[0], log.y(), log.z() + side[2]);
            if (!logs.contains(inside) && faces(logs, inside, side[0], side[2]) && faces(logs, inside, side[2], side[0]) && faces(logs, inside, -side[2], -side[0])) return true;
        }
        return false;
    }

    private static boolean faces(Set<Cell> logs, Cell from, int dx, int dz) {
        for (int far = 1; far <= ROOM; far++) if (logs.contains(new Cell(from.x() + dx * far, from.y(), from.z() + dz * far))) return true;
        return false;
    }

    /** Whether this is a piece of the ground, and neither of a wall, a roof or a pillar nor of what a house stands on. */
    static boolean ground(Look look, int x, int y, int z) {
        for (int axis = 0; axis < 6; axis += 2) if (free(look, x, y, z, SIDES[axis]) && free(look, x, y, z, SIDES[axis + 1])) return false;
        return !look.builtWithin(x, y, z, BESIDE);
    }

    private static boolean free(Look look, int x, int y, int z, int[] side) {
        What there = look.at(x + side[0], y + side[1], z + side[2]);
        return there == What.OPEN || there == What.LEAVES;
    }
}
