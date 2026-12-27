package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.KeyCapture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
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
public final class PanelLine extends AbstractButton implements Explained {
    public static final int HEIGHT = 13;

    private final Supplier<String> label, value;
    private final BooleanSupplier lamp;
    private final Module module;
    private Consumer<String> say = message -> { };
    private Runnable primary = () -> { }, secondary = () -> { };
    private String help = "", fine = "";
    /** 1 for a module that can unfold, 2 for one that has, 0 for neither. */
    private int fold;

    private PanelLine(int x, int y, int width, Module module, Supplier<String> label, Supplier<String> value, BooleanSupplier lamp) {
        super(x, y, width, HEIGHT, Component.literal(label.get()));
        this.module = module;
        this.label = label;
        this.value = value;
        this.lamp = lamp;
    }

    /** A module, lit in its category's glaze while it is on, with its key at the end. */
    public static PanelLine module(int x, int y, int width, Module module) {
        PanelLine line = new PanelLine(x, y, width, module, module::getName,
                () -> KeyCapture.isFor(module) ? "Press a key\u2026" : module.getChord().unbound() ? "" : module.getBindLabel(), module::isToggled);
        return line.explain(module.getDescription());
    }

    /** A setting: its name, and its value or a lamp. @param lamp null for a setting that is not a switch */
    public static PanelLine setting(int x, int y, int width, String label, Supplier<String> value, BooleanSupplier lamp) {
        return new PanelLine(x, y, width, null, () -> label, value, lamp);
    }

    public PanelLine explain(String text) { return explain(text, ""); }

    public PanelLine explain(String text, String fine) {
        help = text == null ? "" : text;
        this.fine = fine;
        return this;
    }

    @Override public String help() { return help; }
    @Override public String fine() { return fine; }

    public PanelLine onClick(Runnable left, Runnable right) {
        primary = left;
        secondary = right;
        return this;
    }

    /** The heading of settings that are folded away under it. */
    public static PanelLine heading(int x, int y, int width, String label, Supplier<String> note, boolean unfolded) {
        PanelLine line = new PanelLine(x, y, width, null, () -> label, note, null);
        return line.folds(unfolded);
    }

    public PanelLine folds(boolean unfolded) {
        fold = unfolded ? 2 : 1;
        return this;
    }

    /** @param say told what became of a new key */
    public PanelLine telling(Consumer<String> say) {
        this.say = say;
        return this;
    }

    public Module module() { return module; }

    @Override protected boolean isValidClickButton(MouseButtonInfo button) {
        return button.isLeftMouse() || button.isRightMouse() || module != null && button.isMiddleMouse();
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (event.isMiddleMouse()) KeyCapture.begin(module, say);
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
        boolean on = lamp != null && lamp.getAsBoolean(), hot = isHighlighted() || isFocused(), own = module != null;
        int right = getRight(), y = ClientUiTheme.textY(getY(), getHeight()), middle = getY() + getHeight() / 2;
        // Settings lie in a well under their module, so that it is seen where they end.
        if (!own) g.fill(getX(), getY(), right, getBottom(), ClientUiTheme.FIELD);
        ClientUiTheme.row(g, getX(), getY(), getWidth(), getHeight(), hot, own && on);
        int ink = own ? ClientUiTheme.rowText(hot, on) : hot ? ClientUiTheme.HOT_TEXT : ClientUiTheme.MUTED;
        int quiet = own ? ClientUiTheme.rowAside(hot, on) : ClientUiTheme.accent(hot);

        int end = right - 4;
        if (fold == 2 || fold == 1 && (hot || !own)) {
            if (fold == 2) ModuleRow.arrowDown(g, right - 10, middle, quiet);
            else ModuleRow.arrow(g, right - 9, middle, quiet);
            end = right - 13;
        }
        if (!own && lamp != null) {
            ClientUiTheme.star(g, right - 8, middle, on ? 4 : 1, on ? ClientUiTheme.accent(hot) : ink);
            end = right - 16;
        }
        int x = getX() + 7;
        String name = label.get(), shown = value == null ? "" : value.get();
        if (!shown.isEmpty() && (!own || KeyCapture.isFor(module) || x + font.width(name) + 6 + font.width(shown) <= end)) {
            shown = ClientUiTheme.truncate(font, shown, Math.max(20, end - x - Math.min(font.width(name), (end - x) / 2) - 5));
            g.text(font, shown, end - font.width(shown), y, quiet, false);
            end -= font.width(shown) + 5;
        }
        g.text(font, ClientUiTheme.truncate(font, name, end - x), x, y, ink, false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        setMessage(Component.literal(label.get() + (lamp == null ? "" : lamp.getAsBoolean() ? ", on" : ", off")));
        defaultButtonNarrationText(output);
        narrateHelp(output);
    }
}
