package me.mrhakan.agalarhack.ui.hud;

import java.util.Objects;
import java.util.function.ToIntFunction;

/** Small text-fitting helpers shared by HUD components. */
public final class HudText {
    @FunctionalInterface
    public interface PrefixByWidth {
        String apply(String text, int maximumWidth);
    }

    private static final String ELLIPSIS = "…";

    private HudText() { }

    /** What the parts of a long line are separated by. */
    private static final String PART = " | ";
    /** What stands between two parts once the line is broken: a bar after a single letter would look like the start of a list. */
    private static final String BROKEN = "  ";
    /** Stands in for a space at which a line must not be broken. */
    private static final String TIED = "\u0001";

    /**
     * Breaks a line so that none is wider than it may be: between two of its parts if it has any, and between two words of
     * a part that is too wide by itself. A single word stays whole, and so do numbers with slashes between them.
     */
    public static java.util.List<String> parts(String text, int maximumWidth, ToIntFunction<String> measure) {
        if (measure.applyAsInt(text) <= maximumWidth) return java.util.List.of(text);
        java.util.List<String> lines = new java.util.ArrayList<>();
        for (String line : joined(text, PART, maximumWidth, measure)) {
            if (measure.applyAsInt(line) <= maximumWidth) lines.add(line);
            else {
                // Coordinates belong together, whatever they take, and so does a label with what follows it.
                String bound = line.replace(" / ", TIED + "/" + TIED).replace(": ", ":" + TIED);
                for (String words : joined(bound, " ", maximumWidth, value -> measure.applyAsInt(value.replace(TIED, " ")))) lines.add(words.replace(TIED, " "));
            }
        }
        return lines;
    }

    /** As many of the pieces between separators to a line as fit on it. */
    private static java.util.List<String> joined(String text, String separator, int maximumWidth, ToIntFunction<String> measure) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        String line = "";
        for (String piece : text.split(java.util.regex.Pattern.quote(separator))) {
            String longer = line.isEmpty() ? piece : line + (separator.equals(PART) ? BROKEN : separator) + piece;
            if (!line.isEmpty() && measure.applyAsInt(longer) > maximumWidth) {
                lines.add(line);
                line = piece;
            } else line = longer;
        }
        lines.add(line);
        return lines;
    }

    /**
     * Returns the original text when it fits, otherwise uses the caller's width-aware
     * substring operation once and appends an ellipsis if that marker fits.
     */
    public static String fitWithEllipsis(String text, int maximumWidth, ToIntFunction<String> measure,
                                         PrefixByWidth prefixByWidth) {
        if (text == null || text.isEmpty() || maximumWidth <= 0) return "";
        Objects.requireNonNull(measure, "measure");
        Objects.requireNonNull(prefixByWidth, "prefixByWidth");
        if (measure.applyAsInt(text) <= maximumWidth) return text;

        int ellipsisWidth = measure.applyAsInt(ELLIPSIS);
        if (ellipsisWidth > maximumWidth) return "";
        String prefix = prefixByWidth.apply(text, Math.max(0, maximumWidth - ellipsisWidth));
        if (prefix == null) prefix = "";
        String candidate = prefix + ELLIPSIS;
        return measure.applyAsInt(candidate) <= maximumWidth ? candidate : ELLIPSIS;
    }
}
