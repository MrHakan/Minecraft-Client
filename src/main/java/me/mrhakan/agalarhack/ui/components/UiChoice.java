package me.mrhakan.agalarhack.ui.components;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

/** Steps through a short list in place: click for the next value, right-click for the one before. */
public final class UiChoice extends AbstractButton implements Hinted {
    private final String name;
    private final List<String> choices;
    private final Supplier<String> value;
    private final Consumer<String> change;
    private boolean labelled;

    public UiChoice(int x, int y, int width, int height, String name, List<String> choices, Supplier<String> value,
                    Consumer<String> change) {
        super(x, y, width, height, Component.literal(name));
        this.name = name;
        this.choices = List.copyOf(choices);
        this.value = value;
        this.change = change;
        setTooltipDelay(UiMotion.TOOLTIP_DELAY);
        describe();
    }

    /** Shows the name in front of the value too, where there is no row label beside it and there is room. */
    public UiChoice labelled() {
        labelled = true;
        return this;
    }

    private String help = "";
    @Override public void explain(String text) { help = text == null ? "" : text; }

    private void describe() {
        String current = value.get();
        setMessage(Component.literal(name + ": " + current));
        StringBuilder all = new StringBuilder(name);
        for (String choice : choices) all.append('\n').append(choice.equalsIgnoreCase(current) ? "» " : "   ").append(choice);
        setTooltip(Tooltip.create(Component.literal(all.toString())));
    }

    /** @return the choice {@code step} places on from the current one, wrapping at both ends */
    public static String step(List<String> choices, String current, int step) {
        if (choices.isEmpty()) return current;
        int index = 0;
        for (int i = 0; i < choices.size(); i++) if (choices.get(i).equalsIgnoreCase(current)) index = i;
        return choices.get(Math.floorMod(index + step, choices.size()));
    }

    @Override protected boolean isValidClickButton(MouseButtonInfo button) { return button.isLeftMouse() || button.isRightMouse(); }

    @Override
    public void onPress(InputWithModifiers input) {
        boolean back = input instanceof net.minecraft.client.input.MouseButtonEvent mouse && mouse.isRightMouse()
                || input.hasShiftDown();
        change.accept(step(choices, value.get(), back ? -1 : 1));
        describe();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        boolean hot = isHighlighted() || isFocused();
        ClientUiTheme.surface(g, getX(), getY(), getWidth(), getHeight(),
                hot ? ClientUiTheme.PANEL_HOVER : ClientUiTheme.FIELD, hot ? ClientUiTheme.ACCENT : ClientUiTheme.FIELD);
        var font = Minecraft.getInstance().font;
        int y = ClientUiTheme.textY(getY(), getHeight());
        int x = getX() + 6, room = getWidth() - 20;
        String current = value.get();
        if (labelled && font.width(name) + 5 + font.width(current) <= room) {
            g.text(font, name, x, y, ClientUiTheme.muted(hot), false);
            x += font.width(name) + 5;
            room -= font.width(name) + 5;
        }
        g.text(font, ClientUiTheme.truncate(font, current, room), x, y, ClientUiTheme.text(hot), false);
        // Two chevrons, stacked: the sign for "there are more of these".
        int cx = getRight() - 8, cy = getY() + getHeight() / 2;
        int ink = hot ? ClientUiTheme.HOT_ACCENT : ClientUiTheme.MUTED;
        for (int i = 0; i < 3; i++) {
            g.fill(cx - i, cy - 4 + i, cx - i + 1, cy - 3 + i, ink);
            g.fill(cx + i, cy - 4 + i, cx + i + 1, cy - 3 + i, ink);
            g.fill(cx - i, cy + 3 - i, cx - i + 1, cy + 4 - i, ink);
            g.fill(cx + i, cy + 3 - i, cx + i + 1, cy + 4 - i, ink);
        }
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        if (!help.isBlank()) output.add(NarratedElementType.HINT, Component.literal(help));
    }
}
