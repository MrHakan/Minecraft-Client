package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * How to take down a tree: from the bottom. Up to the trunk, crouching for the lowest log, the one above it
 * next, then into the gap they leave and, looking up, one after the other for as far as the arm reaches.
 *
 * <p>That is how people do it, apart from the crouching, which is a matter of taste (docs/HUMAN_PLAY.md has the
 * figures). It is a good way as well: everything that falls lands on whoever stands there. Knows nothing of
 * Minecraft but where the logs are.
 */
final class Felling {
    private Felling() { }

    /** So many logs on top of one another make a trunk. Anything less is dug like any other block. */
    static final int TRUNK = 3;
    /** The logs taken from outside before stepping in. */
    static final int FROM_OUTSIDE = 2;
    /** How high above the ground somebody standing in the gap still gets at a log: the eyes, the arm, and the lower face of it. */
    private static final double EYES = 1.62;

    record Log(int x, int y, int z) { }

    /**
     * A trunk.
     *
     * @param base the lowest log
     * @param tall how many there are on top of one another, that one included
     */
    record Trunk(Log base, int tall) {
        boolean holds(int x, int y, int z) { return x == base.x() && z == base.z() && y >= base.y() && y < base.y() + tall; }
    }

    /** The trunk a log is part of, or null when it is a branch or a stump. */
    static Trunk trunk(int x, int y, int z, java.util.function.Predicate<Log> isLog) {
        int low = y, high = y;
        while (y - low < 40 && isLog.test(new Log(x, low - 1, z))) low--;
        while (high - y < 40 && isLog.test(new Log(x, high + 1, z))) high++;
        return high - low + 1 < TRUNK ? null : new Trunk(new Log(x, low, z), high - low + 1);
    }

    /** The trunks among these logs, the one to begin with first. */
    static List<Trunk> trunks(Collection<Log> logs, double fromX, double fromY, double fromZ) {
        var known = new java.util.HashSet<>(logs);
        var trunks = new java.util.LinkedHashSet<Trunk>();
        for (Log log : logs) {
            Trunk trunk = trunk(log.x(), log.y(), log.z(), known::contains);
            if (trunk != null) trunks.add(trunk);
        }
        List<Trunk> sorted = new ArrayList<>(trunks);
        sorted.sort(Comparator.comparingDouble(trunk -> Math.hypot(trunk.base().x() + 0.5 - fromX, trunk.base().z() + 0.5 - fromZ) + 1.7 * Math.abs(trunk.base().y() - fromY)));
        return sorted;
    }

    enum Part {
        /** Not at the trunk yet. */
        GO_UP_TO,
        /** The lowest ones, from outside. */
        LOW,
        /** Into the gap they left. */
        STEP_IN,
        /** The rest, from underneath. */
        UP,
        /** Nothing left that can be reached this way. */
        DONE
    }

    /**
     * What comes next.
     *
     * @param trunk  as it was when it was begun with
     * @param stands whether the log this high above the lowest is still there
     * @param away   how far the player is from the middle of the trunk, across
     * @param reach  how far the arm goes
     */
    static Part next(Trunk trunk, java.util.function.IntPredicate stands, double away, double reach) {
        int first = 0;
        while (first < trunk.tall() && !stands.test(first)) first++;
        if (first == trunk.tall()) return Part.DONE;
        if (first < FROM_OUTSIDE) return away > CLOSE ? Part.GO_UP_TO : Part.LOW;
        if (first > EYES + reach) return Part.DONE;
        return away > UNDER ? Part.STEP_IN : Part.UP;
    }

    /** Near enough to begin, and near enough to the middle to have it straight overhead. People begin from one and a half blocks away. */
    static final double CLOSE = 1.75, UNDER = 0.45;
}
