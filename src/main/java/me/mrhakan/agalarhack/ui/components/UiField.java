package me.mrhakan.agalarhack.ui.components;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Consumer;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * Vanilla's text box in a themed well.
 *
 * <p>Vanilla draws its box from a sprite, which stays black on a light theme. This one is borderless
 * and paints its own surface around the text, so the vanilla widget is the text line itself and the
 * padding around it is added back for the mouse.
 */
public final class UiField extends EditBox implements Hinted, Explained {
    public static final int PAD_X = 6;
    private static final int LINE = 9;
    private final int padTop, outerHeight;
    private Consumer<String> commit;
    private String committed = "";
    private String hint;

    public UiField(Font font, int x, int y, int width, int height, String name) {
        super(font, x + PAD_X, y + (height - 8) / 2, Math.max(1, width - PAD_X * 2), LINE, Component.literal(name));
        padTop = (height - 8) / 2;
        outerHeight = height;
        setBordered(false);
        setTextShadow(false);
        setTextColor(ClientUiTheme.TEXT);
        setTextColorUneditable(ClientUiTheme.MUTED);
        setInvertHighlightedTextColor(false);
    }

    public UiField hint(String text) {
        hint = text;
        setHint(Component.literal(text).withStyle(Style.EMPTY.withColor(ClientUiTheme.MUTED & 0xFFFFFF)));
        return this;
    }

    /** Runs on Enter and when the field is left, if the text changed since it last ran. */
    public UiField onCommit(Consumer<String> commit) {
        this.commit = commit;
        committed = getValue();
        return this;
    }

    /** Replaces the text with a value that is already saved. */
    public void show(String value) {
        setValue(value);
        committed = getValue();
    }

    private String help = "";
    @Override public String help() { return help; }
    @Override public void explain(String text) { help = text == null ? "" : text; }

    @Override public void updateWidgetNarration(NarrationElementOutput output) {
        super.updateWidgetNarration(output);
        if (!help.isBlank()) output.add(NarratedElementType.HINT, Component.literal(help));
    }

    private void commit() {
        if (commit == null || getValue().equals(committed)) return;
        committed = getValue();
        commit.accept(committed);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (isFocused() && commit != null
                && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
            commit();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void setFocused(boolean focused) {
        boolean leaving = isFocused() && !focused;
        super.setFocused(focused);
        if (leaving) commit();
    }

    @Override
    protected boolean areCoordinatesInRectangle(double px, double py) {
        int top = getY() - padTop;
        return px >= getX() - PAD_X && px < getRight() + PAD_X && py >= top && py < top + outerHeight;
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g) {
        ClientUiTheme.well(g, getX() - PAD_X, getY() - padTop, getWidth() + PAD_X * 2, outerHeight, isFocused() || isHovered());
        super.extractWidgetRenderState(g);
        // Vanilla drops the hint once the box has focus. The search has it from the start, and an
        // empty box with a cursor in it says nothing about what it searches.
        if (hint != null && getValue().isEmpty() && isFocused()) {
            Font font = Minecraft.getInstance().font;
            g.text(font, ClientUiTheme.truncate(font, hint, hintRoom()), getX() + 8, getY(), ClientUiTheme.MUTED, false);
        }
    }

    private int hintRoom() { return getWidth() + PAD_X - 10; }

    /** Whether the hint is written out in full. Exposed for the game tests. */
    public boolean hintFits() { return hint == null || Minecraft.getInstance().font.width(hint) <= hintRoom(); }
}
