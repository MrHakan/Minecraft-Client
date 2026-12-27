package me.mrhakan.agalarhack.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Where the panels of the columns menu go while nobody has moved them: stacked so that every column is
 * about as full as the next, instead of one row of them over another with half a screen empty beside it.
 */
final class ColumnPlan {
    /** Fewer lines than these are no list any more. */
    private static final int LEAST = 3;

    /** @param rows how many of its lines a panel shows */
    record Spot(int column, int y, int rows) { }

    private ColumnPlan() { }

    /**
     * @param lines how many lines each panel has
     * @param height what a column may take
     * @param title the height of a title, {@code line} that of a line and {@code gap} what lies between two panels
     */
    static List<Spot> stack(List<Integer> lines, int columns, int height, int title, int line, int gap) {
        int count = lines.size(), across = Math.clamp(columns, 1, Math.max(1, count));
        List<List<Integer>> stacks = new ArrayList<>();
        for (int i = 0; i < across; i++) stacks.add(new ArrayList<>());
        int[] load = new int[across];
        // The longest first, each to the emptiest column: the short ones fill up what is left.
        List<Integer> order = IntStream.range(0, count).boxed().sorted(Comparator.comparingInt((Integer i) -> -lines.get(i))).toList();
        for (int panel : order) {
            int emptiest = 0;
            for (int i = 1; i < across; i++) if (load[i] < load[emptiest]) emptiest = i;
            stacks.get(emptiest).add(panel);
            load[emptiest] += lines.get(panel) + 2;
        }
        // Read from left to right they are in their own order again, by the first of each column.
        for (List<Integer> stack : stacks) stack.sort(null);
        stacks.removeIf(List::isEmpty);
        stacks.sort(Comparator.comparingInt(List::getFirst));
        Spot[] spots = new Spot[count];
        for (int column = 0; column < stacks.size(); column++) {
            List<Integer> stack = stacks.get(column);
            int room = Math.max(stack.size(), (height - stack.size() * title - (stack.size() - 1) * gap) / line);
            int[] rows = share(stack.stream().mapToInt(lines::get).toArray(), room);
            int y = 0;
            for (int i = 0; i < stack.size(); i++) {
                spots[stack.get(i)] = new Spot(column, y, rows[i]);
                y += title + rows[i] * line + gap;
            }
        }
        return List.of(spots);
    }

    /** Divides room among lists by their length, nobody getting more than it needs, nor next to nothing. */
    static int[] share(int[] wanted, int room) {
        int[] given = new int[wanted.length];
        int total = IntStream.of(wanted).sum();
        if (total <= room) return wanted.clone();
        int left = room;
        for (int i = 0; i < wanted.length; i++) {
            given[i] = Math.min(wanted[i], Math.max(Math.min(LEAST, room / wanted.length), (int) ((long) wanted[i] * room / total)));
            left -= given[i];
        }
        while (left != 0) {
            int most = 0;
            // What is over goes to whoever is shortest of it, and what is missing comes from the longest.
            for (int i = 1; i < wanted.length; i++) if (left > 0 ? wanted[i] - given[i] > wanted[most] - given[most] : given[i] > given[most]) most = i;
            if (left > 0) { given[most]++; left--; }
            else { given[most]--; left++; }
        }
        return given;
    }
}
