package me.mrhakan.agalarhack.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/**
 * The ELDEN RING style: dark glass, thin frames of old gold, and light that fades out to both sides.
 *
 * <p>The pieces are white pictures that take whatever colour they are given. They are drawn by
 * {@code tools/elden}.
 */
public final class EldenStyle {
    public static final int NIGHT = 0xFF0C0C09, GOLD = 0xFFC9A85C, PALE = 0xFFF0DEAA, CREAM = 0xFFE6DFC8, STONE = 0xFF78725F;
    public static final Backdrop TITLE = Backdrop.of("elden", "title"), WORLDS = Backdrop.of("elden", "worlds"), SETTINGS = Backdrop.of("elden", "settings"),
            PAUSED = Backdrop.of("elden", "paused");

    /** The pieces there are. */
    public enum Piece {
        /** A band of light between two hairlines, strongest in the middle. */
        GLOW("glow"),
        /** The same without the light, for what is written on a picture. */
        BAND("band"),
        HAIRLINE("hairline"), HAIRLINE_LEFT("hairline_left"),
        FRAME("frame"), WELL("well"), PANE("pane"), SLOT("slot"), SLOT_EDGE("slot_edge"), HALO("halo"), DIAMOND("diamond"), DIAMOND_HOLLOW("diamond_hollow"),
        DISC("disc"), EMBLEM("emblem"), BAR("bar"), BAR_FILL("bar_fill"), RING("ring");

        private final Identifier sprite;
        Piece(String name) { sprite = Identifier.fromNamespaceAndPath("agalarhack", "elden/" + name); }
    }

    private EldenStyle() { }

    public static void draw(GuiGraphicsExtractor g, Piece piece, int x, int y, int width, int height, int colour) {
        if (width > 0 && height > 0 && colour >>> 24 != 0) g.blitSprite(GuiPipeline.TEXTURED, piece.sprite, x, y, width, height, colour);
    }

    /** The same colour, seen through: {@code share} of what it was. */
    public static int thin(int colour, double share) { return ClientUiTheme.withAlpha(colour, (int) Math.round((colour >>> 24) * share)); }

    /** Dark glass in a thin frame. */
    public static void framed(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int frame) {
        draw(g, Piece.WELL, x, y, width, height, fill);
        draw(g, Piece.FRAME, x, y, width, height, frame);
    }

    /** A name on a band that fades away, with a line of gold under it. */
    public static void plate(GuiGraphicsExtractor g, int x, int y, int width, int height, int alpha) {
        draw(g, Piece.BAND, x - width / 3, y, width + width / 3 * 2, height, ClientUiTheme.withAlpha(NIGHT, alpha * 190 / 255));
        draw(g, Piece.HAIRLINE, x - width / 3, y + height - 1, width + width / 3 * 2, 2, ClientUiTheme.withAlpha(GOLD, alpha * 200 / 255));
    }

    /**
     * One of the bars in the corner: a dark groove in a frame, filled from the left.
     *
     * @param share how full, 0 to 1
     * @param behind how full it was a moment ago, which stays to be seen for as long; no less than {@code share}
     */
    public static void bar(GuiGraphicsExtractor g, int x, int y, int width, int height, double share, double behind, int colour) {
        draw(g, Piece.BAR, x, y, width, height, 0xFFD6C79A);
        int room = width - 4, now = (int) Math.round(room * Math.clamp(share, 0, 1)), before = (int) Math.round(room * Math.clamp(behind, 0, 1));
        if (before > now) g.fill(x + 2 + now, y + 2, x + 2 + before, y + height - 2, 0xFFD8B24A);
        if (now > 0) draw(g, Piece.BAR_FILL, x + 2, y + 2, now, height - 4, colour);
    }
}
