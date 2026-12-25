package me.mrhakan.agalarhack.skin;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

/**
 * What the mixins ask while the game draws its interface: the part of a skin no picture can do.
 *
 * <p>For the game's own screens all of it holds only while a skin is worn. The client's own controls
 * and screens follow the theme alone, which may have a style and leave the game as it is.
 */
public final class GameDress {
    private static final String OURS = "me.mrhakan.agalarhack.";
    private static final ClassValue<Boolean> CLIENT_WIDGET = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) { return type.getName().startsWith(OURS); }
    };

    private GameDress() { }

    /** The skin of the theme in use, for what is the client's own, or null. */
    private static Skin themes() {
        return ClientServices.registry().find(ThemeService.class).map(ThemeService::current).filter(theme -> !theme.highContrast).map(theme -> Skin.of(theme.style)).orElse(null);
    }

    // ------------------------------------------------------------------------------------- widgets

    /** Turns what is about to be drawn, if this widget is one that lies crooked. @return whether it did */
    public static boolean turn(GuiGraphicsExtractor g, AbstractWidget widget) {
        if (!(widget instanceof AbstractButton || widget instanceof AbstractSliderButton)) return false;
        boolean ours = CLIENT_WIDGET.get(widget.getClass());
        Skin skin = ours ? themes() : GameSkin.skin();
        float angle = skin == null ? 0 : skin.askew(widget, ours);
        if (angle == 0) return false;
        g.pose().pushMatrix();
        g.pose().rotateAbout(angle, widget.getX() + widget.getWidth() / 2f, widget.getY() + widget.getHeight() / 2f);
        return true;
    }

    /** The label of one of the game's buttons and sliders. */
    public static Component label(AbstractWidget widget, Component message) {
        Skin skin = GameSkin.skin();
        boolean button = widget instanceof AbstractButton;
        if (skin == null || !button && !(widget instanceof AbstractSliderButton)) return message;
        return skin.label(widget, message, button && widget.isActive() && widget.isHighlighted());
    }

    public static void strip(GuiGraphicsExtractor g, StringWidget text) {
        Skin skin = GameSkin.skin();
        Screen screen = Minecraft.getInstance().gui.screen();
        if (skin != null && !(screen instanceof AbstractContainerScreen<?>) && !text.getMessage().getString().isBlank()) skin.ground(g, text, screen);
    }

    /** The colour a text is written in. */
    public static int ink(int colour) {
        Skin skin = GameSkin.skin();
        return skin == null ? colour : skin.ink(colour);
    }

    // ------------------------------------------------------------------------------------- screens

    /** Whether what is behind a menu is a drawing and not the world. */
    public static boolean drawn() { return GameSkin.skin() != null && Minecraft.getInstance().level == null; }

    public static boolean backdrop(GuiGraphicsExtractor g, Screen screen) {
        if (!drawn()) return false;
        GameSkin.skin().backdrop(g, screen, !moves());
        return true;
    }

    static boolean moves() {
        return ClientServices.registry().find(ThemeService.class).map(themes -> themes.current().motionEnabled()).orElse(false);
    }

    public static boolean veil(GuiGraphicsExtractor g, Screen screen) {
        if (GameSkin.skin() == null || Minecraft.getInstance().level == null) return false;
        GameSkin.skin().veil(g, screen);
        return true;
    }

    public static void under(GuiGraphicsExtractor g, Screen screen) {
        if (GameSkin.skin() != null) GameSkin.skin().under(g, screen);
    }

    public static void stamp(GuiGraphicsExtractor g, Screen screen) {
        Skin skin = screen instanceof ClientScreen ? themes() : GameSkin.skin();
        String name = screen.getTitle().getString();
        if (skin == null || screen instanceof AbstractContainerScreen<?> || name.isBlank()) return;
        List<Box> taken = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            var place = child.getRectangle();
            if (place.width() > 0) taken.add(new Box(place.left(), place.top(), place.width(), place.height()));
        }
        skin.stamp(g, screen, name, taken);
    }
}
