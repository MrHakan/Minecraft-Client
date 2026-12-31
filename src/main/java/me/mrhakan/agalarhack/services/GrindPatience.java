package me.mrhakan.agalarhack.services;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * How often AutoGrind tries again after a pause. A trouble that comes back {@value #TRIES} times with nothing got done in
 * between is left to the player.
 *
 * <p>Two pauses are the same trouble when they differ in nothing but numbers: "no animals within 160 blocks" is no other
 * trouble for having been noticed somewhere else. Whether anything has been done shows in what the task counts, 3/8 being
 * further than 2/8.
 */
final class GrindPatience {
    static final int TRIES = 5;
    private static final Pattern NUMBER = Pattern.compile("-?\\d+"), COUNT = Pattern.compile("\\d+/\\d+");

    /** Two troubles may take turns, so every one of them is counted by itself. */
    private final Map<String, Integer> tried = new HashMap<>();
    private String trouble;
    private List<String> done = List.of();

    /**
     * Takes note of what it waits for. May be told so every tick.
     *
     * @param task what it was doing, with its counts
     * @return true when that is another trouble than the last one, or the same after something has been done
     */
    boolean meets(String reason, String task) {
        String now = NUMBER.matcher(String.valueOf(reason)).replaceAll("#");
        List<String> counts = COUNT.matcher(String.valueOf(task)).results().map(MatchResult::group).toList();
        boolean further = !counts.equals(done);
        if (further) { tried.clear(); done = counts; }
        boolean other = !now.equals(trouble);
        trouble = now;
        return further || other;
    }

    /** Counts one more try at what it met last. */
    void tryAgain() { tried.merge(trouble, 1, Integer::sum); }

    boolean left() { return trouble == null || tried.getOrDefault(trouble, 0) < TRIES; }

    /** Something got done, or the player says so. */
    void anew() { tried.clear(); trouble = null; }
}
