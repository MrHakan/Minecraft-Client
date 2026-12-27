package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A row of the browser's rail: a category with how many of its modules are on, or another screen. */
public final class RailItem extends AbstractButton implements Explained {
    /** What lies between a name and its number, about as much as between two words. */
    public static final int SPACE = 4;
    private static final int NUMBER_EDGE = 5;
    private final String category;
    private final BooleanSupplier selected;
    private final IntSupplier count;
    private final Runnable action;

    /** @param category the category whose glaze its star takes, or null for a list from all of them, which has none */
    public RailItem(int x, int y, int width, int height, String label, String category, BooleanSupplier selected,
                    IntSupplier count, Runnable action) {
        super(x, y, width, height, Component.literal(label));
        this.category = category;
        this.selected = selected;
        this.count = count;
        this.action = action;
    }

    @Override public String help() { return ""; }
    @Override public void onPress(InputWithModifiers input) { action.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean chosen = selected.getAsBoolean(), hot = isHighlighted() || isFocused();
        int middle = getY() + getHeight() / 2, y = ClientUiTheme.textY(getY(), getHeight());
        // The chosen one lies on a card of its own; the others are written on the window.
        int ink = chosen ? ClientUiTheme.rowText(false, true) : hot ? ClientUiTheme.HEADING : ClientUiTheme.ASIDE;
        if (category != null) ClientUiTheme.star(g, getX() + 8, middle, 2, ClientUiTheme.category(category));
        Font font = Minecraft.getInstance().font;
        String number = number();
        String name = getMessage().getString();
        // The names of categories are English, and the others are in the language of the game.
        g.text(font, category != null ? ClientUiTheme.label(font, name, nameRoom(font, number)) : ClientUiTheme.translated(font, name, nameRoom(font, number)), nameX(), y, ink, false);
        if (!number.isEmpty()) {
            g.text(font, number, getRight() - NUMBER_EDGE - font.width(number), y, ClientUiTheme.rowAside(false, chosen), false);
        }
        if (hot && !chosen) g.fill(getX() + 7, getBottom() - 1, getRight() - 5, getBottom(), ClientUiTheme.withAlpha(ClientUiTheme.ASIDE, 0x80));
    }

    private String number() {
        int on = count.getAsInt();
        return on == 0 ? "" : Integer.toString(on);
    }

    private int nameX() { return getX() + (category == null ? 7 : 15); }

    private int nameRoom(Font font, String number) {
        int end = number.isEmpty() ? getRight() - 6 : getRight() - NUMBER_EDGE - font.width(number) - SPACE;
        return end - nameX();
    }

    /** Whether the name is written out in full, clear of its number. Exposed for the game tests. */
    public boolean nameFits() {
        Font font = Minecraft.getInstance().font;
        return font.width(getMessage().getString()) <= nameRoom(font, number());
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
