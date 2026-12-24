package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A row of the browser's rail: a category with how many of its modules are on, or another screen. */
public final class RailItem extends AbstractButton {
    private final String category;
    private final BooleanSupplier selected;
    private final IntSupplier count;
    private final Runnable action;

    /** @param category the category whose glaze the star takes, "" for all of them, null for a screen */
    public RailItem(int x, int y, int width, int height, String label, String category, BooleanSupplier selected,
                    IntSupplier count, Runnable action) {
        super(x, y, width, height, Component.literal(label));
        this.category = category;
        this.selected = selected;
        this.count = count;
        this.action = action;
    }

    @Override public void onPress(InputWithModifiers input) { action.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean chosen = selected.getAsBoolean(), hot = isHighlighted() || isFocused();
        int middle = getY() + getHeight() / 2, y = ClientUiTheme.textY(getY(), getHeight());
        // The chosen one lies on a card of its own; the others are written on the rail.
        int ink = chosen ? ClientUiTheme.TEXT : hot ? ClientUiTheme.HEADING : ClientUiTheme.ASIDE;
        int textX = getX() + 7;
        if (category != null) {
            ClientUiTheme.star(g, getX() + 9, middle, 3, category.isEmpty() ? ClientUiTheme.ACCENT : ClientUiTheme.category(category));
            textX = getX() + 17;
        }
        var font = Minecraft.getInstance().font;
        int on = count.getAsInt();
        String number = on == 0 ? "" : Integer.toString(on);
        int numberWidth = font.width(number);
        g.text(font, ClientUiTheme.label(font, getMessage().getString(), getRight() - 6 - numberWidth - textX), textX, y, ink, false);
        if (on > 0) g.text(font, number, getRight() - 5 - numberWidth, y, chosen ? ClientUiTheme.MUTED : ClientUiTheme.ASIDE, false);
        if (hot && !chosen) g.fill(getX() + 7, getBottom() - 1, getRight() - 5, getBottom(), ClientUiTheme.BORDER);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
