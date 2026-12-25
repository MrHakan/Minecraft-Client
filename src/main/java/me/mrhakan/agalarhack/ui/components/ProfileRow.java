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
        ClientUiTheme.surface(g, getX(), getY(), getWidth(), getHeight(),
                hot && (!chosen || ClientUiTheme.isRedacted()) ? ClientUiTheme.PANEL_HOVER : chosen ? ClientUiTheme.mix(ClientUiTheme.PANEL, ClientUiTheme.ACCENT, 0.16) : ClientUiTheme.PANEL,
                chosen || hot ? ClientUiTheme.ACCENT : ClientUiTheme.BORDER);
        ClientUiTheme.star(g, getX() + 11, getY() + getHeight() / 2, 5, chosen ? ClientUiTheme.ACCENT : ClientUiTheme.OFF);
        var font = Minecraft.getInstance().font;
        int y = ClientUiTheme.textY(getY(), getHeight()), noteWidth = font.width(note);
        g.text(font, ClientUiTheme.truncate(font, name, getWidth() - noteWidth - 40), getX() + 22, y, ClientUiTheme.text(hot), false);
        g.text(font, note, getRight() - 8 - noteWidth, y, ClientUiTheme.muted(hot), false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
