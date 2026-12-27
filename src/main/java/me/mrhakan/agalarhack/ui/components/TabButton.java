package me.mrhakan.agalarhack.ui.components;

import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** One of the places along the top of every menu, underlined while the player is there. */
public final class TabButton extends AbstractButton implements Explained {
    private final boolean here;
    private final String help;
    private final Runnable open;

    public TabButton(int x, int y, int width, int height, String title, String help, boolean here, Runnable open) {
        super(x, y, width, height, Component.literal(title));
        this.here = here;
        this.help = help;
        this.open = open;
    }

    /** What the label takes, without anything around it. */
    public static int labelWidth(String title) { return Minecraft.getInstance().font.width(ClientUiTheme.translated(title)); }

    public boolean here() { return here; }
    /** Whether the name is written out in full. Exposed for the game tests. */
    public boolean nameFits() { return Minecraft.getInstance().font.width(getMessage().getString()) <= getWidth(); }

    @Override public String help() { return help; }
    @Override public void onPress(InputWithModifiers input) { if (!here) open.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        var font = Minecraft.getInstance().font;
        boolean hot = isHighlighted() || isFocused();
        String label = ClientUiTheme.translated(font, getMessage().getString(), getWidth());
        int width = font.width(label), x = getX() + (getWidth() - width + 1) / 2;
        g.text(font, label, x, ClientUiTheme.textY(getY(), getHeight()), here || hot ? ClientUiTheme.HEADING : ClientUiTheme.ASIDE, false);
        if (here) g.fill(x - 1, getBottom() - 2, x + width, getBottom(), ClientUiTheme.MARKING);
        else if (hot) g.fill(x - 1, getBottom() - 1, x + width, getBottom(), ClientUiTheme.ASIDE);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        narrateHelp(output);
    }
}
