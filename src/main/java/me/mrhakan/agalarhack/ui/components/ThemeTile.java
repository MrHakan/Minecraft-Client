package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import me.mrhakan.agalarhack.services.ContrastRules;
import me.mrhakan.agalarhack.services.ThemeService.Theme;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A preset drawn in its own colours, so it is chosen by looking rather than by name. */
public final class ThemeTile extends AbstractButton {
    private final Theme theme;
    private final BooleanSupplier selected;
    private final Runnable action;

    public ThemeTile(int x, int y, int width, int height, Theme theme, BooleanSupplier selected, Runnable action) {
        super(x, y, width, height, Component.literal(theme.name));
        this.theme = theme;
        this.selected = selected;
        this.action = action;
    }

    @Override public void onPress(InputWithModifiers input) { action.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean chosen = selected.getAsBoolean(), hot = isHighlighted() || isFocused();
        ClientUiTheme.surface(g, getX(), getY(), getWidth(), getHeight(), theme.panel | 0xFF000000,
                chosen ? ClientUiTheme.MARKING : hot ? ClientUiTheme.HEADING : theme.panel | 0xFF000000);
        if (chosen) g.fill(getX() + 1, getY() + 2, getX() + 3, getBottom() - 2, ClientUiTheme.MARKING);
        int middle = getY() + getHeight() / 2;
        ClientUiTheme.star(g, getX() + 10, middle, 4, theme.accent);
        var font = Minecraft.getInstance().font;
        g.text(font, ClientUiTheme.truncate(font, theme.name, getWidth() - 24), getX() + 20,
                ClientUiTheme.textY(getY(), getHeight()),
                ContrastRules.ensureReadable(theme.text, theme.panel, ContrastRules.MINIMUM_RATIO), false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
