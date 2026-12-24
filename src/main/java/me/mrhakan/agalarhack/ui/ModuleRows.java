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

    /**
     * @param screen the screen to come back to from the colour picker
     * @param changed runs after a setting changed; the caller decides when to write the file
     */
    public static void fill(RowPane rows, Module module, Screen screen, BiConsumer<String, Boolean> say, Runnable changed) {
        rows.switchRow("Enabled", module.isExperimental() ? "Not yet verified in a running game" : "", module::isToggled, module::setToggled);
        rows.row("Key", "", box -> List.of(new me.mrhakan.agalarhack.ui.components.KeyButton(box.x(), RowPane.CONTROL_Y, box.width(),
                RowPane.CONTROL, module, message -> say.accept(message, true))));
        rows.switchRow("Favorite", "Listed first", () -> module.getBooleanSetting("favorite", false),
                on -> { module.settings.setSetting("favorite", on); changed.run(); });
        rows.switchRow("Show in HUD", "Name it in the module list", () -> module.getBooleanSetting("showInHud", true),
                on -> { module.settings.setSetting("showInHud", on); changed.run(); });
        List<SettingSpec> own = own(module);
        if (own.isEmpty() && !hasColor(module)) return;
        rows.heading("Settings");
        if (hasColor(module)) {
            rows.row("Color", "", box -> List.of(new ColorSwatch(box.x(), RowPane.CONTROL_Y, box.width(), RowPane.CONTROL, "Color",
                    () -> color(module), true, () -> pickColor(module, screen, changed))));
        }
        for (SettingSpec spec : own) rows.settingRow(module.settings, spec, changed);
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
                UiButton.plain("Copy", () -> attempt(say, "Settings copied", () -> keyboard.setClipboard(
                        ModuleSettingsClipboard.encode(module.getName(), module.settings)))).tooltip("Copy this module's settings"),
                UiButton.plain("Paste", () -> attempt(say, "Settings pasted", () -> {
                    apply(module, ModuleSettingsClipboard.parse(keyboard.getClipboard(), module.getName(), module.settings));
                    reload.run();
                })).tooltip("Replace them with copied ones"),
                UiButton.plain("Defaults", () -> attempt(say, "Back to defaults", () -> {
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
