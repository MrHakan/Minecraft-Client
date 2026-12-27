package me.mrhakan.agalarhack.services.nav;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import me.mrhakan.agalarhack.services.nav.Route.Step;

/**
 * How long the moves of a journey take against what the search priced them at, by kind of move.
 *
 * <p>A price that is wrong sends the search the wrong way, and a move that takes longer than it has to is where time is to be won. Which
 * of them matter is not to be guessed: it goes by how often a move is made as much as by how far off it is.
 */
final class MoveTimes {
    /** Moves of one kind: how many, what they were priced at and what they took, in ticks. */
    record Tally(String kind, int times, double priced, double taken) {
        double off() { return taken - priced; }
        private Tally and(double price, double ticks) { return new Tally(kind, times + 1, priced + price, taken + ticks); }
        @Override public String toString() {
            return String.format(java.util.Locale.ROOT, "%-16s %4d times, %5.1f ticks each, priced %5.1f, off by %+6.0f in all", kind, times, taken / times, priced / times, off());
        }
    }

    private final Map<String, Tally> tallies = new TreeMap<>();
    private int thinking;

    void clear() { tallies.clear(); thinking = 0; }

    /** A tick with no way to follow, because it is still being worked out. */
    void thought() { thinking++; }
    int thinking() { return thinking; }

    /**
     * Some steps have been made.
     *
     * @param first of the steps, and {@code last} of them, which were passed at once
     * @param ticks since the one before the first was
     */
    void passed(List<Step> steps, int first, int last, int ticks) {
        double priced = 0;
        for (int i = first; i <= last; i++) priced += steps.get(i).cost();
        // Several at once share the time as they share the price. Nobody saw where one ended and the next began.
        for (int i = first; i <= last; i++) {
            double price = steps.get(i).cost(), share = priced > 0 ? price / priced : 1.0 / (last - first + 1);
            tallies.compute(kind(steps.get(i - 1), steps.get(i)), (kind, tally) -> (tally == null ? new Tally(kind, 0, 0, 0) : tally).and(price, ticks * share));
        }
    }

    static String kind(Step from, Step to) {
        double up = to.floorY() - from.floorY();
        String kind = switch (to.move()) {
            case WALK -> up > 0.1 ? "stairs up" : up < -0.1 ? "stairs down" : from.x() != to.x() && from.z() != to.z() ? "corner" : "level";
            case JUMP -> "up";
            case DROP -> "down " + Math.min(4, from.y() - to.y());
            default -> to.move().name().toLowerCase(java.util.Locale.ROOT);
        };
        double plain = switch (to.move()) { case WALK -> 2 * Costs.SPRINT; case JUMP -> 3 * Costs.SPRINT; case DROP -> 3 * Costs.SPRINT + Costs.fall(from.y() - to.y()); default -> Double.MAX_VALUE; };
        return to.cost() > plain ? kind + ", with work" : kind;
    }

    /** The kinds of moves, those first that cost or save the most time in all. */
    List<Tally> worst() { return tallies.values().stream().sorted(Comparator.comparingDouble((Tally tally) -> -Math.abs(tally.off()))).toList(); }

    double priced() { return tallies.values().stream().mapToDouble(Tally::priced).sum(); }
    double taken() { return tallies.values().stream().mapToDouble(Tally::taken).sum(); }

    @Override public String toString() {
        StringBuilder all = new StringBuilder(String.format(java.util.Locale.ROOT, "%.0f ticks for what was priced at %.0f, and %d more to think", taken(), priced(), thinking));
        for (Tally tally : worst()) all.append("\n    ").append(tally);
        return all.toString();
    }
}
