package me.mrhakan.agalarhack.skin;

import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.Backdrop;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientScreen;
import me.mrhakan.agalarhack.ui.RedactedStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Tape, paper and ink: buttons askew and in capitals, drawings behind the menus, a label on every screen. */
final class RedactedSkin implements Skin {
    static final RedactedSkin INSTANCE = new RedactedSkin();
    private static final int LABEL_INK = 0x0A0A0B, LABEL_RED = 0xC22F38;

    private RedactedSkin() { }

    @Override public String folder() { return "redacted"; }
    @Override public String title() { return "REDACTED"; }
    @Override public Recolour paint() { return Recolour.PAPER; }
    @Override public HudParts hud() { return RedactedHud.INSTANCE; }
    @Override public int ink(int colour) { return colour; }

    @Override
    public float askew(AbstractWidget widget, boolean ours) {
        // Lines of a list lie against each other, and a list full of crooked ones is only hard to read.
        return ours && widget.getHeight() < 15 ? 0 : RedactedStyle.tilt(widget.getMessage().getString(), widget.getWidth(), widget.getHeight(), ours ? 1 : 1.8);
    }

    /** In capitals, and red where the strip under it is white. */
    @Override
    public Component label(AbstractWidget widget, Component message, boolean lit) {
        // Capitals are wide. A label that would have to scroll for them stays as it was written.
        boolean loud = Minecraft.getInstance().font.width(Translations.capitals(message.getString())) <= widget.getWidth() - 8;
        MutableComponent written = Component.empty();
        message.visitWithoutResult((style, text) -> {
            Style shown = style.withoutShadow();
            if (lit) shown = shown.withColor(style.getColor() == null ? LABEL_RED : LABEL_INK);
            written.append(Component.literal(loud ? Translations.capitals(text) : text).withStyle(shown));
            return Optional.empty();
        }, Style.EMPTY);
        return written;
    }

    @Override
    public void ground(GuiGraphicsExtractor g, StringWidget text, Screen screen) {
        RedactedStyle.tape(g, text.getX() - 7, text.getY() + text.getHeight() / 2 - 8, text.getWidth() + 14, 15, RedactedStyle.INK);
    }

    @Override
    public void backdrop(GuiGraphicsExtractor g, Screen screen, boolean still) {
        Backdrop picture = screen instanceof TitleScreen ? RedactedStyle.TITLE : screen instanceof ClientScreen || screen.getClass().getName().contains(".options.") ? RedactedStyle.SETTINGS : RedactedStyle.WORLDS;
        picture.draw(g, screen.width, screen.height, still);
    }

    @Override public void veil(GuiGraphicsExtractor g, Screen screen) { RedactedStyle.PAUSED.draw(g, screen.width, screen.height, true); }

    @Override
    public void stamp(GuiGraphicsExtractor g, Screen screen, String name, List<Box> taken) {
        // The client says where one is on its tabs, and what is under the label is meant to be read.
        if (!(screen instanceof TitleScreen || screen instanceof ClientScreen)) RedactedStyle.label(g, screen.getFont(), screen.width, screen.height, Translations.capitals(name), taken);
    }
}
