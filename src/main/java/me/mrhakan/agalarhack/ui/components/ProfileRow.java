package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** One saved profile: a click selects it, a double click loads it. */
public final class ProfileRow extends AbstractButton {
    private final String name, note;
    private final BooleanSupplier selected;
    private final Runnable select, open;

    public ProfileRow(int x, int y, int width, int height, String name, String note, BooleanSupplier selected,
                      Runnable select, Runnable open) {
        super(x, y, width, height, Component.literal(note.isEmpty() ? name : name + ", " + note));
        this.name = name;
        this.note = note;
        this.selected = selected;
        this.select = select;
        this.open = open;
    }

    @Override public void onPress(InputWithModifiers input) { select.run(); }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (doubleClick) open.run();
        else select.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean chosen = selected.getAsBoolean(), hot = isHighlighted() || isFocused();
        ClientUiTheme.row(g, getX(), getY(), getWidth(), getHeight(), hot, chosen);
        var font = Minecraft.getInstance().font;
        int y = ClientUiTheme.textY(getY(), getHeight()), noteWidth = font.width(note), ink = hot || chosen ? ClientUiTheme.rowText(hot, chosen) : ClientUiTheme.HEADING;
        g.text(font, ClientUiTheme.truncate(font, name, getWidth() - noteWidth - 24), getX() + 9, y, ink, false);
        g.text(font, note, getRight() - 7 - noteWidth, y, ClientUiTheme.rowAside(hot, chosen), false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
