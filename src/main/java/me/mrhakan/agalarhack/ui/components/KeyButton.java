package me.mrhakan.agalarhack.ui.components;

import java.util.function.Consumer;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.KeyCapture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A module's key, drawn as one. Press it and the next key becomes the new one, right where it is. */
public final class KeyButton extends AbstractButton implements Explained {
    private final Module module;
    private final Consumer<String> report;

    public KeyButton(int x, int y, int width, int height, Module module, Consumer<String> report) {
        super(x, y, width, height, Component.literal("Key for " + module.getName()));
        this.module = module;
        this.report = report;
    }

    @Override public String help() {
        return KeyCapture.isFor(module) ? "Press a key or a side button, with Ctrl, Shift, Alt or Super if you like. Backspace removes the key, Esc leaves it as it was."
                : "The key that switches it. Click, then press one; the middle mouse button does the same on any module";
    }

    @Override public void onPress(InputWithModifiers input) { KeyCapture.begin(module, report); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean waiting = KeyCapture.isFor(module), hot = isHighlighted() || isFocused();
        // The lip under the cap is what makes a rectangle read as a key; it goes down while it waits.
        int cap = getHeight() - 2, top = getY() + (waiting ? 2 : 0);
        ClientUiTheme.surface(g, getX(), getY() + 2, getWidth(), cap, ClientUiTheme.FIELD, ClientUiTheme.BORDER);
        ClientUiTheme.surface(g, getX(), top, getWidth(), cap, hot || waiting ? ClientUiTheme.PANEL_HOVER : ClientUiTheme.PANEL,
                waiting || hot ? ClientUiTheme.ACCENT : ClientUiTheme.BORDER);
        var font = Minecraft.getInstance().font;
        String label = ClientUiTheme.truncate(font, KeyCapture.label(module), getWidth() - 6);
        g.text(font, label, getX() + (getWidth() - font.width(label) + 1) / 2, ClientUiTheme.textY(top, cap),
                waiting ? ClientUiTheme.HOT_ACCENT : module.getChord().unbound() ? ClientUiTheme.muted(hot) : ClientUiTheme.text(hot), false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        narrateHelp(output);
    }
}
