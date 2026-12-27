package me.mrhakan.agalarhack.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.config.ModuleSettingsClipboard;
import me.mrhakan.agalarhack.managers.Settings.SettingSpec;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.components.ColorSwatch;
import me.mrhakan.agalarhack.ui.components.RowPane;
import me.mrhakan.agalarhack.ui.components.UiButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** What a module's settings consist of, for every layout that shows them. */
public final class ModuleRows {
    /** Edited together through the colour picker rather than as four sliders. */
    private static final Set<String> CHANNELS = Set.of("red", "green", "blue", "alpha");

    private ModuleRows() { }

    /** The settings of the module's own, in order, without the ones the colour picker covers. */
    public static List<SettingSpec> own(Module module) {
        List<SettingSpec> own = new ArrayList<>();
        for (SettingSpec spec : module.settings.getSpecs()) {
            if (ModuleSettingsClipboard.editable(spec.getName()) && !spec.getName().equals("showInHud")
                    && !(hasColor(module) && CHANNELS.contains(spec.getName()))) own.add(spec);
        }
        return own;
    }

    public static boolean hasColor(Module module) {
        return module.settings.getSetting("red") != null && module.settings.getSetting("green") != null
                && module.settings.getSetting("blue") != null;
    }

    /** Settings that many modules share and hardly anybody touches. They stand under a heading that is folded shut. */
    private enum Group {
        WHOM("Whom it goes for", "Players, monsters, animals and who is left alone. What Targets rules out stays ruled out", Set.of("players", "mobs", "hostile", "passive",
                "animals", "ignoreFriends", "ignoreInvisible", "ignoreTeams", "ignoreCreative", "ignoreSleeping", "ignoreArmorStands", "ignoreNamedMobs", "ignoreNpcLike", "respectTargetPolicy")),
        TURNING("How it turns", "Whether and how fast the view turns to what it does", Set.of("rotation", "rotationSpeed", "maxYawStep", "maxPitchStep", "returnRotation"));

        final String title, help;
        final Set<String> names;

        Group(String title, String help, Set<String> names) {
            this.title = title;
            this.help = help;
            this.names = names;
        }
    }

    /** Fewer than these are not worth a heading. */
    private static final int WORTH_FOLDING = 4;
    /** What is folded out, by module and heading, for as long as the game runs. */
    private static final Set<String> OPEN = new java.util.HashSet<>();

    /** A part of a module's settings. @param title "" for what is about this module and nothing else, which comes first and has no heading */
    public record Part(String title, String help, List<SettingSpec> specs) {
        public boolean open(Module module) { return title.isEmpty() || OPEN.contains(module.getName() + '/' + title); }
        public void turn(Module module) { if (!OPEN.remove(module.getName() + '/' + title)) OPEN.add(module.getName() + '/' + title); }

        /** What is said about it while it is folded shut. */
        public String summary(Module module) {
            long changed = specs.stream().filter(spec -> SettingLabels.changed(module.settings, spec)).count();
            return changed == 0 ? "as usual" : changed + " changed";
        }
    }

    public static List<Part> parts(List<SettingSpec> own) {
        List<SettingSpec> main = new ArrayList<>(own);
        List<Part> parts = new ArrayList<>();
        for (Group group : Group.values()) {
            List<SettingSpec> shared = own.stream().filter(spec -> group.names.contains(spec.getName())).toList();
            // When there is nothing else, there is nothing to make room for.
            if (shared.size() < WORTH_FOLDING || shared.size() == own.size()) continue;
            main.removeAll(shared);
            parts.add(new Part(group.title, group.help, shared));
        }
        if (!main.isEmpty()) parts.addFirst(new Part("", "", main));
        return parts;
    }

    /**
     * @param screen the screen to come back to from the colour picker
     * @param changed runs after a setting changed; the caller decides when to write the file
     * @param refill lays the settings out again, after a part of them was folded in or out
     */
    public static void fill(RowPane rows, Module module, Screen screen, Runnable changed, Runnable refill) {
        if (hasColor(module)) {
            rows.row("Color", "What it is drawn in", box -> List.of(new ColorSwatch(box.x(), RowPane.CONTROL_Y, box.width(), RowPane.CONTROL, "Color",
                    () -> color(module), true, () -> pickColor(module, screen, changed))));
        }
        for (Part part : parts(own(module))) {
            if (!part.title.isEmpty()) {
                rows.fold(part.title, part.help, () -> part.summary(module), part.open(module), () -> {
                    part.turn(module);
                    refill.run();
                });
            }
            if (part.open(module)) for (SettingSpec spec : part.specs) rows.settingRow(module.settings, spec, changed);
        }
    }

    public static int color(Module module) {
        return (int) module.getNumberSetting("alpha", 255) << 24 | (int) module.getNumberSetting("red", 255) << 16
                | (int) module.getNumberSetting("green", 255) << 8 | (int) module.getNumberSetting("blue", 255);
    }

    public static void pickColor(Module module, Screen screen, Runnable changed) {
        Minecraft.getInstance().gui.setScreen(new ColorPickerScreen(screen, color(module), color -> {
            module.settings.setSetting("red", (double) (color >>> 16 & 255));
            module.settings.setSetting("green", (double) (color >>> 8 & 255));
            module.settings.setSetting("blue", (double) (color & 255));
            if (module.settings.getSetting("alpha") != null) module.settings.setSetting("alpha", (double) (color >>> 24));
            module.settings.sanitizeLoadedValues();
            changed.run();
        }));
    }

    /** Copy, paste and reset. @param reload shows the new values, after a paste or a reset */
    public static List<UiButton> actions(Module module, BiConsumer<String, Boolean> say, Runnable reload) {
        var keyboard = Minecraft.getInstance().keyboardHandler;
        return List.of(
                UiButton.quiet("Copy", () -> attempt(say, "Settings copied", () -> keyboard.setClipboard(
                        ModuleSettingsClipboard.encode(module.getName(), module.settings)))).tooltip("Copy this module's settings"),
                UiButton.quiet("Paste", () -> attempt(say, "Settings pasted", () -> {
                    apply(module, ModuleSettingsClipboard.parse(keyboard.getClipboard(), module.getName(), module.settings));
                    reload.run();
                })).tooltip("Replace them with copied ones"),
                UiButton.quiet("Defaults", () -> attempt(say, "Back to defaults", () -> {
                    apply(module, defaults(module));
                    reload.run();
                })).tooltip("Reset every setting; the key and favorite stay"));
    }

    private static void attempt(BiConsumer<String, Boolean> say, String done, Runnable change) {
        try {
            change.run();
            say.accept(done, true);
        } catch (RuntimeException failure) {
            say.accept(failure.getMessage() == null ? "That did not work" : failure.getMessage(), false);
        }
    }

    private static Map<String, Object> defaults(Module module) {
        Map<String, Object> defaults = new LinkedHashMap<>();
        for (SettingSpec spec : module.settings.getSpecs()) {
            if (ModuleSettingsClipboard.editable(spec.getName())) defaults.put(spec.getName(), spec.getDefaultValue());
        }
        return defaults;
    }

    /** Switched off around the change, so a running module never sees half of the new settings. */
    private static void apply(Module module, Map<String, Object> values) {
        boolean enabled = module.isToggled();
        if (enabled) module.setToggled(false);
        values.forEach(module.settings::setSetting);
        if (enabled) module.setToggled(true);
        AgalarHackClient.SETTINGS_MANAGER.updateSettings();
    }
}
