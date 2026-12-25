package me.mrhakan.agalarhack.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/**
 * The FALLOUT style: a terminal in a shelter, one colour of phosphor on dark glass. Controls lie between
 * square brackets, values are rows of cells, and whatever is pointed at turns into inverse video.
 *
 * <p>The pieces are white pictures that take whatever colour they are given, but for the plate, which is
 * steel. All of it is made up for this mod and drawn by {@code tools/fallout}.
 */
public final class FalloutStyle {
    public static final int PHOSPHOR = 0xFF7EF074, PALE = 0xFFD6FFC8, DIM = 0xFF4A9449, GLASS = 0xFF061109, AMBER = 0xFFFFB84C;
    public static final Backdrop TITLE = Backdrop.of("fallout", "title"), WORLDS = Backdrop.of("fallout", "worlds"), SETTINGS = Backdrop.of("fallout", "settings"),
            PAUSED = Backdrop.of("fallout", "paused");
    /** A cell of a bar with the gap after it. */
    public static final int CELL = 4;

    /** The pieces there are. */
    public enum Piece {
        PANE("pane"), SHADE("shade"), CORNERS("corners"), FRAME("frame"), HALO("halo"), BRACKETS("brackets"), ROW("row"), BEAM("beam"), RULE("rule"), RULE_BOTH("rule_both"),
        /** These repeat instead of stretching. */
        SCALE("scale"), SCAN("scan"), CELLS("cells"), CELLS_EMPTY("cells_empty"),
        LAMP("lamp"), LAMP_OUT("lamp_out"), POINTER("pointer"), DIAL("dial"), PLATE("plate");

        private final Identifier sprite;
        Piece(String name) { sprite = Identifier.fromNamespaceAndPath("agalarhack", "fallout/" + name); }
    }

    private FalloutStyle() { }

    public static void draw(GuiGraphicsExtractor g, Piece piece, int x, int y, int width, int height, int colour) {
        if (width > 0 && height > 0 && colour >>> 24 != 0) g.blitSprite(GuiPipeline.TEXTURED, piece.sprite, x, y, width, height, colour);
    }

    /** The same colour, seen through: {@code share} of what it was. */
    public static int thin(int colour, double share) { return ClientUiTheme.withAlpha(colour, (int) Math.round((colour >>> 24) * share)); }

    /** The lines a tube is swept in. */
    public static void scan(GuiGraphicsExtractor g, int x, int y, int width, int height) { draw(g, Piece.SCAN, x, y, width, height, 0xFFFFFFFF); }

    /** Dark glass with soft edges, for what is written on the world. */
    public static void shade(GuiGraphicsExtractor g, int x, int y, int width, int height, int alpha) {
        draw(g, Piece.SHADE, x - 8, y - 6, width + 16, height + 12, ClientUiTheme.withAlpha(GLASS, alpha));
    }

    /**
     * A row of cells, some of them lit.
     *
     * @param lit how many, counted from the left, or from the right if {@code mirrored}
     * @param behind how many were lit a moment ago; they stay to be seen, but pale
     */
    public static void cells(GuiGraphicsExtractor g, int x, int y, int count, int lit, int behind, int height, int colour, boolean mirrored) {
        draw(g, Piece.CELLS_EMPTY, x, y, count * CELL, height, DIM);
        if (behind > lit) draw(g, Piece.CELLS, mirrored ? x + (count - behind) * CELL : x + lit * CELL, y, (behind - lit) * CELL, height, PALE);
        draw(g, Piece.CELLS, mirrored ? x + (count - lit) * CELL : x, y, lit * CELL, height, colour);
    }
}
