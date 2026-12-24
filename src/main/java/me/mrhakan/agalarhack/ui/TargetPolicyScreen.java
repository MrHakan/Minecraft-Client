package me.mrhakan.agalarhack.ui;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.Settings;
import me.mrhakan.agalarhack.managers.Settings.SettingSpec;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Editor for the shared target filter consumed by combat and target-aware render modules. */
public final class TargetPolicyScreen extends WindowScreen {
    public TargetPolicyScreen(Screen parent) { super(parent, "Targets", 460, 400); }

    @Override protected int bannerHeight() { return 16; }

    @Override
    protected void drawBanner(GuiGraphicsExtractor g, Box banner) {
        g.text(font, ClientUiTheme.truncate(font, "Who every module may target, before its own range and view limits.",
                banner.width()), banner.x(), banner.y() + 1, ClientUiTheme.ASIDE, false);
    }

    @Override
    protected void build() {
        Settings settings = AgalarHackClient.TARGET_POLICY.getSettings();
        for (SettingSpec spec : settings.getSpecs()) rows.settingRow(settings, spec, AgalarHackClient.TARGET_POLICY::save);
    }
}
