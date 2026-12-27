package me.mrhakan.agalarhack.ui.components;

import java.util.function.Supplier;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** The heading of a part of a list that is folded away until somebody asks for it. */
public final class FoldRow extends AbstractButton implements Explained {
    private final String title, help;
    private final Supplier<String> note;
    private final boolean open;
    private final Runnable turn;

    /** @param note what there is to say about the part while it is folded away */
    public FoldRow(int x, int y, int width, int height, String title, String help, Supplier<String> note, boolean open, Runnable turn) {
        super(x, y, width, height, Component.literal(title + (open ? ", open" : ", closed")));
        this.title = title;
        this.help = help;
        this.note = note;
        this.open = open;
        this.turn = turn;
    }

    @Override public String help() { return help; }
    @Override public void onPress(InputWithModifiers input) { turn.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean hot = isHighlighted() || isFocused();
        ClientUiTheme.row(g, getX(), getY(), getWidth(), getHeight(), hot, false);
        var font = Minecraft.getInstance().font;
        int middle = getY() + getHeight() / 2, y = ClientUiTheme.textY(getY(), getHeight()), ink = hot ? ClientUiTheme.HOT_ACCENT : ClientUiTheme.MARKING;
        if (open) ModuleRow.arrowDown(g, getX() + 2, middle, ink);
        else ModuleRow.arrow(g, getX() + 1, middle, ink);
        String name = ClientUiTheme.label(font, title, getWidth() - 20), about = note.get();
        g.text(font, name, getX() + 13, y, ink, false);
        int room = getWidth() - 13 - font.width(name) - 14;
        if (!about.isEmpty() && font.width(about) <= room) g.text(font, about, getRight() - 6 - font.width(about), y, ClientUiTheme.rowAside(hot, false), false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        narrateHelp(output);
    }
}
