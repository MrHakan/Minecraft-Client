package me.mrhakan.agalarhack.likeness;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.likeness.Walk.Tick;

/** How far apart two ways between the same two places are, when the same somebody goes there twice. */
public final class Twice {
    /** How near both ends have to be to count as the same place, and how far those are from each other, in blocks. */
    private static final double SAME = 1, LEG = 12;

    private Twice() { }

    /** The mean gap in blocks of each stretch of twelve blocks that both runs have in common. */
    public static List<Double> gaps(List<Tick> one, List<Tick> other) { return gaps(one, other, 0); }

    /** The same for somebody who comes past the same places again within one recording, in the same direction and no sooner than ten seconds later. */
    static List<Double> again(List<Tick> ticks) { return gaps(ticks, ticks, 200); }

    private static List<Double> gaps(List<Tick> one, List<Tick> other, int later) {
        List<Double> gaps = new ArrayList<>();
        for (int i = 0; i < one.size(); i++) {
            int far = leg(one, i);
            if (far < 0) continue;
            int j = near(one.get(i), other, later == 0 ? 0 : far + later, other.size());
            if (j < 0) continue;
            int end = near(one.get(far), other, j + 1, Math.min(other.size(), j + 2 * (far - i) + 20));
            if (end < 0 || !walks(other, j, end)) continue;
            double sum = 0;
            for (int k = i; k <= far; k++) {
                double least = Double.MAX_VALUE;
                for (int m = j; m <= end; m++) least = Math.min(least, apart(one.get(k), other.get(m)));
                sum += least;
            }
            gaps.add(sum / (far - i + 1));
            i = far;
        }
        return gaps;
    }

    /** Where somebody who does nothing but walk is a leg further on, or -1. */
    private static int leg(List<Tick> ticks, int from) {
        for (int i = from + 1; i < Math.min(ticks.size(), from + 120); i++) if (apart(ticks.get(from), ticks.get(i)) >= LEG) return walks(ticks, from, i) ? i : -1;
        return -1;
    }

    private static boolean walks(List<Tick> ticks, int from, int to) {
        int walked = 0;
        for (int i = from; i <= to; i++) if (ticks.get(i).free() && ticks.get(i).forward()) walked++;
        return walked >= 0.8 * (to - from + 1);
    }

    private static int near(Tick to, List<Tick> ticks, int from, int until) {
        int best = -1;
        double least = SAME;
        for (int i = from; i < until; i++) {
            double far = apart(to, ticks.get(i));
            if (far < least && Math.abs(to.y() - ticks.get(i).y()) < 2) { least = far; best = i; }
            // The first time past is meant, and not the nearest of all.
            else if (best >= 0 && far > SAME) break;
        }
        return best;
    }

    private static double apart(Tick a, Tick b) { return Math.hypot(a.x() - b.x(), a.z() - b.z()); }
}
