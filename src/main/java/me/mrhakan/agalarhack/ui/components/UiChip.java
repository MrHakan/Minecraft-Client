package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A switch as small as the word it is about, for things that are set once and then left alone. */
public final class UiChip extends AbstractButton implements Explained {
    private final String name, help;
    private final BooleanSupplier value;
    private final Consumer<Boolean> change;

    public UiChip(int x, int y, int height, String name, String help, BooleanSupplier value, Consumer<Boolean> change) {
        super(x, y, Minecraft.getInstance().font.width(name) + 21, height, Component.literal(name));
        this.name = name;
        this.help = help;
        this.value = value;
        this.change = change;
    }

    @Override public String help() { return help; }
    @Override public void onPress(InputWithModifiers input) { change.accept(!value.getAsBoolean()); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean on = value.getAsBoolean(), hot = isHighlighted() || isFocused(), inverse = hot && ClientUiTheme.hoverWins();
        ClientUiTheme.row(g, getX(), getY(), getWidth(), getHeight(), hot, false);
        var font = Minecraft.getInstance().font;
        int middle = getY() + getHeight() / 2;
        ClientUiTheme.star(g, getX() + 8, middle, on ? 4 : 1, inverse ? ClientUiTheme.HOT_TEXT : on ? ClientUiTheme.MARKING : ClientUiTheme.rowAside(hot, false));
        g.text(font, ClientUiTheme.truncate(font, name, getWidth() - 18), getX() + 16, ClientUiTheme.textY(getY(), getHeight()),
                hot ? ClientUiTheme.HOT_TEXT : on ? ClientUiTheme.HEADING : ClientUiTheme.ASIDE, false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        setMessage(Component.literal(name + (value.getAsBoolean() ? ": on" : ": off")));
        defaultButtonNarrationText(output);
        narrateHelp(output);
    }
}
