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

    /**
     * Breaks a line where one of its parts ends, so that no line is wider than it may be. A part that is wider by itself
     * stays whole: half a coordinate is worse than one that reaches too far.
     */
    public static java.util.List<String> parts(String text, int maximumWidth, ToIntFunction<String> measure) {
        if (text.indexOf(PART) < 0 || measure.applyAsInt(text) <= maximumWidth) return java.util.List.of(text);
        java.util.List<String> lines = new java.util.ArrayList<>();
        String line = "";
        for (String part : text.split(java.util.regex.Pattern.quote(PART))) {
            String longer = line.isEmpty() ? part : line + PART + part;
            if (!line.isEmpty() && measure.applyAsInt(longer) > maximumWidth) {
                lines.add(line);
                line = part;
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
