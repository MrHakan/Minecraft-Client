package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** Stands beside a setting that is no longer what it was, and puts it back. It is not there otherwise. */
public final class ResetMark extends AbstractButton implements Explained {
    public static final int SIZE = 11;
    /** An arrow that turns back, a row of the picture to a number. */
    private static final int[] ARROW = { 0b0010000, 0b0110000, 0b1111100, 0b0110010, 0b0010001, 0b0000001, 0b0000010, 0b0111100 };

    private final BooleanSupplier changed;
    private final Runnable reset;
    private final String help;

    public ResetMark(int x, int y, String name, String original, BooleanSupplier changed, Runnable reset) {
        super(x, y, SIZE, SIZE, Component.literal("Reset " + name));
        this.changed = changed;
        this.reset = reset;
        help = "Back to " + original;
    }

    public boolean changed() { return changed.getAsBoolean(); }
    @Override public String help() { return help; }
    @Override public void onPress(InputWithModifiers input) { reset.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        int ink = isHighlighted() || isFocused() ? ClientUiTheme.HEADING : ClientUiTheme.MARKING;
        for (int row = 0; row < ARROW.length; row++) {
            for (int column = 0; column < 7; column++) {
                if ((ARROW[row] >> 6 - column & 1) != 0) g.fill(getX() + 2 + column, getY() + 1 + row, getX() + 3 + column, getY() + 2 + row, ink);
            }
        }
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        narrateHelp(output);
    }
}
