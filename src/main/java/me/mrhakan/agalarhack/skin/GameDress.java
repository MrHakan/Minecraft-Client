package me.mrhakan.agalarhack.skin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientScreen;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.RedactedStyle;
import me.mrhakan.agalarhack.ui.RedactedStyle.Backdrop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * What the mixins ask while the game draws its interface: the part of the skin no picture can do.
 *
 * <p>For the game's own screens all of it holds only while {@link GameSkin} is on. The client's own
 * controls follow the theme alone.
 */
public final class GameDress {
    private static final int LABEL_INK = 0x0A0A0B, LABEL_RED = 0xC22F38;
    private static final String OURS = "me.mrhakan.agalarhack.";
    private static final ClassValue<Boolean> CLIENT_WIDGET = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) { return type.getName().startsWith(OURS); }
    };

    private GameDress() { }

    // ------------------------------------------------------------------------------------- widgets

    /** Turns what is about to be drawn, if this widget is one that lies crooked. @return whether it did */
    public static boolean turn(GuiGraphicsExtractor g, AbstractWidget widget) {
        if (!(widget instanceof AbstractButton || widget instanceof AbstractSliderButton)) return false;
        boolean ours = CLIENT_WIDGET.get(widget.getClass());
        if (ours ? !ClientUiTheme.isRedacted() : !GameSkin.worn()) return false;
        // Lines of a list lie against each other, and a list full of crooked ones is only hard to read.
        if (ours && widget.getHeight() < 15) return false;
        float angle = RedactedStyle.tilt(widget.getMessage().getString(), widget.getWidth(), widget.getHeight(), ours ? 1 : 1.8);
        g.pose().pushMatrix();
        g.pose().rotateAbout(angle, widget.getX() + widget.getWidth() / 2f, widget.getY() + widget.getHeight() / 2f);
        return true;
    }

    /** The label of one of the game's buttons and sliders: in capitals, and red where the strip under it is white. */
    public static Component label(AbstractWidget widget, Component message) {
        boolean button = widget instanceof AbstractButton;
        if (!GameSkin.worn() || !button && !(widget instanceof AbstractSliderButton)) return message;
        boolean white = button && widget.isActive() && widget.isHighlighted();
        // Capitals are wide. A label that would have to scroll for them stays as it was written.
        boolean loud = Minecraft.getInstance().font.width(Translations.capitals(message.getString())) <= widget.getWidth() - 8;
        MutableComponent written = Component.empty();
        message.visitWithoutResult((style, text) -> {
            Style shown = style.withoutShadow();
            if (white) shown = shown.withColor(style.getColor() == null ? LABEL_RED : LABEL_INK);
            written.append(Component.literal(loud ? Translations.capitals(text) : text).withStyle(shown));
            return Optional.empty();
        }, Style.EMPTY);
        return written;
    }

    public static void strip(GuiGraphicsExtractor g, StringWidget widget) {
        if (!GameSkin.worn() || widget.getMessage().getString().isBlank()) return;
        Screen screen = Minecraft.getInstance().gui.screen();
        if (screen instanceof AbstractContainerScreen<?>) return;
        RedactedStyle.tape(g, widget.getX() - 7, widget.getY() + widget.getHeight() / 2 - 8, widget.getWidth() + 14, 15, RedactedStyle.INK);
    }

    // ------------------------------------------------------------------------------------- screens

    /** Whether what is behind a menu is a drawing and not the world. */
    public static boolean drawn() { return GameSkin.worn() && Minecraft.getInstance().level == null; }

    public static boolean backdrop(GuiGraphicsExtractor g, Screen screen) {
        if (!drawn()) return false;
        RedactedStyle.backdrop(g, picture(screen), screen.width, screen.height, !moves());
        return true;
    }

    private static Backdrop picture(Screen screen) {
        if (screen instanceof TitleScreen) return Backdrop.TITLE;
        String from = screen.getClass().getName();
        return screen instanceof ClientScreen || from.contains(".options.") ? Backdrop.SETTINGS : Backdrop.WORLDS;
    }

    static boolean moves() {
        return ClientServices.registry().find(ThemeService.class).map(themes -> themes.current().motionEnabled()).orElse(false);
    }

    public static boolean veil(GuiGraphicsExtractor g, Screen screen) {
        if (!GameSkin.worn() || Minecraft.getInstance().level == null) return false;
        RedactedStyle.backdrop(g, Backdrop.PAUSED, screen.width, screen.height, true);
        return true;
    }

    /** The label with the name of the screen, if nothing the player needs is in its place. */
    public static void stamp(GuiGraphicsExtractor g, Screen screen) {
        if (!(screen instanceof ClientScreen ? ClientUiTheme.isRedacted() : GameSkin.worn()) || screen instanceof AbstractContainerScreen<?>) return;
        String name = screen instanceof TitleScreen ? "" : screen.getTitle().getString();
        if (name.isBlank()) return;
        List<Box> taken = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            var place = child.getRectangle();
            if (place.width() > 0) taken.add(new Box(place.left(), place.top(), place.width(), place.height()));
        }
        RedactedStyle.label(g, screen.getFont(), screen.width, screen.height, Translations.capitals(name), taken);
    }
}
