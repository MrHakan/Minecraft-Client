package me.mrhakan.agalarhack.ui.components;

import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A button that is a small drawing. What it does is said at the foot of the window, and read out. */
public final class IconButton extends AbstractButton implements Explained {
    public static final int WIDTH = 19;

    /** The drawings, eleven across and ten down. */
    public enum Icon { COLUMNS, WINDOW, BACK, TIDY }

    private final Icon icon;
    private final String help;
    private final Runnable action;

    public IconButton(int x, int y, int height, Icon icon, String name, String help, Runnable action) {
        super(x, y, WIDTH, height, Component.literal(name));
        this.icon = icon;
        this.help = help;
        this.action = action;
    }

    @Override public String help() { return help; }
    @Override public void onPress(InputWithModifiers input) { action.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean hot = isHighlighted() || isFocused();
        ClientUiTheme.row(g, getX(), getY(), getWidth(), getHeight(), hot, false);
        int ink = hot ? ClientUiTheme.HOT_TEXT : ClientUiTheme.ASIDE, x = getX() + 4, y = getY() + getHeight() / 2 - 5;
        switch (icon) {
            case COLUMNS -> {
                int[] lengths = { 10, 7, 9 };
                for (int i = 0; i < 3; i++) g.fill(x + i * 4, y, x + i * 4 + 3, y + lengths[i], ink);
            }
            case WINDOW -> {
                g.fill(x, y, x + 3, y + 10, ink);
                for (int i = 0; i < 3; i++) g.fill(x + 4, y + i * 4, x + 11, y + i * 4 + 2, ink);
            }
            case BACK -> { for (int i = -3; i <= 3; i++) g.fill(x + 3 + Math.abs(i), y + 5 + i, x + 5 + Math.abs(i), y + 6 + i, ink); }
            case TIDY -> { for (int i = 0; i < 4; i++) g.fill(x + i % 2 * 6, y + i / 2 * 5, x + i % 2 * 6 + 5, y + i / 2 * 5 + 4, ink); }
        }
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        narrateHelp(output);
    }
}
