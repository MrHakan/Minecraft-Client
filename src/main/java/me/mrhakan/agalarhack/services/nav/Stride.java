package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import me.mrhakan.agalarhack.services.nav.Route.Move;
import me.mrhakan.agalarhack.services.nav.Route.Step;

/**
 * Runs along a stretch of a route without losing the run to every step in it.
 *
 * <p>Taken one step at a time, a step up is a run at it, a jump and a landing, and a step down is a fall that is steered into the middle of a cell. A
 * person jumps three blocks before the step and lands beyond it, and leaves a ledge at full speed. Which jump does that is not a matter of rules: this
 * tries them. It lets a {@link Body} run on along the way in thought, for a good second, jumping in different ticks and cutting corners more or less, and takes whatever
 * gets furthest and ends well.
 *
 * <p>How far one has got is counted in what the search priced the way at, so a step up counts for more than a block on the level.
 */
final class Stride {
    /** How far ahead is thought, in ticks. Two jumps and a bit. */
    static final int AHEAD = 26;
    /** How many of the runs so far are thought on with in each tick. */
    private static final int WIDTH = 6;
    /** How far ahead on the way one aims, in blocks. The further, the more a corner is cut. */
    private static final double[] AIMS = { 1.6, 3, 5 };
    /** How far beside the way the feet may come down, and how far beside it they may be in the air. */
    private static final double BESIDE = 1.2;
    /** How much of what is left of a turn is made in a tick, more or less: what {@code Gaze} does on average in one of 45 degrees. It is 0.19 at 25 and 0.135 at 90. */
    static final double TURN = 0.16;
    /** What a good run gets through in a tick, in what the search counts. */
    private static final double RATE = 1.2;
    /** Whoever gets less done than this is not running. Stairs with a jump to every block are 0.7. */
    private static final double SLOWEST = 0.3;

    /** What the ground is like beside the way, and on it. */
    interface Ground {
        /** Whether one may be in a cell that the way does not go through. */
        boolean welcome(int x, int y, int z);
        /** Whether one may come down on what is under a cell, on the way or off it. Farmland does not take it. */
        default boolean lands(int x, int y, int z) { return true; }
        /** Whether so much as a corner of a foot in a cell sets something off. */
        default boolean touchy(int x, int y, int z) { return false; }
    }

    /** One tick of a run: where the body is going to be after it, where it aims, whether it jumps and whether it lets itself fall short. */
    record Tick(double x, double y, double z, double aimX, double aimZ, boolean jump, boolean ease, boolean grounded) { }

    /** Having got somewhere, with the feet on the ground. */
    private static final class Run {
        Body body;
        double at, facing;
        int ticks;
        Run before;
        /** What was done since the one before. */
        List<Tick> made = List.of();
    }

    private final List<Step> steps;
    /** Where on the way each step is, in blocks, and what it takes to get there. */
    private final double[] far, price;
    /** The line that is run along: through the middle of every step, or as far beside it as one feels like where there is room. */
    private final double[] lineX, lineZ;
    private final Ground ground;

    /** @param steps of the way that can be run, beginning with the one that was made last */
    Stride(List<Step> steps, Ground ground) { this(steps, ground, Whim.NONE); }

    /** @param whim how far beside the way to run */
    Stride(List<Step> steps, Ground ground, Whim whim) {
        this.steps = steps;
        this.ground = ground;
        lineX = new double[steps.size()];
        lineZ = new double[steps.size()];
        lay(whim);
        far = new double[steps.size()];
        price = new double[steps.size()];
        for (int i = 1; i < steps.size(); i++) {
            Step from = steps.get(i - 1), to = steps.get(i);
            far[i] = far[i - 1] + Math.max(Math.hypot(lineX[i] - lineX[i - 1], lineZ[i] - lineZ[i - 1]), 0.1);
            price[i] = price[i - 1] + Math.max(to.cost(), 1);
        }
    }

    /** Lays the line as far beside the way as one feels like and there is room, and gets there and back little by little: from one step to the next it may not jump from side to side. */
    private void lay(Whim whim) {
        int n = steps.size();
        double[] share = new double[n];
        for (int i = 0; i < n; i++) {
            Step step = steps.get(i);
            double x = step.x() + 0.5, z = step.z() + 0.5, east = whim.x(x, z), south = whim.z(x, z);
            if (east != 0 || south != 0) while (share[i] < 0.99 && roomy(step, x + east * (share[i] + EASE), z + south * (share[i] + EASE))) share[i] += EASE;
        }
        for (int i = 1; i < n; i++) share[i] = Math.min(share[i], share[i - 1] + EASE);
        for (int i = n - 2; i >= 0; i--) share[i] = Math.min(share[i], share[i + 1] + EASE);
        for (int i = 0; i < n; i++) {
            double x = steps.get(i).x() + 0.5, z = steps.get(i).z() + 0.5;
            lineX[i] = x + whim.x(x, z) * share[i];
            lineZ[i] = z + whim.z(x, z) * share[i];
        }
    }
    /** By how much of a whim one more or less is given in to from one step to the next. */
    static final double EASE = 0.34;

    /** Whether the whole of the body has as good a place there as on the way itself. */
    private boolean roomy(Step step, double x, double z) {
        for (int corner = 0; corner < 4; corner++) {
            int cx = (int) Math.floor(x + ((corner & 1) == 0 ? -0.3 : 0.3)), cz = (int) Math.floor(z + ((corner & 2) == 0 ? -0.3 : 0.3));
            if (cx == step.x() && cz == step.z() || bears(cx, step.y(), cz)) continue;
            // On a hillside the ground beside the way is a step higher, and nobody keeps clear of that.
            if (!bears(cx, step.y() + 1, cz)) return false;
        }
        return true;
    }

    private boolean bears(int x, int y, int z) { return ground.welcome(x, y, z) && ground.lands(x, y, z) && !ground.touchy(x, y, z); }

    /** Whether a step can be run at all: nothing to be dug, opened, built or swum. The ground has to be looked at besides. */
    static boolean runs(Step from, Step to) {
        double across = Math.hypot(to.x() - from.x(), to.z() - from.z());
        return across > 0.5 && across < 1.5 && (to.move() == Move.WALK || to.move() == Move.JUMP || to.move() == Move.DROP && from.y() - to.y() <= 3);
    }

    double length() { return far[far.length - 1]; }

    /** The last of the steps that somebody who is here has behind them. */
    int passed(double x, double z) {
        double at = along(x, z, 0, length());
        int i = 0;
        while (i + 1 < far.length && far[i + 1] <= at + 0.2) i++;
        return i;
    }

    /**
     * The run that gets furthest.
     *
     * @param facing where one looks, in degrees
     * @param lively whether to jump for speed as well, and not only up a step
     * @return tick by tick, or an empty list when none ends well
     */
    List<Tick> best(Body body, float facing, boolean lively) {
        Run best = null;
        Map<Run, Boolean> tried = new IdentityHashMap<>();
        double most = 0, end = far[far.length - 1], start = along(body.x, body.z, 0, end);
        for (double aim : AIMS) {
            // Everything that stands somewhere after so many ticks. A jump goes straight to where it comes down.
            List<List<Run>> after = new ArrayList<>();
            for (int i = 0; i <= AHEAD; i++) after.add(new ArrayList<>());
            Run first = new Run();
            first.body = body.copy();
            first.at = start;
            first.facing = facing;
            after.getFirst().add(first);
            List<Run> last = new ArrayList<>();
            for (int tick = 0; tick < AHEAD; tick++) for (Run run : thinned(after.get(tick))) {
                boolean jumps = run.body.grounded && (lively || climbs(run.at));
                for (int how = 0; how < (jumps ? 2 : 1); how++) {
                    Run next = on(run, aim, how == 1, false);
                    // Too far or beside it. Let go of the keys once in the air, and it comes down shorter.
                    if (next == null && (how == 1 || !run.body.grounded)) next = on(run, aim, how == 1, true);
                    if (next == null) continue;
                    if (next.ticks >= AHEAD || next.at >= end - 0.05) last.add(next); else after.get(next.ticks).add(next);
                }
            }
            last.sort((one, other) -> Double.compare(worth(other), worth(one)));
            for (Run run : last) {
                if (best != null && worth(run) <= most + 1e-6) break;
                if (endsWell(run) && forgives(run, body, facing, tried)) { best = run; most = worth(run); break; }
            }
        }
        // Against a wall every run is as good as the next. One step at a time, with care, there may be a way.
        if (best == null || paid(best.at) - paid(start) < SLOWEST * best.ticks) return List.of();
        List<List<Tick>> made = new ArrayList<>();
        for (Run run = best; run != null; run = run.before) made.addFirst(run.made);
        return made.stream().flatMap(List::stream).toList();
    }

    /** The best of the runs, but not the same one over and over: two that have come as far in the same way are one. */
    private List<Run> thinned(List<Run> runs) {
        if (runs.size() < 2) return runs;
        runs.sort((one, other) -> Double.compare(worth(other), worth(one)));
        List<Run> kept = new ArrayList<>();
        for (Run run : runs) {
            boolean another = true;
            for (Run one : kept) if (Math.abs(one.at - run.at) < 0.04 && Math.abs(one.body.y - run.body.y) < 0.04 && Math.abs(one.body.speed() - run.body.speed()) < 0.01) { another = false; break; }
            if (another) kept.add(run);
            if (kept.size() == WIDTH) break;
        }
        return kept;
    }

    /** How good a run is, whenever it ended: what it has got through, with a little for the speed it has, less what the time beyond the others would have brought. */
    private double worth(Run run) { return paid(run.at) + 4 * run.body.speed() - RATE * run.ticks; }

    /** What has been paid for by the time one is this far. */
    private double paid(double at) {
        int i = 1;
        while (i < far.length - 1 && far[i] < at) i++;
        return price[i - 1] + (price[i] - price[i - 1]) * Math.clamp((at - far[i - 1]) / (far[i] - far[i - 1]), 0, 1);
    }

    /** Whether there is a step up within the length of a jump. */
    private boolean climbs(double at) {
        for (int i = 1; i < far.length && far[i] < at + 4; i++) if (far[i] > at && steps.get(i).floorY() - steps.get(i - 1).floorY() > 0.6) return true;
        return false;
    }

    /** One tick on along the ground, or through the air to where the feet come down. Null when that is no good. */
    private Run on(Run run, double aim, boolean jump, boolean ease) {
        Body body = run.body.copy();
        List<Tick> made = new ArrayList<>(jump ? 14 : 1);
        double at = run.at, facing = run.facing, end = far[far.length - 1], hurt = body.hurt;
        do {
            double[] to = point(Math.min(at + aim, end));
            boolean leaps = jump && made.isEmpty(), eases = ease && !leaps && !body.grounded;
            facing = facing + wrap(way(body, to) - facing) * TURN;
            body.tick(keys(body, facing, to, leaps, eases));
            if (body.hurt > hurt || body.wet) return null;
            at = along(body.x, body.z, at - 0.5, at + 2.5);
            double[] beside = point(at);
            if (Math.hypot(body.x - beside[0], body.z - beside[1]) > BESIDE || body.y < floor(at) - 1.3) return null;
            made.add(new Tick(body.x, body.y, body.z, to[0], to[1], leaps, eases, body.grounded));
        } while (!body.grounded && made.size() < 40);
        if (!body.grounded || !stands(body, at) || made.size() > 1 && !ground.lands(body.footX, (int) Math.floor(body.y + 0.01), body.footZ)) return null;
        Run next = new Run();
        next.body = body;
        next.at = at;
        next.facing = facing;
        next.ticks = run.ticks + made.size();
        next.before = run;
        next.made = made;
        return next;
    }

    private static double way(Body body, double[] to) { return Math.toDegrees(Math.atan2(-(to[0] - body.x), to[1] - body.z)); }

    /** The keys that go nearest to a point for somebody who looks another way: they go in eighths of a turn. */
    static Body.Keys keys(Body body, double facing, double[] to, boolean jump, boolean ease) {
        int eighth = Math.floorMod(Math.round(wrap(way(body, to) - facing) / 45), 8);
        int forward = eighth == 0 || eighth == 1 || eighth == 7 ? 1 : eighth >= 3 && eighth <= 5 ? -1 : 0, left = eighth >= 1 && eighth <= 3 ? -1 : eighth >= 5 ? 1 : 0;
        return ease ? new Body.Keys((float) facing, 0, 0, false, false, false) : new Body.Keys((float) facing, forward, left, jump, false, forward > 0);
    }

    /** The lowest that the way goes about here. */
    private double floor(double at) {
        double lowest = Double.MAX_VALUE;
        for (int i = 0; i < far.length; i++) if (Math.abs(far[i] - at) < 1.8) lowest = Math.min(lowest, steps.get(i).floorY());
        return lowest;
    }

    /** Whether any of somebody's feet is on what gives way or goes off. */
    static boolean touches(Ground ground, Body body) {
        int y = (int) Math.floor(body.y + 0.01);
        for (int corner = 0; corner < 4; corner++)
            if (ground.touchy((int) Math.floor(body.x + ((corner & 1) == 0 ? -0.3 : 0.3)), y, (int) Math.floor(body.z + ((corner & 2) == 0 ? -0.3 : 0.3)))) return true;
        return false;
    }

    /**
     * Lets go of everything and crouches until standing still. False when that treads on something on the way: from a landing right in front of a trap there is
     * no other way to go on, however well the landing itself was chosen.
     */
    static boolean stopsClear(Ground ground, Body body, double facing) {
        Body.Keys brake = new Body.Keys((float) facing, 0, 0, false, true, false);
        for (int i = 0; i < 10 && !body.wet; i++) {
            body.tick(brake);
            if (body.grounded && touches(ground, body)) return false;
            if (body.grounded && body.speed() < 0.01) break;
        }
        return true;
    }

    private boolean stands(Body body, double at) {
        // Near an edge what holds one up is not what is under the middle.
        int x = body.footX, y = (int) Math.floor(body.y + 0.01), z = body.footZ;
        if (touches(ground, body)) return false;
        for (int i = 0; i < far.length; i++) if (steps.get(i).x() == x && steps.get(i).z() == z && Math.abs(steps.get(i).floorY() - body.y) < 0.6) return true;
        return ground.welcome(x, y, z);
    }

    /** Whether the run can be stopped after this without harm, wherever in it one is. */
    private boolean endsWell(Run run) {
        Body body = run.body.copy();
        double hurt = body.hurt;
        double floor = body.y;
        return stopsClear(ground, body, run.facing) && body.hurt == hurt && !body.wet && body.y > floor - 1.3;
    }

    /**
     * Whether a run still ends well when the view comes round sooner or later than was thought, or to one side of it. It never comes round exactly so, and from the top of a wall
     * a few degrees decide whether one comes down on it. Only as far as the feet are next down is looked at: there it is thought out anew.
     */
    private boolean forgives(Run run, Body from, double facing, Map<Run, Boolean> tried) {
        List<Run> way = new ArrayList<>();
        for (Run one = run; one.before != null; one = one.before) way.addFirst(one);
        int legs = 0;
        while (legs < way.size() - 1 && way.get(legs).ticks < AFRESH) legs++;
        if (way.isEmpty()) return true;
        List<Tick> made = way.subList(0, legs + 1).stream().flatMap(one -> one.made.stream()).toList();
        double at = way.get(legs).at;
        return tried.computeIfAbsent(way.get(legs), one -> {
            for (double[] other : OTHERWISE) if (!bears(made, from.copy(), facing + other[1], other[0], at)) return false;
            return true;
        });
    }
    /** After so many ticks a run is thought out anew, as soon as the feet are down. */
    private static final int AFRESH = 4;
    /** How it may go instead: how much of a turn is made in a tick, and how many degrees beside where one thinks one looks. */
    private static final double[][] OTHERWISE = { { TURN * 0.4, 0 }, { TURN * 1.6, 0 }, { TURN * 0.7, 10 }, { TURN * 0.7, -10 } };

    /** One tick of a run for a body that is not quite where it was thought to be. Beyond the end of the run it goes on as it was. Returns where it then looks. */
    private static double act(Body body, double facing, List<Tick> made, int i, double turn) {
        Tick tick = made.get(Math.min(i, made.size() - 1));
        double[] to = { tick.aimX, tick.aimZ };
        facing += wrap(way(body, to) - facing) * turn;
        body.tick(keys(body, facing, to, tick.jump && i < made.size(), tick.ease));
        return facing;
    }

    /** What becomes of a body in the air that carries on with a run, from the tick with that number on, until its feet are down and it has come to a stop. */
    static Body comesDown(Body body, double facing, List<Tick> made, int from) {
        for (int i = from; !body.grounded && !body.wet && i < from + 40; i++) facing = act(body, facing, made, i, TURN);
        return body.grounded ? body.coast(new Body.Keys((float) facing, 0, 0, false, true, false), 10) : body;
    }

    private boolean bears(List<Tick> made, Body body, double facing, double turn, double at) {
        double hurt = body.hurt, lowest = Math.min(body.y, floor(at)) - 1.3;
        for (int i = 0; i < made.size() || !body.grounded && i < 40; i++) {
            facing = act(body, facing, made, i, turn);
            if (body.hurt > hurt || body.wet || body.y < lowest || body.grounded && touches(ground, body)) return false;
        }
        return stopsClear(ground, body, facing) && body.hurt == hurt && !body.wet && body.y >= lowest;
    }

    /** How far along the way a place is, looked for between two others. */
    private double along(double x, double z, double from, double to) {
        double nearest = Double.MAX_VALUE, at = from;
        for (int i = 1; i < far.length; i++) {
            if (far[i] < from || far[i - 1] > to) continue;
            double ax = lineX[i - 1], az = lineZ[i - 1], dx = lineX[i] - ax, dz = lineZ[i] - az;
            double share = Math.clamp(((x - ax) * dx + (z - az) * dz) / Math.max(dx * dx + dz * dz, 1e-6), 0, 1), off = Math.hypot(x - ax - dx * share, z - az - dz * share);
            if (off < nearest - 1e-9) { nearest = off; at = far[i - 1] + (far[i] - far[i - 1]) * share; }
        }
        return at;
    }

    private double[] point(double at) {
        int i = 1;
        while (i < far.length - 1 && far[i] < at) i++;
        double share = Math.clamp((at - far[i - 1]) / (far[i] - far[i - 1]), 0, 1);
        return new double[] { lineX[i - 1] + (lineX[i] - lineX[i - 1]) * share, lineZ[i - 1] + (lineZ[i] - lineZ[i - 1]) * share };
    }

    private static double wrap(double degrees) { return degrees - 360 * Math.round(degrees / 360); }
}
