package me.mrhakan.agalarhack.ui;

import java.util.Locale;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.ThemeService;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/**
 * The CYBERPUNK 2077 style: dark boxes with one corner cut off, thin red frames with a thick strip on
 * the left, solid cyan for what is chosen, and yellow for the little that has to stand out from both.
 *
 * <p>The pieces are white pictures that take whatever colour they are given. They are drawn by
 * {@code tools/cyberpunk}.
 */
public final class CyberpunkStyle {
    public static final int NIGHT = 0xFF0C0A12, RED = 0xFFFF6158, CYAN = 0xFF5EF6FF, YELLOW = 0xFFFCDD30, PALE = 0xFFA6F3F8, FRAME = 0xFF8E3436, EMBER = 0xFF4A171E;
    public static final Backdrop TITLE = Backdrop.of("cyberpunk", "title"), WORLDS = Backdrop.of("cyberpunk", "worlds"), SETTINGS = Backdrop.of("cyberpunk", "settings"),
            PAUSED = Backdrop.of("cyberpunk", "paused");

    /** The pieces there are. */
    public enum Piece {
        /** A box with its lower right corner cut off, its outline, and an outline that is strong only in the corners. */
        PLATE, EDGE, TICKS,
        /** The light round a box, five wider than it on every side. */
        GLOW,
        /** The same for whole windows, and the red that comes in from above. */
        PANE, PANE_EDGE, SHEEN,
        BAND, BLOCK, CURSOR, RULE, PRINT, TRIANGLE,
        /** For the HUD. */
        BADGE, BADGE_EDGE, GROOVE, CHARGE, ALERT, ARROW, CHART,
        /** For the menus: the strip that the first one stands on, and a heart that stops. */
        COLUMN, PULSE;

        private final Identifier sprite = Identifier.fromNamespaceAndPath("agalarhack", "cyberpunk/" + name().toLowerCase(Locale.ROOT));
    }

    private CyberpunkStyle() { }

    public static void draw(GuiGraphicsExtractor g, Piece piece, int x, int y, int width, int height, int colour) {
        if (width > 0 && height > 0 && colour >>> 24 != 0) g.blitSprite(GuiPipeline.TEXTURED, piece.sprite, x, y, width, height, colour);
    }

    /** The same colour, seen through: {@code share} of what it was. */
    public static int thin(int colour, double share) { return ClientUiTheme.withAlpha(colour, (int) Math.round((colour >>> 24) * share)); }

    public static void glow(GuiGraphicsExtractor g, int x, int y, int width, int height, int colour) {
        draw(g, Piece.GLOW, x - 8, y - 8, width + 16, height + 16, colour);
    }

    /** Black on solid yellow, as an answer one can give in that game. @param alpha 0 to 255 */
    public static void answer(GuiGraphicsExtractor g, int x, int y, int width, int height, int yellow, int alpha) {
        draw(g, Piece.PLATE, x, y, width, height, ClientUiTheme.withAlpha(yellow, alpha));
    }

    /** Whether the theme lets anything move. */
    public static boolean moves() {
        return ClientServices.registry().find(ThemeService.class).map(ThemeService::current).filter(ThemeService.Theme::motionEnabled).isPresent();
    }

    /**
     * A line of text as a picture shows it that has just jumped: red looks out on one side and cyan on
     * the other, and the line itself is where it always is.
     *
     * @param far how far the two are off
     */
    public static void torn(GuiGraphicsExtractor g, Font font, String text, int x, int y, int colour, int far) {
        if (far != 0) {
            g.text(font, text, x + far, y, ClientUiTheme.withAlpha(RED, 0xA0), false);
            g.text(font, text, x - far, y, ClientUiTheme.withAlpha(CYAN, 0xA0), false);
        }
        g.text(font, text, x, y, colour, false);
    }

    /** How far off that is so long after something happened: it settles within a fifth of a second. */
    public static int jump(long since) { return since < 0 || since >= 200 ? 0 : since < 60 ? 3 : since < 110 ? -2 : since < 150 ? 1 : -1; }
}
