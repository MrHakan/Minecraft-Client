package me.mrhakan.agalarhack.ui;

import me.mrhakan.agalarhack.services.ThemeService.Style;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * What the shapes of the client are made of, for a theme that is more than its colours.
 *
 * <p>{@link ClientUiTheme} draws tiles by itself and hands every shape over to the look when there is
 * one. A look takes the colours it is given, so it can be worn with any palette.
 */
public interface Look {
    static Look of(Style style) {
        return switch (style) {
            case TILE -> null;
            case REDACTED -> RedactedLook.INSTANCE;
            case ELDEN_RING -> EldenLook.INSTANCE;
            case FALLOUT -> FalloutLook.INSTANCE;
            case CYBERPUNK -> CyberpunkLook.INSTANCE;
        };
    }

    /** Has the last word on the colours the theme came to. */
    void colours();

    /** A fill while the mouse is on it. */
    int hovered(int fill);

    /** Whether a chosen thing looks pointed at rather than chosen while the mouse is on it. */
    boolean hoverWins();

    /** @param mark the colour of a border that says something, or 0 for an ordinary one */
    void surface(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark);

    /** A line of a list that is pointed at, on or chosen; one that is none of these is not drawn at all. @param mark as above */
    void row(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark);

    void window(GuiGraphicsExtractor g, Box box);

    /** What lies between the world and a window. */
    void veil(GuiGraphicsExtractor g, int width, int height);

    /** The sign that is a star elsewhere: a lamp, a knob, a bullet. */
    void sign(GuiGraphicsExtractor g, int cx, int cy, int size, int colour);

    /** A label as this look writes it. @param text English, or already as it is to be */
    String label(String text);

    /** The same for a text in the language of the game. */
    String translated(String text);

    /** The title of a window over whatever sets it off. {@code x} is where its sign starts. */
    void title(GuiGraphicsExtractor g, Font font, String words, int x, int middle, int emblem);

    /** The heading of a section of a list. */
    void section(GuiGraphicsExtractor g, Font font, String words, int x, int y, int right);

    /** What a line of the HUD is written on. @param alpha 0 to 255, for one that is on its way in or out */
    void line(GuiGraphicsExtractor g, int x, int y, int width, int height, int alpha);

    /** The name of the client in the corner of the screen. */
    void brand(GuiGraphicsExtractor g, Font font, String name, String version, int x, int y, int height);
}
