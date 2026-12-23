package me.mrhakan.agalarhack.ui;

import java.util.Locale;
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

    /** Everything there is to say about a setting: what it does, what to type in chat, and its default. */
    public static String explain(SettingSpec spec) {
        String detail = spec.getDescription().isBlank() ? "" : spec.getDescription() + "\n\n";
        return detail + spec.getName() + "  (" + spec.getConstraintText() + ")\nDefault: " + value(spec.getDefaultValue());
    }
}
