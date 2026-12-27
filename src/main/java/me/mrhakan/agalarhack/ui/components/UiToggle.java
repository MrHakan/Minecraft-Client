package me.mrhakan.agalarhack.ui.components;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import me.mrhakan.agalarhack.services.ScreenTransition;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/**
 * A switch whose knob is the star.
 *
 * <p>Reads its value every frame rather than remembering it, so a module switched off by a keybind
 * or by its own failure while the screen is open shows as off.
 */
public final class UiToggle extends AbstractButton implements Hinted {
    public static final int WIDTH = 26, HEIGHT = 13;
    private static final int KNOB = 5;

    private final String name;
    private final BooleanSupplier value;
    private final Consumer<Boolean> change;
    private boolean shown;
    private long changedAt = Long.MIN_VALUE;

    public UiToggle(int x, int y, String name, BooleanSupplier value, Consumer<Boolean> change) {
        super(x, y, WIDTH, HEIGHT, Component.literal(name));
        this.name = name;
        this.value = value;
        this.change = change;
        shown = value.getAsBoolean();
        describe();
    }

    private String help = "";
    @Override public void explain(String text) { help = text == null ? "" : text; }

    private void describe() { setMessage(Component.literal(name + (shown ? ": on" : ": off"))); }

    @Override public void onPress(InputWithModifiers input) { change.accept(!value.getAsBoolean()); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        long now = UiMotion.now();
        if (value.getAsBoolean() != shown) {
            shown = !shown;
            changedAt = now;
            describe();
        }
        double travel = changedAt == Long.MIN_VALUE ? 1
                : ScreenTransition.ease(ScreenTransition.progress(now - changedAt, UiMotion.duration()));
        double on = shown ? travel : 1 - travel;
        boolean hot = isHighlighted() || isFocused();
        int track = ClientUiTheme.mix(ClientUiTheme.FIELD, ClientUiTheme.ACCENT, 0.45 * on);
        int border = hot ? ClientUiTheme.ACCENT : ClientUiTheme.mix(ClientUiTheme.BORDER, ClientUiTheme.ACCENT, on);
        // The track is thinner than the knob, so the star's points stay visible against the row.
        ClientUiTheme.surface(g, getX(), getY() + 2, getWidth(), getHeight() - 4, track, border);
        int left = getX() + KNOB, right = getRight() - KNOB - 1;
        int knob = (int) Math.round(left + (right - left) * on), middle = getY() + getHeight() / 2;
        ClientUiTheme.star(g, knob, middle, KNOB, ClientUiTheme.mix(ClientUiTheme.MUTED, ClientUiTheme.isHighContrast() ? ClientUiTheme.ACCENT : ClientUiTheme.TEXT, on));
        // Hollow when off, so the state does not rest on colour alone.
        if (on < 0.5) ClientUiTheme.star(g, knob, middle, 2, ClientUiTheme.FIELD);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        if (!help.isBlank()) output.add(NarratedElementType.HINT, Component.literal(help));
    }
}
