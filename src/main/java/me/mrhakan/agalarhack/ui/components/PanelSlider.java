package me.mrhakan.agalarhack.ui.components;

import java.util.function.DoubleConsumer;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** A slider as dense as the lines around it: the line itself fills up, with the value written on it. */
public final class PanelSlider extends AbstractSliderButton {
    private final String label;
    private final double minimum, maximum;
    private final DoubleConsumer changed;

    public PanelSlider(int x, int y, int width, String label, String explanation, double minimum, double maximum, double initial, DoubleConsumer changed) {
        super(x, y, width, PanelLine.HEIGHT, Component.literal(label), maximum <= minimum ? 0 : Math.clamp((initial - minimum) / (maximum - minimum), 0, 1));
        this.label = label;
        this.minimum = minimum;
        this.maximum = maximum;
        this.changed = changed;
        setTooltip(Tooltip.create(Component.literal(explanation)));
        setTooltipDelay(UiMotion.TOOLTIP_DELAY);
        updateMessage();
    }

    private double actual() { return NumberSlider.round(minimum + value * (maximum - minimum), maximum - minimum); }
    @Override protected void updateMessage() { setMessage(Component.literal(label + ": " + NumberSlider.format(actual()))); }
    @Override protected void applyValue() { changed.accept(actual()); }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g) {
        boolean hot = isHovered() || isFocused();
        g.fill(getX(), getY(), getRight(), getBottom(), ClientUiTheme.FIELD);
        int filled = getX() + (int) Math.round(getWidth() * value);
        g.fill(getX(), getY() + 1, filled, getBottom() - 1, ClientUiTheme.mix(ClientUiTheme.FIELD, ClientUiTheme.ACCENT, hot ? 0.5 : 0.35));
        g.fill(Math.max(getX(), filled - 1), getY() + 1, Math.max(getX() + 1, filled), getBottom() - 1, ClientUiTheme.ACCENT);
        var font = Minecraft.getInstance().font;
        String number = NumberSlider.format(actual());
        int y = ClientUiTheme.textY(getY(), getHeight()), end = getRight() - 4 - font.width(number);
        g.text(font, number, end, y, ClientUiTheme.TEXT, false);
        g.text(font, ClientUiTheme.truncate(font, label, end - 5 - getX() - 8), getX() + 8, y, hot ? ClientUiTheme.TEXT : ClientUiTheme.MUTED, false);
        handleCursor(g);
    }
}
