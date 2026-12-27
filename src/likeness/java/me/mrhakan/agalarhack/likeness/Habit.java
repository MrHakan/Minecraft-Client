package me.mrhakan.agalarhack.likeness;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import me.mrhakan.agalarhack.likeness.Walk.Tick;

/** One thing about the way somebody walks that can be measured. Each gives numbers whose distribution is compared, never a single verdict. */
public enum Habit {
    VIEW_SPEED("degrees the view turns in a tick in which it turns"),
    REST("ticks the view stays put at a stretch"),
    REST_SHARE("share of the ticks in which the view stays put"),
    STROKE_TIME("ticks a turn takes, against what one so wide usually takes"),
    STROKE_PEAK("the fastest tick of a turn, against its mean"),
    STROKE_MIDDLE("when in a turn the fastest tick comes, 0 to 1"),
    PITCH("degrees the view points down"),
    ASIDE("degrees between the view and the way gone"),
    SPEED("blocks gone in a tick"),
    SPEED_CHANGE("change of that from one tick to the next"),
    WINDING("how much longer the way is than the straight line, over two seconds"),
    CORNER("blocks it takes to go round a corner"),
    HOP_SHARE("share of the ticks with the key for jumping held"),
    RUN_SHARE("share of the ticks faster than anybody walks");

    /** Less than this, in degrees, is a view at rest. A mouse moves it by 0.15 at the least at the usual setting. */
    private static final double STILL = 0.2;
    /** From this on, in degrees a tick, it is a stroke: as in tools/human-play/measure.py, where the law for how long they take comes from. */
    private static final double STROKE = 0.6;
    /** Blocks a tick. Nobody gets this fast without running, and 0.281 is a run on flat ground. The recordings do count the way run, but not every tick. */
    private static final double WALK = 0.25;
    private static final int WINDOW = 40, BEND = 20;

    public final String what;
    Habit(String what) { this.what = what; }

    /** The numbers for each habit from stretches of walking. */
    public static Map<Habit, double[]> of(List<List<Tick>> stretches) {
        Map<Habit, List<Double>> all = new EnumMap<>(Habit.class);
        for (Habit habit : values()) all.put(habit, new ArrayList<>());
        // A recorder may write the view down before or after the step it leads to. Whichever fits the steps better is meant.
        List<Double> before = new ArrayList<>(), after = new ArrayList<>();
        long ticks = 0, still = 0, jumps = 0, runs = 0;
        for (List<Tick> walk : stretches) {
            int n = walk.size() - 1;
            double[] turned = new double[n], speed = new double[n];
            for (int i = 0; i < n; i++) {
                Tick a = walk.get(i), b = walk.get(i + 1);
                double yaw = wrap(b.yaw() - a.yaw()) * Math.cos(Math.toRadians((a.pitch() + b.pitch()) / 2));
                turned[i] = Math.hypot(yaw, b.pitch() - a.pitch());
                speed[i] = Math.hypot(b.x() - a.x(), b.z() - a.z());
                ticks++;
                if (turned[i] < STILL) still++; else all.get(VIEW_SPEED).add(turned[i]);
                if (b.jump()) jumps++;
                if (speed[i] > WALK) runs++;
                all.get(PITCH).add(b.pitch());
                all.get(SPEED).add(speed[i]);
                if (i > 0) all.get(SPEED_CHANGE).add(Math.abs(speed[i] - speed[i - 1]));
                if (speed[i] > 0.1) { before.add(Math.abs(wrap(way(a, b) - a.yaw()))); after.add(Math.abs(wrap(way(a, b) - b.yaw()))); }
            }
            rests(turned, all.get(REST));
            strokes(walk, turned, all);
            for (int i = 0; i + WINDOW <= n; i += WINDOW) {
                double way = 0;
                for (int j = i; j < i + WINDOW; j++) way += speed[j];
                double line = Math.hypot(walk.get(i + WINDOW).x() - walk.get(i).x(), walk.get(i + WINDOW).z() - walk.get(i).z());
                if (way > 4) all.get(WINDING).add(Math.min(way / Math.max(line, 0.1) - 1, 3));
            }
            corners(walk, speed, all.get(CORNER));
        }
        all.put(ASIDE, sum(before) <= sum(after) ? before : after);
        if (ticks > 0) {
            all.get(REST_SHARE).add(still / (double) ticks);
            all.get(HOP_SHARE).add(jumps / (double) ticks);
            all.get(RUN_SHARE).add(runs / (double) ticks);
        }
        Map<Habit, double[]> made = new EnumMap<>(Habit.class);
        all.forEach((habit, list) -> made.put(habit, list.stream().mapToDouble(Double::doubleValue).sorted().toArray()));
        return made;
    }

    private static double sum(List<Double> list) { return list.stream().mapToDouble(Double::doubleValue).sum(); }

    private static void rests(double[] turned, List<Double> into) {
        for (int i = 0; i < turned.length; ) {
            int from = i;
            while (i < turned.length && turned[i] < STILL) i++;
            // What goes on beyond either end is not known.
            if (i > from && from > 0 && i < turned.length) into.add((double) (i - from));
            if (i == from) i++;
        }
    }

    private static void strokes(List<Tick> walk, double[] turned, Map<Habit, List<Double>> all) {
        for (int i = 0; i < turned.length; i++) {
            if (turned[i] <= STROKE) continue;
            int from = i;
            double way = 0, most = 0;
            int fastest = i;
            for (; i < turned.length && turned[i] > STROKE; i++) { way += turned[i]; if (turned[i] > most) { most = turned[i]; fastest = i; } }
            int long_ = i - from;
            if (from == 0 || i == turned.length || long_ < 3 || long_ > 40) continue;
            Tick a = walk.get(from), b = walk.get(i);
            double wide = Math.hypot(wrap(b.yaw() - a.yaw()) * Math.cos(Math.toRadians((a.pitch() + b.pitch()) / 2)), b.pitch() - a.pitch());
            // One that doubles back is two.
            if (wide < 6 || way / wide > 1.15) continue;
            all.get(STROKE_TIME).add(long_ / (-1.2 + 1.67 * Math.log(wide) / Math.log(2)));
            all.get(STROKE_PEAK).add(most * long_ / way);
            all.get(STROKE_MIDDLE).add((fastest - from + 0.5) / long_);
        }
    }

    /** Where the way turns by 45 degrees or more within a second: how many blocks the middle four fifths of that take. */
    private static void corners(List<Tick> walk, double[] speed, List<Double> into) {
        int n = speed.length;
        double[] way = new double[n - 2];
        for (int i = 0; i < way.length; i++) {
            Tick a = walk.get(i), b = walk.get(i + 3);
            double now = Math.hypot(b.x() - a.x(), b.z() - a.z()) < 0.1 ? i > 0 ? way[i - 1] : 0 : way(a, b);
            way[i] = i == 0 ? now : way[i - 1] + wrap(now - way[i - 1]);
        }
        for (int i = 0; i + BEND < way.length; i++) {
            if (Math.abs(way[i + BEND] - way[i]) < 45) continue;
            // The second in which most of it happens, and not the first in which enough does.
            while (i + BEND + 1 < way.length && Math.abs(way[i + BEND + 1] - way[i + 1]) > Math.abs(way[i + BEND] - way[i])) i++;
            double all = way[i + BEND] - way[i];
            if (Math.abs(all) > 180) continue;
            int from = -1, to = -1;
            for (int j = i; j <= i + BEND; j++) {
                double done = (way[j] - way[i]) / all;
                if (from < 0 && done > 0.1) from = j;
                if (to < 0 && done >= 0.9) to = j;
            }
            double far = 0;
            for (int j = from; j < to; j++) far += speed[j];
            into.add(far);
            i += BEND;
        }
    }

    private static double way(Tick a, Tick b) { return Math.toDegrees(Math.atan2(a.x() - b.x(), b.z() - a.z())); }
    static double wrap(double degrees) { return degrees - 360 * Math.round(degrees / 360); }
}
