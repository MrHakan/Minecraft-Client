package me.mrhakan.agalarhack.ui;

import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Everything about one module: whether it is on, its key, and every typed setting it has. */
public final class ModuleSettingsScreen extends WindowScreen {
    private final Module module;
    private List<FormattedCharSequence> description = List.of();
    private boolean dirty;

    public ModuleSettingsScreen(Screen parent, Module module) {
        super(parent, module.getName(), 460, 400);
        this.module = module;
    }

    @Override protected int emblem() {
        return module.isToggled() ? ClientUiTheme.category(module.getCategory().name) : ClientUiTheme.OFF;
    }

    @Override
    protected int bannerHeight() {
        description = font.split(Component.literal(module.getDescription()), window.width() - PAD * 2);
        if (description.size() > 2) description = description.subList(0, 2);
        return description.size() * 10 + 6;
    }

    @Override
    protected void drawBanner(GuiGraphicsExtractor g, Box banner) {
        for (int line = 0; line < description.size(); line++) {
            g.text(font, description.get(line), banner.x(), banner.y() + 1 + line * 10, ClientUiTheme.MUTED, false);
        }
    }

    @Override
    protected void build() {
        ModuleRows.fill(rows, module, this, this::say, () -> dirty = true);
        ModuleRows.actions(module, this::say, this::refresh).forEach(this::action);
    }

    /** Sliders report every step of a drag, so the file is written once, on the way out. */
    @Override
    public void removed() {
        super.removed();
        if (dirty) AgalarHackClient.SETTINGS_MANAGER.updateSettings();
        dirty = false;
    }
}
