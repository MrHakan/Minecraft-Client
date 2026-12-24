package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.KeyCapture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

/**
 * One dense line of a list: a module, or a setting unfolded under it.
 *
 * <p>What a click does is up to whoever makes the line. The middle button always binds a module's
 * key, wherever the module is listed.
 */
public final class PanelLine extends AbstractButton {
    public static final int HEIGHT = 14;

    private final Supplier<String> label, value;
    private final BooleanSupplier lamp;
    private final int glaze;
    private final Module module;
    private Runnable primary = () -> { }, secondary = () -> { };
    private BooleanSupplier selected = () -> false;
    /** 1 for a module that can unfold, 2 for one that has, 0 for neither. */
    private int fold;

    private PanelLine(int x, int y, int width, Module module, int glaze, Supplier<String> label, Supplier<String> value, BooleanSupplier lamp) {
        super(x, y, width, HEIGHT, Component.literal(label.get()));
        this.module = module;
        this.glaze = glaze;
        this.label = label;
        this.value = value;
        this.lamp = lamp;
    }

    /** A module, lit in its category's glaze while it is on, with its key at the end. */
    public static PanelLine module(int x, int y, int width, Module module) {
        PanelLine line = new PanelLine(x, y, width, module, ClientUiTheme.category(module.getCategory().name), module::getName,
                () -> KeyCapture.isFor(module) ? "Press a key\u2026" : module.getChord().unbound() ? "" : module.getBindLabel(), module::isToggled);
        return line.explain(module.getDescription());
    }

    /** A setting: its name, and its value or a lamp. @param lamp null for a setting that is not a switch */
    public static PanelLine setting(int x, int y, int width, String label, Supplier<String> value, BooleanSupplier lamp) {
        return new PanelLine(x, y, width, null, ClientUiTheme.ACCENT, () -> label, value, lamp);
    }

    public PanelLine explain(String text) {
        if (text != null && !text.isBlank()) {
            setTooltip(Tooltip.create(Component.literal(text)));
            setTooltipDelay(UiMotion.TOOLTIP_DELAY);
        }
        return this;
    }

    public PanelLine onClick(Runnable left, Runnable right) {
        primary = left;
        secondary = right;
        return this;
    }

    public PanelLine folds(boolean unfolded) {
        fold = unfolded ? 2 : 1;
        return this;
    }

    public PanelLine selectedWhen(BooleanSupplier selected) {
        this.selected = selected;
        return this;
    }

    public Module module() { return module; }

    @Override protected boolean isValidClickButton(MouseButtonInfo button) {
        return button.isLeftMouse() || button.isRightMouse() || module != null && button.isMiddleMouse();
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (event.isMiddleMouse()) KeyCapture.begin(module, message -> { });
        else if (event.isRightMouse()) secondary.run();
        else primary.run();
    }

    @Override
    public void onPress(InputWithModifiers input) {
        if (input.hasShiftDown()) secondary.run();
        else primary.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        var font = Minecraft.getInstance().font;
        boolean on = lamp != null && lamp.getAsBoolean(), hot = isHighlighted() || isFocused(), chosen = selected.getAsBoolean();
        int right = getRight(), y = ClientUiTheme.textY(getY(), getHeight());
        int ground = module == null ? ClientUiTheme.FIELD : ClientUiTheme.PANEL | 0xFF000000;
        if (module != null && on) ground = ClientUiTheme.mix(ground, glaze, ClientUiTheme.isHighContrast() ? 0 : 0.28);
        if (chosen) ground = ClientUiTheme.mix(ground, ClientUiTheme.ACCENT, 0.25);
        if (hot) ground = ClientUiTheme.hovered(ground);
        g.fill(getX(), getY(), right, getBottom(), ground);
        if (module != null && on || chosen) g.fill(getX(), getY(), getX() + 2, getBottom(), on ? glaze : ClientUiTheme.ACCENT);

        int end = right - 4;
        if (fold > 0) {
            int cx = right - 7, cy = getY() + getHeight() / 2;
            g.fill(cx - 2, cy, cx + 3, cy + 1, ClientUiTheme.muted(hot));
            if (fold == 1) g.fill(cx, cy - 2, cx + 1, cy + 3, ClientUiTheme.muted(hot));
            end = right - 13;
        }
        if (module == null && lamp != null) {
            int cx = right - 8, cy = getY() + getHeight() / 2;
            ClientUiTheme.star(g, cx, cy, 5, on ? ClientUiTheme.accent(hot) : ClientUiTheme.muted(hot));
            if (!on) ClientUiTheme.star(g, cx, cy, 3, ground);
            end = right - 16;
        }
        int x = getX() + (module == null ? 8 : 6);
        String name = label.get(), shown = value == null ? "" : value.get();
        if (!shown.isEmpty()) {
            shown = ClientUiTheme.truncate(font, shown, Math.max(20, end - x - Math.min(font.width(name), (end - x) / 2) - 5));
            g.text(font, shown, end - font.width(shown), y, ClientUiTheme.accent(hot), false);
            end -= font.width(shown) + 5;
        }
        g.text(font, ClientUiTheme.truncate(font, name, end - x), x, y, module == null && !hot ? ClientUiTheme.MUTED : ClientUiTheme.text(hot), false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        setMessage(Component.literal(label.get() + (lamp == null ? "" : lamp.getAsBoolean() ? ", on" : ", off")));
        defaultButtonNarrationText(output);
    }
}
