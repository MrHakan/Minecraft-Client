package me.mrhakan.agalarhack.ui.components;

import java.util.List;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * Something that can say more about itself than there is room for on it.
 *
 * <p>What it says is shown in one place, at the foot of the window, while the mouse or the keyboard is
 * on it. A list can then be a list of names, and nothing has to be cut off to fit beside one.
 */
public interface Explained {
    /** Whole sentences; empty when the label says it all. */
    String help();

    /** A quieter second line, such as the range of a number. */
    default String fine() { return ""; }

    /** Read out as well, because whoever listens to a menu does not see its foot. */
    default void narrateHelp(NarrationElementOutput output) {
        if (!help().isBlank()) output.add(NarratedElementType.HINT, Component.literal(help()));
    }

    /** The one the player is at: what the mouse is on, or else what the keyboard is on. */
    static Explained current(List<? extends GuiEventListener> children) {
        Explained focused = null;
        for (GuiEventListener child : children) {
            if (!(child instanceof AbstractWidget widget) || !widget.isVisible() || !(child instanceof Explained explained)) continue;
            if (widget.isHovered()) return explained;
            if (widget.isFocused()) focused = explained;
        }
        return focused;
    }

    /** How many lines the longest of some texts takes. */
    static int lines(Font font, Iterable<String> texts, int width) {
        int most = 1;
        for (String text : texts) if (text != null && font.width(text) > width) most = Math.max(most, font.split(Component.literal(text), width).size());
        return most;
    }

    /** A rule over the foot of a window. */
    static void rule(net.minecraft.client.gui.GuiGraphicsExtractor g, int x, int y, int right) {
        g.fill(x, y, right, y + 1, ClientUiTheme.withAlpha(ClientUiTheme.ASIDE, 0x50));
    }
}
