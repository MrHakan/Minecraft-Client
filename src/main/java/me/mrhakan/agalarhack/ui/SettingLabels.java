package me.mrhakan.agalarhack.ui;

import java.util.Locale;
import me.mrhakan.agalarhack.managers.Settings;
import me.mrhakan.agalarhack.managers.Settings.SettingSpec;
import me.mrhakan.agalarhack.managers.Settings.SettingType;
import me.mrhakan.agalarhack.ui.components.NumberSlider;

/** Turns the names settings are stored and typed under into the ones a person reads. */
public final class SettingLabels {
    private static final java.util.Set<String> ACRONYMS = java.util.Set.of("hud", "fov", "esp", "xp", "hp", "tps", "fps");

    private SettingLabels() { }

    /** "maxYawStep" becomes "Max yaw step"; runs of capitals such as "FOV" are kept. */
    public static String humanize(String name) {
        if (name == null || name.isBlank()) return "";
        StringBuilder out = new StringBuilder(name.length() + 6);
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '_' || c == '-') { out.append(' '); continue; }
            boolean upper = Character.isUpperCase(c);
            boolean afterLower = i > 0 && !Character.isUpperCase(name.charAt(i - 1));
            boolean beforeLower = i + 1 < name.length() && Character.isLowerCase(name.charAt(i + 1));
            boolean word = i > 0 && upper && (afterLower || beforeLower);
            if (word && out.charAt(out.length() - 1) != ' ') out.append(' ');
            out.append(upper && word && (beforeLower || i + 1 == name.length()) ? Character.toLowerCase(c) : c);
        }
        String[] words = out.toString().split(" ");
        for (int i = 0; i < words.length; i++) {
            if (ACRONYMS.contains(words[i].toLowerCase(Locale.ROOT))) words[i] = words[i].toUpperCase(Locale.ROOT);
        }
        String text = String.join(" ", words);
        return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }

    /** A stored value as it is shown and typed: "3" for the number 3.0. */
    public static String value(Object value) {
        return value instanceof Number number && Double.isFinite(number.doubleValue())
                ? NumberSlider.format(number.doubleValue()) : String.valueOf(value);
    }

    public static double number(Object value) { return value instanceof Number number ? number.doubleValue() : 0; }

    /** Whether a setting is a number between two known ends, which is what makes it a slider. */
    public static boolean ranged(SettingSpec spec) {
        return spec.getType() == SettingType.NUMBER && spec.getMin() != null && spec.getMax() != null;
    }

    /** What to type in chat, what may be typed, and what it was to begin with. */
    public static String fine(SettingSpec spec) {
        return switch (spec.getType()) {
            case BOOLEAN -> spec.getName() + ", normally " + (Boolean.TRUE.equals(spec.getDefaultValue()) ? "on" : "off");
            case NUMBER -> spec.getName() + (ranged(spec) ? ", " + value(spec.getMin()) + " to " + value(spec.getMax()) : "") + ", normally " + value(spec.getDefaultValue());
            case CHOICE -> spec.getName() + ", normally " + value(spec.getDefaultValue());
            case STRING -> spec.getName();
        };
    }

    /** Whether a setting is no longer what it was to begin with. */
    public static boolean changed(Settings settings, SettingSpec spec) {
        Object now = settings.getSetting(spec.getName()), normal = spec.getDefaultValue();
        if (now instanceof Number a && normal instanceof Number b) return a.doubleValue() != b.doubleValue();
        return now != null && !now.equals(normal);
    }
}
