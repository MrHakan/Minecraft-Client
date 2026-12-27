package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Something AutoGrind can be sent for, or a line of the plan it is working through: a lamp, a name, and what there is to say about it. */
public final class GoalRow extends AbstractButton implements Explained {
    /** How the lamp is lit. */
    public enum Lamp { OFF, CHOSEN, NOW, DONE }

    private final String title;
    private final Supplier<String> note;
    private final Supplier<Lamp> lamp;
    private final Runnable press, open;

    /** @param press what a click does, or null for a line that only says something */
    public GoalRow(int x, int y, int width, int height, String title, Supplier<String> note, Supplier<Lamp> lamp, Runnable press, Runnable open) {
        super(x, y, width, height, Component.literal(title));
        this.title = title;
        this.note = note;
        this.lamp = lamp;
        this.press = press;
        this.open = open;
        active = press != null;
    }

    public GoalRow(int x, int y, int width, int height, String title, String note, BooleanSupplier chosen, Runnable press, Runnable open) {
        this(x, y, width, height, title, () -> note, () -> chosen.getAsBoolean() ? Lamp.CHOSEN : Lamp.OFF, press, open);
    }

    @Override public String help() { return note.get().isBlank() ? "" : title + ": " + note.get(); }
    @Override public void onPress(InputWithModifiers input) { if (press != null) press.run(); }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (doubleClick && open != null) open.run();
        else onPress(event);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        Lamp lit = lamp.get();
        boolean hot = active && (isHighlighted() || isFocused()), chosen = lit == Lamp.CHOSEN || lit == Lamp.NOW;
        ClientUiTheme.row(g, getX(), getY(), getWidth(), getHeight(), hot, chosen);
        int ink = lit == Lamp.OFF && !hot ? ClientUiTheme.HEADING : ClientUiTheme.rowText(hot, chosen), quiet = ClientUiTheme.rowAside(hot, chosen);
        if (lit != Lamp.OFF) ClientUiTheme.star(g, getX() + 9, getY() + getHeight() / 2, 3, hot && ClientUiTheme.hoverWins() ? ink : switch (lit) {
            case OFF -> quiet;
            case CHOSEN, NOW -> ClientUiTheme.ACCENT;
            case DONE -> ClientUiTheme.onGround(ClientUiTheme.SUCCESS);
        });
        var font = Minecraft.getInstance().font;
        int y = ClientUiTheme.textY(getY(), getHeight()), room = getWidth() - 24;
        String name = ClientUiTheme.truncate(font, title, room), about = note.get();
        g.text(font, name, getX() + 17, y, lit == Lamp.DONE ? quiet : ink, false);
        // Whole, or at the foot of the window instead.
        if (font.width(name) + 10 + font.width(about) <= room) g.text(font, about, getRight() - 7 - font.width(about), y, quiet, false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        narrateHelp(output);
    }
}
