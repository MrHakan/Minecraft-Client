package me.mrhakan.agalarhack.ui;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.Settings;
import me.mrhakan.agalarhack.managers.Settings.SettingSpec;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Editor for the shared target filter consumed by combat and target-aware render modules. */
public final class TargetPolicyScreen extends WindowScreen {
    public TargetPolicyScreen(Screen parent) { super(parent, MenuTools.Place.TARGETS); }

    @Override protected String hint() { return "Whom every module may go for, before its own range and view limits"; }

    @Override
    protected void build() {
        Settings settings = AgalarHackClient.TARGET_POLICY.getSettings();
        for (SettingSpec spec : settings.getSpecs()) rows.settingRow(settings, spec, AgalarHackClient.TARGET_POLICY::save);
    }
}
