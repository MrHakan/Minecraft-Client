package me.mrhakan.agalarhack.skin;

import java.util.List;
import me.mrhakan.agalarhack.services.ThemeService.Style;
import me.mrhakan.agalarhack.ui.Box;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * How a style looks on Minecraft's own interface: the pictures it brings, and what no picture can do.
 *
 * <p>{@link GameDress} asks these questions while the game draws, and only while the skin is worn.
 */
interface Skin {
    static Skin of(Style style) {
        return switch (style) {
            case TILE -> null;
            case REDACTED -> RedactedSkin.INSTANCE;
            case ELDEN_RING -> EldenSkin.INSTANCE;
            case FALLOUT -> FalloutSkin.INSTANCE;
            case CYBERPUNK -> CyberpunkSkin.INSTANCE;
        };
    }

    /** The folder its pictures are in, and the name of its pack. */
    String folder();

    String title();

    /** What becomes of the pictures that are taken from the player's own game. */
    Recolour paint();

    /** How far a control lies askew, in radians, and 0 for straight. @param ours whether it is one of the client's */
    float askew(AbstractWidget widget, boolean ours);

    /** The label of a button or a slider. @param lit whether the button is pointed at and can be pressed */
    Component label(AbstractWidget widget, Component message, boolean lit);

    /** Whatever a line of text that a screen writes on a picture stands on. */
    void ground(GuiGraphicsExtractor g, StringWidget text, Screen screen);

    /** What is behind the menus while there is no world. */
    void backdrop(GuiGraphicsExtractor g, Screen screen, boolean still);

    /** What lies over the world behind a menu. */
    void veil(GuiGraphicsExtractor g, Screen screen);

    /** Something of the skin's own under what a screen shows. */
    default void under(GuiGraphicsExtractor g, Screen screen) { }

    /** Something of the skin's own on a screen. @param taken where the screen already has something */
    void stamp(GuiGraphicsExtractor g, Screen screen, String name, List<Box> taken);

    /** A colour the game writes in, or another one where it could not be read on this skin. */
    int ink(int colour);

    HudParts hud();

    /** What becomes of the pictures of the world, or null when they stay as they are. */
    default WorldPaint world() { return null; }

    /** Whether there is a light of the skin's own in its folder. */
    default boolean lights() { return false; }

    /** What becomes of the sounds of the game, or null when they stay as they are. What it brings itself is listed in {@code sounds.json} in its folder. */
    default SoundMood sounds() { return null; }

    /**
     * The parts of the HUD a skin draws itself. Each is called when the game would have drawn its own. Whatever it has where the game
     * has nothing, it says to {@link HudDrawing#occupy}, and the bars of bosses and the client's widgets keep clear of that.
     */
    interface HudParts {
        void hotbar(GuiGraphicsExtractor g);
        void health(GuiGraphicsExtractor g);
        void armor(GuiGraphicsExtractor g);
        void food(GuiGraphicsExtractor g);
        void air(GuiGraphicsExtractor g);
        void mount(GuiGraphicsExtractor g);
        void level(GuiGraphicsExtractor g);
        void heldItem(GuiGraphicsExtractor g);
        /** Whatever this HUD has that the game's has not. */
        default void more(GuiGraphicsExtractor g) { }
        /** How much higher the chat has to be than in the game, where it ends just over the hearts. @param width of the screen */
        default int chatUp(int width) { return 0; }
    }
}
