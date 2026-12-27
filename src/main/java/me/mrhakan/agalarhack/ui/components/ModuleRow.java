package me.mrhakan.agalarhack.ui.components;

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
import net.minecraft.network.chat.MutableComponent;

/**
 * One module in a list: its name, a lamp while it is on, and its key.
 *
 * <p>One that is off is a quiet word and nothing else, so what is on is seen without looking for it.
 * What it does is said at the foot of the window.
 */
public final class ModuleRow extends AbstractButton implements Explained {
    public static final int HEIGHT = 16;
    private static final int NAME = 15, EDGE = 14;

    private final Module module;
    private final Runnable toggle, settings;
    private final String place;
    private final java.util.function.BooleanSupplier chosen;
    private final java.util.function.Consumer<String> say;
    private java.util.function.BooleanSupplier offered = () -> false;

    /** @param place where it belongs, for a list of modules from everywhere, or "" @param chosen whether its settings are open @param say told what became of a new key */
    public ModuleRow(int x, int y, int width, Module module, String place, java.util.function.BooleanSupplier chosen, Runnable toggle, Runnable settings,
                     java.util.function.Consumer<String> say) {
        super(x, y, width, HEIGHT, Component.literal(module.getName()));
        this.module = module;
        this.place = place;
        this.chosen = chosen;
        this.toggle = toggle;
        this.settings = settings;
        this.say = say;
    }

    /** While this holds, Enter switches it without being on it, and it is shown that this is so. */
    public void offeredWhen(java.util.function.BooleanSupplier offered) { this.offered = offered; }

    public Module module() { return module; }
    @Override public String help() { return module.getDescription() == null ? "" : module.getDescription(); }
    /** Worded as a fact about verification rather than a judgement of quality. */
    @Override public String fine() { return module.isExperimental() ? "Not yet verified in a running game" : ""; }

    @Override protected MutableComponent createNarrationMessage() {
        return Component.literal(module.getName() + (module.isToggled() ? ", on. " : ", off. ") + help());
    }

    @Override protected boolean isValidClickButton(MouseButtonInfo button) { return button.isLeftMouse() || button.isRightMouse() || button.isMiddleMouse(); }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (event.isMiddleMouse()) KeyCapture.begin(module, say);
        else if (event.isRightMouse() || onEdge(event.x())) settings.run();
        else toggle.run();
    }

    /** From the keyboard: Enter or Space switches it, with Shift held it opens the settings. */
    @Override
    public void onPress(InputWithModifiers input) {
        if (input.hasShiftDown()) settings.run();
        else toggle.run();
    }

    private boolean onEdge(double x) { return x >= getRight() - EDGE; }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        var font = Minecraft.getInstance().font;
        boolean on = module.isToggled(), hot = isHighlighted() || isFocused(), open = chosen.getAsBoolean();
        // One whose settings are open looks pointed at for as long as they are. It need not be on.
        hot |= open;
        ClientUiTheme.row(g, getX(), getY(), getWidth(), getHeight(), hot, on);
        if (!hot && offered.getAsBoolean()) ClientUiTheme.glimmer(g, getX(), getY(), getWidth(), getHeight());
        int middle = getY() + HEIGHT / 2, y = ClientUiTheme.textY(getY(), HEIGHT);
        int ink = ClientUiTheme.rowText(hot, on), quiet = ClientUiTheme.rowAside(hot, on);
        boolean inverse = hot && ClientUiTheme.hoverWins();
        if (on) ClientUiTheme.star(g, getX() + 8, middle, 3, inverse ? ClientUiTheme.HOT_TEXT : ClientUiTheme.ACCENT);

        int end = getRight() - 5;
        // The way to the settings shows itself where it is needed, not twenty times down the list.
        if (hot) {
            arrow(g, getRight() - 8, middle, isHovered() && onEdge(g.mouseX()) ? ClientUiTheme.HOT_ACCENT : quiet);
            end = getRight() - EDGE;
        }
        int x = getX() + NAME;
        boolean waiting = KeyCapture.isFor(module);
        String aside = waiting || !module.getChord().unbound() ? KeyCapture.label(module) : place;
        String name = ClientUiTheme.truncate(font, module.getName(), end - x);
        g.text(font, name, x, y, ink, false);
        x += font.width(name);
        if (module.getBooleanSetting("favorite", false) && x + 10 < end) {
            ClientUiTheme.star(g, x + 7, middle, 2, inverse ? ClientUiTheme.HOT_TEXT : ClientUiTheme.onGround(ClientUiTheme.WARNING));
            x += 12;
        }
        // Whole or not at all: half a key says nothing.
        if (!aside.isEmpty() && x + 6 + font.width(aside) <= end) {
            g.text(font, aside, end - font.width(aside), y, waiting ? ClientUiTheme.accent(hot) : quiet, false);
        }
    }

    /** A chevron that points right. */
    static void arrow(GuiGraphicsExtractor g, int x, int middle, int ink) {
        for (int i = -3; i <= 3; i++) g.fill(x + 3 - Math.abs(i), middle + i, x + 5 - Math.abs(i), middle + i + 1, ink);
    }

    /** The same, pointing down, for something that is folded out. */
    public static void arrowDown(GuiGraphicsExtractor g, int x, int middle, int ink) {
        for (int i = -3; i <= 3; i++) g.fill(x + 3 + i, middle + 1 - Math.abs(i), x + 4 + i, middle + 3 - Math.abs(i), ink);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
