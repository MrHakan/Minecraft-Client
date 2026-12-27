package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * How long moves take against what the search says they do, by kind of move. The price list ({@link Costs}) and the legs
 * ({@link Navigator}) are two pieces of code that have to agree, and this is what notices when they do not.
 *
 * <p>The idea of holding every move against its price is that of soprano, a fork of Baritone. Free of Minecraft types.
 */
public final class Timing {
    /** One kind of move: how often, what it was priced at and what it took, in ticks all told. */
    public record Line(String kind, int times, double planned, double taken) {
        /** Ticks lost to the price being wrong, all told. Below zero when it was quicker than thought. */
        public double lost() { return taken - planned; }
        @Override public String toString() {
            return String.format(Locale.ROOT, "%-14s %5d times  planned %5.1f  took %5.1f  %+7.0f ticks in all", kind, times, planned / times, taken / times, lost());
        }
    }

    private static final class Sum { int times; double planned, taken; }

    private final Map<String, Sum> sums = new TreeMap<>();
    private int left;

    /** What a step is counted as. */
    static String kind(Route.Step from, Route.Step to) {
        int down = from.y() - to.y();
        boolean aslant = from.x() != to.x() && from.z() != to.z();
        return switch (to.move()) {
            case DROP -> "DROP " + (down > 3 ? "4+" : down) + (aslant ? " aslant" : "");
            case WALK -> down != 0 || from.rise() != to.rise() ? "WALK uneven" : aslant ? "WALK aslant" : "WALK";
            case JUMP, LEAP, SWIM -> to.move() + (aslant ? " aslant" : "");
            default -> to.move().name();
        };
    }

    /**
     * Counts steps that have just been made, all of them in so many ticks. Whoever cuts a corner is past several at once, and
     * then each gets its share by price: which of them took how long cannot be told.
     *
     * @param steps the step they began from, and then the ones made
     */
    void made(List<Route.Step> steps, int ticks) {
        double planned = 0;
        for (Route.Step step : steps.subList(1, steps.size())) planned += step.cost();
        if (planned <= 0) return;
        for (int i = 1; i < steps.size(); i++) {
            Sum sum = sums.computeIfAbsent(kind(steps.get(i - 1), steps.get(i)), kind -> new Sum());
            sum.times++;
            sum.planned += steps.get(i).cost();
            sum.taken += ticks * steps.get(i).cost() / planned;
        }
    }

    /** Steps during which something else went on, such as digging or getting out of the way. They say nothing about the price. */
    void leftOut(int steps) { left += steps; }
    public int leftOut() { return left; }

    /** All kinds, those first by which the most time was lost or won. */
    public List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        sums.forEach((kind, sum) -> lines.add(new Line(kind, sum.times, sum.planned, sum.taken)));
        lines.sort(Comparator.comparingDouble((Line line) -> -Math.abs(line.lost())));
        return lines;
    }

    public void forget() { sums.clear(); left = 0; }
}
