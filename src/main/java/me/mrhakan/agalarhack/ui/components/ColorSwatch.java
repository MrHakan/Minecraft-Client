package me.mrhakan.agalarhack.ui.components;

import java.util.function.IntSupplier;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A button that shows the colour it edits, over a checkerboard so transparency is visible. */
public final class ColorSwatch extends AbstractButton {
    private final IntSupplier color;
    private final Runnable action;
    private final boolean showHex;

    public ColorSwatch(int x, int y, int width, int height, String name, IntSupplier color, boolean showHex, Runnable action) {
        super(x, y, width, height, Component.literal(name));
        this.color = color;
        this.showHex = showHex;
        this.action = action;
    }

    @Override public void onPress(InputWithModifiers input) { action.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean hot = isHighlighted() || isFocused();
        int chip = showHex ? Math.min(getHeight() + 6, getWidth()) : getWidth();
        fillChecked(g, getX() + 1, getY() + 1, chip - 2, getHeight() - 2, color.getAsInt());
        ClientUiTheme.surface(g, getX(), getY(), chip, getHeight(), 0, hot ? ClientUiTheme.ACCENT : ClientUiTheme.BORDER);
        if (showHex) {
            g.text(Minecraft.getInstance().font, ColorValue.hex(color.getAsInt()).substring(0, 7), getX() + chip + 6,
                    ClientUiTheme.textY(getY(), getHeight()), hot ? ClientUiTheme.HEADING : ClientUiTheme.ASIDE, false);
        }
    }

    public static void fillChecked(GuiGraphicsExtractor g, int x, int y, int width, int height, int color) {
        if (color >>> 24 != 255) {
            g.fill(x, y, x + width, y + height, 0xFFFFFFFF);
            for (int row = 0; row * 4 < height; row++) {
                for (int column = row % 2; column * 4 < width; column += 2) {
                    g.fill(x + column * 4, y + row * 4, x + Math.min(width, column * 4 + 4), y + Math.min(height, row * 4 + 4), 0xFFB8B8B8);
                }
            }
        }
        g.fill(x, y, x + width, y + height, color);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
