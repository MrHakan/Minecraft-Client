package me.mrhakan.agalarhack.ui.components;

import java.util.function.DoubleConsumer;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * A track with a star on it. Keyboard focus, narration and dragging are vanilla's; showing the number
 * and saving it belong to whoever owns the slider.
 */
public final class NumberSlider extends AbstractSliderButton implements Hinted {
    public static final int HEIGHT = 15;
    private static final int KNOB = 4;
    private final String label;
    private final double minimum, maximum;
    private final DoubleConsumer changed;

    public NumberSlider(int x, int y, int width, String label, double minimum, double maximum, double initial,
                        DoubleConsumer changed) {
        super(x, y, width, HEIGHT, Component.literal(label), fraction(minimum, maximum, initial));
        this.label = label;
        this.minimum = minimum;
        this.maximum = maximum;
        this.changed = changed;
        updateMessage();
    }

    private String help = "";
    @Override public void explain(String text) { help = text == null ? "" : text; }

    @Override public void updateWidgetNarration(NarrationElementOutput output) {
        super.updateWidgetNarration(output);
        if (!help.isBlank()) output.add(NarratedElementType.HINT, Component.literal(help));
    }

    private static double fraction(double minimum, double maximum, double value) {
        return maximum <= minimum ? 0 : Math.clamp((value - minimum) / (maximum - minimum), 0, 1);
    }

    /** Moves the knob to a value that came from somewhere else, without reporting it back. */
    public void show(double value) {
        this.value = fraction(minimum, maximum, value);
        updateMessage();
    }

    public double actual() { return round(minimum + value * (maximum - minimum), maximum - minimum); }

    /**
     * Rounds to what a drag can meaningfully choose: whole numbers across a wide range, hundredths
     * across a narrow one. A slider that lands on 37.4183 is offering precision nobody asked for.
     */
    static double round(double value, double range) {
        double step = range >= 200 ? 1 : range >= 20 ? 0.1 : range >= 1 ? 0.01 : 0.0001;
        return Math.round(Math.round(value / step) * step * 10000.0) / 10000.0;
    }

    /** "3" rather than "3.0", and no trailing zeros. */
    public static String format(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1e15) return Long.toString((long) value);
        return new java.math.BigDecimal(Double.toString(value)).stripTrailingZeros().toPlainString();
    }

    @Override protected void updateMessage() { setMessage(Component.literal(label + ": " + format(actual()))); }
    @Override protected void applyValue() { changed.accept(actual()); }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g) {
        boolean hot = isHovered() || isFocused();
        int middle = getY() + getHeight() / 2;
        int left = getX() + 4, right = getRight() - 5;
        int knob = (int) Math.round(left + (right - left) * value);
        g.fill(getX(), middle, getRight(), middle + 1, ClientUiTheme.withAlpha(ClientUiTheme.ASIDE, 0x80));
        g.fill(getX(), middle - 1, knob, middle + 2, ClientUiTheme.ACCENT);
        ClientUiTheme.star(g, knob, middle, KNOB + 1, ClientUiTheme.BACKGROUND);
        ClientUiTheme.star(g, knob, middle, KNOB, hot ? ClientUiTheme.HEADING : ClientUiTheme.ACCENT);
        handleCursor(g);
    }
}
