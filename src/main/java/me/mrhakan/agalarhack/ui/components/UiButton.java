package me.mrhakan.agalarhack.ui.components;

import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A themed button. Focus, narration, sound and keyboard activation are vanilla's. */
public final class UiButton extends AbstractButton implements Explained {
    public static final int HEIGHT = 18;
    private static final int PADDING = 8;

    public enum Style {
        /** The default. */
        PLAIN,
        /** The one action a screen exists for. At most one per screen. */
        PRIMARY,
        /** Destroys something. */
        DANGER,
        /** Navigation and minor actions: no surface until it is pointed at. */
        QUIET
    }

    private final Style style;
    private final Runnable action;
    private java.util.function.BooleanSupplier useful;
    private String explicitTooltip, help = "";

    public UiButton(String label, Style style, Runnable action) {
        super(0, 0, preferredWidth(label), HEIGHT, Component.literal(label));
        this.style = style;
        this.action = action;
    }

    public static UiButton plain(String label, Runnable action) { return new UiButton(label, Style.PLAIN, action); }
    public static UiButton primary(String label, Runnable action) { return new UiButton(label, Style.PRIMARY, action); }
    public static UiButton danger(String label, Runnable action) { return new UiButton(label, Style.DANGER, action); }
    public static UiButton quiet(String label, Runnable action) { return new UiButton(label, Style.QUIET, action); }

    private static int preferredWidth(String label) {
        return Minecraft.getInstance().font.width(ClientUiTheme.label(label)) + PADDING * 2;
    }

    public UiButton bounds(int x, int y, int width, int height) {
        setRectangle(width, height, x, y);
        refreshTooltip();
        return this;
    }

    public UiButton tooltip(String text) {
        explicitTooltip = text;
        refreshTooltip();
        return this;
    }

    /** Can only be pressed while there is something for it to do. */
    public UiButton activeWhen(java.util.function.BooleanSupplier useful) {
        this.useful = useful;
        active = useful.getAsBoolean();
        return this;
    }

    public void setLabel(String label) {
        setMessage(Component.literal(label));
        refreshTooltip();
    }

    /** A label that had to be cut is still readable by pointing at it. */
    private void refreshTooltip() {
        String label = getMessage().getString();
        boolean cut = Minecraft.getInstance().font.width(label) > getWidth() - 6;
        String text = explicitTooltip != null ? explicitTooltip : cut ? label : null;
        help = text == null ? "" : text;
    }

    @Override public String help() { return help; }

    @Override public void onPress(InputWithModifiers input) { action.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        if (useful != null) active = useful.getAsBoolean();
        boolean hot = isActive() && (isHighlighted() || isFocused());
        int fill, border, ink;
        switch (style) {
            case PRIMARY -> {
                fill = hot ? ClientUiTheme.mix(ClientUiTheme.ACCENT, ClientUiTheme.TEXT, 0.25) : ClientUiTheme.ACCENT;
                border = hot ? ClientUiTheme.TEXT : ClientUiTheme.ACCENT;
                ink = ClientUiTheme.ON_ACCENT;
            }
            case DANGER -> {
                fill = hot ? ClientUiTheme.mix(ClientUiTheme.PANEL, ClientUiTheme.DANGER, 0.22) : ClientUiTheme.PANEL;
                border = hot ? ClientUiTheme.DANGER : fill;
                ink = ClientUiTheme.DANGER;
            }
            case QUIET -> {
                fill = hot ? ClientUiTheme.PANEL_HOVER : 0;
                border = hot ? ClientUiTheme.ACCENT : 0;
                ink = hot ? ClientUiTheme.HOT_TEXT : ClientUiTheme.ASIDE;
            }
            default -> {
                fill = hot ? ClientUiTheme.PANEL_HOVER : ClientUiTheme.PANEL;
                border = hot ? ClientUiTheme.ACCENT : ClientUiTheme.isHighContrast() ? ClientUiTheme.BORDER : fill;
                ink = ClientUiTheme.text(hot);
            }
        }
        if (!active) {
            fill = border = style == Style.QUIET ? 0 : ClientUiTheme.PANEL;
            ink = ClientUiTheme.mix(ClientUiTheme.PANEL | 0xFF000000, ClientUiTheme.MUTED, 0.55);
        }
        if (fill != 0) ClientUiTheme.surface(g, getX(), getY(), getWidth(), getHeight(), fill, border);
        var font = Minecraft.getInstance().font;
        String label = ClientUiTheme.label(font, getMessage().getString(), getWidth() - 6);
        g.text(font, label, getX() + (getWidth() - font.width(label) + 1) / 2, ClientUiTheme.textY(getY(), getHeight()), ink, false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        narrateHelp(output);
    }
}
