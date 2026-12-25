package me.mrhakan.agalarhack.ui.components;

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
import net.minecraft.network.chat.MutableComponent;

/** One module: a star that lights up in its category's colour, its name, its key and what it does. */
public final class ModuleCard extends AbstractButton {
    public static final int HEIGHT = 32;
    private static final int LAMP = 21, EDGE = 17;

    private final Module module;
    private final Runnable toggle, settings;
    private final String description;

    public ModuleCard(int x, int y, int width, Module module, Runnable toggle, Runnable settings) {
        super(x, y, width, HEIGHT, Component.literal(module.getName()));
        this.module = module;
        this.toggle = toggle;
        this.settings = settings;
        var font = Minecraft.getInstance().font;
        String full = module.getDescription() == null ? "" : module.getDescription();
        description = ClientUiTheme.truncate(font, full, width - LAMP - EDGE - 2);
        if (!description.equals(full)) setTooltip(Tooltip.create(Component.literal(full)));
        setTooltipDelay(UiMotion.TOOLTIP_DELAY);
    }

    public Module module() { return module; }

    @Override protected MutableComponent createNarrationMessage() {
        return Component.literal(module.getName() + (module.isToggled() ? ", on. " : ", off. ") + module.getDescription());
    }

    @Override protected boolean isValidClickButton(MouseButtonInfo button) { return button.isLeftMouse() || button.isRightMouse() || button.isMiddleMouse(); }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (event.isMiddleMouse()) KeyCapture.begin(module, message -> { });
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
        boolean on = module.isToggled(), hot = isHighlighted() || isFocused();
        int glaze = ClientUiTheme.category(module.getCategory().name);
        int fill = hot ? ClientUiTheme.PANEL_HOVER : ClientUiTheme.PANEL;
        if (on && !ClientUiTheme.isHighContrast() && !(hot && ClientUiTheme.isRedacted())) fill = ClientUiTheme.mix(fill, glaze, 0.15);
        int border = hot ? ClientUiTheme.ACCENT : on ? ClientUiTheme.mix(ClientUiTheme.BORDER, glaze, 0.7) : ClientUiTheme.BORDER;
        ClientUiTheme.surface(g, getX(), getY(), getWidth(), getHeight(), fill, border);

        int lampY = getY() + HEIGHT / 2;
        ClientUiTheme.star(g, getX() + 11, lampY, 5, on ? glaze : ClientUiTheme.OFF);
        if (!on) ClientUiTheme.star(g, getX() + 11, lampY, 3, fill | 0xFF000000);

        int x = getX() + LAMP, y = getY() + 6, end = getRight() - EDGE;
        String key = module.getChord().unbound() && !KeyCapture.isFor(module) ? "" : ClientUiTheme.truncate(font, KeyCapture.label(module), getWidth() / 2);
        if (!key.isEmpty()) {
            int keyWidth = font.width(key);
            g.text(font, key, end - keyWidth, y, ClientUiTheme.accent(hot), false);
            end -= keyWidth + 5;
        }
        String name = ClientUiTheme.truncate(font, module.getName(), end - x);
        g.text(font, name, x, y, ClientUiTheme.text(hot), false);
        x += font.width(name) + 6;
        if (module.getBooleanSetting("favorite", false) && x + 6 < end) {
            ClientUiTheme.star(g, x + 2, y + 3, 2, ClientUiTheme.WARNING);
            x += 10;
        }
        // Worded as a fact about verification rather than a judgement of quality.
        if (module.isExperimental() && x + font.width("untested") < end) g.text(font, "untested", x, y, hot && ClientUiTheme.isRedacted() ? ClientUiTheme.HOT_ACCENT : ClientUiTheme.WARNING, false);
        g.text(font, description, getX() + LAMP, getY() + 18, ClientUiTheme.muted(hot), false);

        boolean edge = hot && onEdge(g.mouseX());
        for (int dot = -1; dot <= 1; dot++) {
            int dotY = lampY - 1 + dot * 4;
            g.fill(getRight() - 10, dotY, getRight() - 8, dotY + 2, edge ? ClientUiTheme.HOT_ACCENT : ClientUiTheme.muted(hot));
        }
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
