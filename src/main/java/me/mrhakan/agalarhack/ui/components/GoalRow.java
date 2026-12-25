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
public final class GoalRow extends AbstractButton {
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
        ClientUiTheme.surface(g, getX(), getY(), getWidth(), getHeight(),
                hot && (!chosen || ClientUiTheme.isRedacted()) ? ClientUiTheme.PANEL_HOVER : chosen ? ClientUiTheme.mix(ClientUiTheme.PANEL, ClientUiTheme.ACCENT, 0.16) : ClientUiTheme.PANEL,
                chosen || hot ? ClientUiTheme.ACCENT : ClientUiTheme.BORDER);
        ClientUiTheme.star(g, getX() + 11, getY() + getHeight() / 2, 5, switch (lit) {
            case OFF -> ClientUiTheme.OFF;
            case CHOSEN, NOW -> ClientUiTheme.ACCENT;
            case DONE -> ClientUiTheme.SUCCESS;
        });
        var font = Minecraft.getInstance().font;
        int y = ClientUiTheme.textY(getY(), getHeight()), room = getWidth() - 30;
        String name = ClientUiTheme.truncate(font, title, Math.max(room / 2, room - 8 - font.width(note.get())));
        g.text(font, name, getX() + 22, y, lit == Lamp.DONE ? ClientUiTheme.muted(hot) : ClientUiTheme.text(hot), false);
        String about = ClientUiTheme.truncate(font, note.get(), room - 8 - font.width(name));
        g.text(font, about, getRight() - 8 - font.width(about), y, ClientUiTheme.muted(hot), false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
