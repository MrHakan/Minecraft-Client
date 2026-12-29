package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Text matching for chat mentions and client-side filtering.
 *
 * <p>Matching is whole-word and case-insensitive, because a substring match on a player name fires
 * on half the server: "Sam" would match "Samantha" and "flotsam". Patterns are bounded and free of
 * regular expressions, so a pasted pattern cannot become a pathological match.
 *
 * <p>Free of Minecraft types so the rules are unit tested directly.
 */
public final class ChatMatcher {
    private ChatMatcher() { }

    public static final int MAX_PATTERNS = 32;
    public static final int MAX_PATTERN_LENGTH = 64;

    /** Splits a comma or newline separated list into bounded, lower-cased terms. */
    public static Set<String> parse(String raw) {
        Set<String> terms = new LinkedHashSet<>();
        if (raw == null || raw.isBlank()) return terms;
        for (String part : raw.split("[,\\n]")) {
            String term = part.trim().toLowerCase(Locale.ROOT);
            if (term.isEmpty() || term.length() > MAX_PATTERN_LENGTH) continue;
            terms.add(term);
            if (terms.size() >= MAX_PATTERNS) break;
        }
        return terms;
    }

    /** One run of a message, and whether a term matched it. */
    public record Segment(String text, boolean matched) { }

    /**
     * Where {@code term} next appears as a whole word, or -1.
     *
     * <p>A word boundary here is anything that is not a letter, digit or underscore, which keeps
     * player names intact while still matching them next to punctuation.
     *
     * <p>Both the "is this about me" test and the inline highlighting read this, so a change to what
     * counts as a word cannot make the marker and the colouring disagree.
     */
    public static int indexOfWord(String message, String term, int from) {
        if (message == null || term == null || term.isEmpty()) return -1;
        // Matched against the message itself rather than a lowercased copy of it, so the index that
        // comes back addresses the string the caller is going to slice. Lowercasing can change a
        // string's length - a Turkish capital I with a dot becomes two characters - and this used to
        // search the longer copy and cut the original with the result, which threw out of bounds and
        // took every decoration on that line with it.
        int at = Math.max(0, from);
        int last = message.length() - term.length();
        while (at <= last) {
            if (message.regionMatches(true, at, term, 0, term.length())) {
                boolean startOk = at == 0 || !isWordCharacter(message.charAt(at - 1));
                int end = at + term.length();
                boolean endOk = end >= message.length() || !isWordCharacter(message.charAt(end));
                if (startOk && endOk) return at;
            }
            at++;
        }
        return -1;
    }

    /** Whether {@code message} contains {@code term} as a whole word. */
    public static boolean containsWord(String message, String term) {
        return indexOfWord(message, term, 0) >= 0;
    }

    /** Behind a name: a rank in brackets perhaps, then one of the signs servers put between who speaks and what is said. */
    private static final Pattern SPEAKS = Pattern.compile("(?:\\s?[\\[({<][^\\])}>]{0,24}[\\])}>])*\\s?[^\\p{L}\\p{N}\\s]{0,2}[:>\u00bb\u203a\u27a4\u279c\u2192](?=\\s|$)");

    /**
     * Which of these players says this line, or null when none of them seems to.
     *
     * <p>Every server has a format of its own, with ranks and worlds in front of the name. What they have in common is a
     * sign behind it. With two names in front of that sign, as in "Sam to Bob: hi", it is the first who speaks.
     */
    public static String speaker(String message, Collection<String> names) {
        if (message == null || names == null) return null;
        Matcher sign = SPEAKS.matcher(message);
        int said = Integer.MAX_VALUE;
        for (String name : names) {
            for (int at = indexOfWord(message, name, 0); at >= 0 && at < said; at = indexOfWord(message, name, at + 1)) {
                if (sign.region(at + name.length(), message.length()).lookingAt()) said = at;
            }
        }
        String first = null;
        int at = said == Integer.MAX_VALUE ? -1 : said;
        for (String name : names) {
            int where = at < 0 ? -1 : indexOfWord(message, name, 0);
            if (where >= 0 && where <= at) { at = where; first = name; }
        }
        return first;
    }

    /**
     * Splits a message into alternating plain and matched runs, in order and losing nothing.
     *
     * <p>Where two terms match at the same place the longer one wins, so listing both "sam" and
     * "sammy" highlights the whole of a "sammy" rather than three of its letters.
     */
    public static List<Segment> highlight(String message, Set<String> terms) {
        if (message == null || message.isEmpty()) return List.of();
        if (terms == null || terms.isEmpty()) return List.of(new Segment(message, false));
        List<Segment> segments = new ArrayList<>();
        int cursor = 0;
        while (cursor < message.length()) {
            int bestAt = -1;
            int bestLength = 0;
            for (String term : terms) {
                int at = indexOfWord(message, term, cursor);
                if (at < 0) continue;
                if (bestAt < 0 || at < bestAt || (at == bestAt && term.length() > bestLength)) {
                    bestAt = at;
                    bestLength = term.length();
                }
            }
            if (bestAt < 0) {
                segments.add(new Segment(message.substring(cursor), false));
                break;
            }
            if (bestAt > cursor) segments.add(new Segment(message.substring(cursor, bestAt), false));
            segments.add(new Segment(message.substring(bestAt, bestAt + bestLength), true));
            cursor = bestAt + bestLength;
        }
        return List.copyOf(segments);
    }

    /** True when any term appears as a whole word. */
    public static boolean containsAny(String message, Set<String> terms) {
        if (message == null || terms == null) return false;
        for (String term : terms) {
            if (containsWord(message, term)) return true;
        }
        return false;
    }

    /**
     * Whether a message should be hidden.
     *
     * <p>Filtering uses plain substring containment rather than whole-word matching, because a
     * filter is normally aimed at a phrase or a spam fragment rather than a name.
     */
    public static boolean filtered(String message, Set<String> patterns) {
        if (message == null || patterns == null || patterns.isEmpty()) return false;
        String haystack = message.toLowerCase(Locale.ROOT);
        for (String pattern : patterns) {
            if (!pattern.isEmpty() && haystack.contains(pattern)) return true;
        }
        return false;
    }

    private static boolean isWordCharacter(char character) {
        return Character.isLetterOrDigit(character) || character == '_';
    }
}
