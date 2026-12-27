package me.mrhakan.agalarhack.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import me.mrhakan.agalarhack.ui.components.ColorSwatch;
import me.mrhakan.agalarhack.ui.components.ColorValue;
import me.mrhakan.agalarhack.ui.components.RowPane;
import me.mrhakan.agalarhack.ui.components.UiButton;
import me.mrhakan.agalarhack.ui.components.UiField;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/** Hue, saturation, brightness and opacity, with the exact value and the colours used this session. */
public final class ColorPickerScreen extends WindowScreen {
    private static final List<Integer> RECENT = new ArrayList<>();
    private static final int REMEMBERED = 8;

    private final int before;
    private final IntConsumer apply;
    private int color;
    /** Kept apart from the colour: at zero brightness every hue is the same black, and the hue would be lost. */
    private final float[] hsv;
    private UiField hex;

    public ColorPickerScreen(Screen parent, int initial, IntConsumer apply) {
        super(parent, "Color", 340, 230);
        before = color = initial;
        this.apply = apply;
        hsv = ColorValue.hsv(initial);
    }

    @Override protected int emblem() { return color | 0xFF000000; }
    @Override protected String hint() { return "On the left what it was, on the right what it will be"; }
    @Override protected int bannerHeight() { return 25; }

    @Override
    protected void drawBanner(GuiGraphicsExtractor g, Box banner) {
        int half = banner.width() / 2;
        ColorSwatch.fillChecked(g, banner.x() + 1, banner.y() + 1, half - 1, 18, before);
        ColorSwatch.fillChecked(g, banner.x() + half, banner.y() + 1, banner.width() - half - 1, 18, color);
        ClientUiTheme.surface(g, banner.x(), banner.y(), banner.width(), 20, 0, ClientUiTheme.BORDER);
    }

    @Override
    protected void build() {
        channel("Hue", 360, 0);
        channel("Saturation", 100, 1);
        channel("Brightness", 100, 2);
        rows.sliderRow("Opacity", "", 0, 255, color >>> 24, value -> {
            color = color & 0xFFFFFF | (int) Math.round(value) << 24;
            showHex();
        });
        rows.row("Hex", "", box -> {
            hex = new UiField(font, box.x(), RowPane.CONTROL_Y, box.width(), RowPane.CONTROL, "Hex");
            hex.setMaxLength(9);
            hex.show(ColorValue.hex(color));
            hex.onCommit(this::parse);
            return List.of(hex);
        });
        if (!RECENT.isEmpty()) {
            rows.row("Recent", "", box -> {
                List<AbstractWidget> swatches = new ArrayList<>();
                int size = 17, fit = Math.min(RECENT.size(), (box.width() + 3) / (size + 3));
                for (int i = 0; i < fit; i++) {
                    int recent = RECENT.get(i);
                    swatches.add(new ColorSwatch(box.right() - (i + 1) * (size + 3) + 3, RowPane.CONTROL_Y, size, size, ColorValue.hex(recent),
                            () -> recent, false, () -> choose(recent)));
                }
                return swatches;
            });
        }
        action(UiButton.plain("Copy", () -> {
            minecraft.keyboardHandler.setClipboard(ColorValue.hex(color));
            say("Copied " + ColorValue.hex(color), true);
        }));
        action(UiButton.plain("Paste", () -> parse(minecraft.keyboardHandler.getClipboard())));
        action(UiButton.primary("Use color", this::use));
    }

    private void channel(String title, int maximum, int index) {
        rows.sliderRow(title, "", 0, maximum, hsv[index] * maximum, value -> {
            hsv[index] = (float) (value / maximum);
            color = ColorValue.hsv(hsv[0], hsv[1], hsv[2], color >>> 24);
            showHex();
        });
    }

    private void showHex() { if (hex != null) hex.show(ColorValue.hex(color)); }

    private void parse(String text) {
        try {
            choose(ColorValue.parse(text));
        } catch (IllegalArgumentException invalid) {
            showHex();
            say("Use #RRGGBB or #RRGGBBAA", false);
        }
    }

    private void choose(int chosen) {
        color = chosen;
        float[] parts = ColorValue.hsv(chosen);
        System.arraycopy(parts, 0, hsv, 0, 3);
        say("", true);
        refresh();
    }

    private void use() {
        RECENT.remove((Integer) color);
        RECENT.addFirst(color);
        while (RECENT.size() > REMEMBERED) RECENT.removeLast();
        apply.accept(color);
        onClose();
    }
}
