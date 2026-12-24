package me.mrhakan.agalarhack.ui.components;

import java.util.function.Supplier;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** The current value beside a slider that has no field to type it into. Never focused or clicked. */
public final class Readout extends AbstractWidget {
    private final Supplier<String> value;

    public Readout(int x, int y, int width, int height, Supplier<String> value) {
        super(x, y, width, height, Component.empty());
        this.value = value;
        active = false;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g) {
        var font = Minecraft.getInstance().font;
        String text = value.get();
        g.text(font, text, getRight() - font.width(text), ClientUiTheme.textY(getY(), getHeight()), ClientUiTheme.MUTED, false);
    }

    /** The slider narrates the same value. */
    @Override protected void updateWidgetNarration(NarrationElementOutput output) { }
}
