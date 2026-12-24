package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import me.mrhakan.agalarhack.config.MenuCodec.Layout;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A menu layout, chosen from a small drawing of it. */
public final class LayoutTile extends AbstractButton {
    private final Layout layout;
    private final BooleanSupplier selected;
    private final Runnable action;

    public LayoutTile(int x, int y, int width, int height, Layout layout, BooleanSupplier selected, Runnable action) {
        super(x, y, width, height, Component.literal(layout.title + ". " + layout.description));
        this.layout = layout;
        this.selected = selected;
        this.action = action;
        setTooltip(Tooltip.create(Component.literal(layout.description)));
        setTooltipDelay(UiMotion.TOOLTIP_DELAY);
    }

    @Override public void onPress(InputWithModifiers input) { action.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean chosen = selected.getAsBoolean(), hot = isHighlighted() || isFocused();
        ClientUiTheme.surface(g, getX(), getY(), getWidth(), getHeight(), hot ? ClientUiTheme.PANEL_HOVER : ClientUiTheme.PANEL,
                chosen || hot ? ClientUiTheme.ACCENT : ClientUiTheme.BORDER);
        int x = getX() + 6, y = getY() + 6, w = getWidth() - 12, h = getHeight() - 24;
        g.fill(x, y, x + w, y + h, ClientUiTheme.FIELD);
        switch (layout) {
            case WINDOW -> {
                block(g, x + 4, y + 4, w - 8, h - 8, ClientUiTheme.BACKGROUND);
                block(g, x + 4, y + 4, w / 5, h - 8, ClientUiTheme.SIDEBAR);
                int left = x + 8 + w / 5, cell = (x + w - 8 - left - 2) / 2;
                for (int row = 0; y + 9 + row * 7 + 5 < y + h - 4; row++) {
                    for (int column = 0; column < 2; column++) {
                        block(g, left + column * (cell + 2), y + 9 + row * 7, cell, 5, (row + column) % 3 == 1 ? ClientUiTheme.ACCENT : ClientUiTheme.PANEL_HOVER);
                    }
                }
            }
            case PANELS -> {
                int column = (w - 8 - 9) / 4;
                int[] lengths = { h - 12, h / 2, h - 20, h / 3 };
                for (int i = 0; i < 4; i++) {
                    int left = x + 4 + i * (column + 3), top = y + 4 + i % 2 * 4;
                    block(g, left, top, column, 4, ClientUiTheme.ACCENT);
                    block(g, left, top + 4, column, Math.max(4, lengths[i] - i % 2 * 4), ClientUiTheme.PANEL_HOVER);
                }
            }
            case SPLIT -> {
                block(g, x + 4, y + 4, w - 8, h - 8, ClientUiTheme.BACKGROUND);
                int list = (w - 8) / 3;
                for (int row = 0; y + 7 + row * 5 + 3 < y + h - 5; row++) {
                    block(g, x + 7, y + 7 + row * 5, list - 5, 3, row == 2 ? ClientUiTheme.ACCENT : ClientUiTheme.PANEL_HOVER);
                }
                block(g, x + 4 + list, y + 4, 1, h - 8, ClientUiTheme.BORDER);
                for (int row = 0; y + 7 + row * 8 + 6 < y + h - 4; row++) {
                    block(g, x + 8 + list, y + 7 + row * 8, w - list - 16, 6, ClientUiTheme.PANEL_HOVER);
                    block(g, x + w - 14, y + 9 + row * 8, 4, 2, row % 2 == 0 ? ClientUiTheme.ACCENT : ClientUiTheme.MUTED);
                }
            }
        }
        var font = Minecraft.getInstance().font;
        ClientUiTheme.star(g, getX() + 10, getBottom() - 10, 3, chosen ? ClientUiTheme.ACCENT : ClientUiTheme.OFF);
        g.text(font, ClientUiTheme.truncate(font, layout.title, getWidth() - 24), getX() + 18, getBottom() - 14,
                hot ? ClientUiTheme.HOT_TEXT : chosen ? ClientUiTheme.TEXT : ClientUiTheme.MUTED, false);
    }

    private static void block(GuiGraphicsExtractor g, int x, int y, int width, int height, int color) {
        g.fill(x, y, x + width, y + height, color | 0xFF000000);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
