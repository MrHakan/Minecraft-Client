package me.mrhakan.agalarhack.skin;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Random;
import javax.imageio.ImageIO;
import me.mrhakan.agalarhack.services.ContrastRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RecolourTest {
    /** The greys every container of the game is made of, and what its titles are written in. */
    private static final int PANEL = 0xFFC6C6C6, SLOT = 0xFF8B8B8B, SHADOW = 0xFF373737, LIGHT = 0xFFFFFFFF, WRITING = 0xFF404040;

    @Test void aPanelTurnsIntoPaperThatTheGamesOwnWritingCanBeReadOn() {
        assertTrue(ContrastRules.isReadable(WRITING, Recolour.tone(PANEL), ContrastRules.MINIMUM_RATIO));
    }

    @Test void slotsLinesAndEdgesKeepTheirOrder() {
        double line = light(SHADOW), slot = light(SLOT), panel = light(PANEL), edge = light(LIGHT);
        assertTrue(line < slot && slot < panel && panel < edge, line + " " + slot + " " + panel + " " + edge);
        assertTrue(panel - slot > 0.3, "a slot does not stand out from the panel");
    }

    @Test void coloursAndHolesStayAsTheyAre() {
        for (int colour : new int[] { 0xFFFF7A00, 0xFF80FF20, 0xFF3F76E4 }) assertEquals(colour, Recolour.tone(colour));
        assertEquals(0, Recolour.tone(0x00000000) >>> 24);
        assertEquals(0x80, Recolour.tone(0x80C6C6C6) >>> 24);
        assertEquals(0, Recolour.faint(0));
    }

    @Test void whatWaitsInAnEmptySlotCanBeSeenThere() {
        assertTrue(ContrastRules.contrastRatio(Recolour.faint(0xFF555555), Recolour.tone(SLOT)) > 2);
    }

    /** The lines may wander, but by less than a pixel of the game, or a slot would not be where the mouse finds it. */
    @Test void drawingByHandMovesALineByLessThanAPixel() {
        int size = 32, scale = 4;
        int[] pixels = new int[size * size];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) pixels[y * size + x] = x < 16 ? SLOT : PANEL;
        int[] drawn = Recolour.drawn(pixels, size, size, scale);
        assertEquals(size * scale * size * scale, drawn.length);
        boolean wandered = false;
        for (int y = 0; y < size * scale; y++) {
            for (int x = 0; x < size * scale; x++) {
                boolean paper = (drawn[y * size * scale + x] >> 16 & 255) > 120;
                if (x < 15 * scale) assertFalse(paper, x + "," + y);
                if (x >= 17 * scale) assertTrue(paper, x + "," + y);
                if (x == 16 * scale - 1) wandered |= paper;
            }
        }
        assertTrue(wandered, "the line is as straight as it was");
        assertArrayEquals(drawn, Recolour.drawn(pixels, size, size, scale), "it is drawn differently every time");
    }

    @Test void thePngIsOneThatOthersCanRead() throws Exception {
        Random random = new Random(3);
        int width = 37, height = 21;
        int[] pixels = new int[width * height];
        for (int i = 0; i < pixels.length; i++) pixels[i] = random.nextInt();
        BufferedImage read = ImageIO.read(new ByteArrayInputStream(Png.encode(pixels, width, height)));
        assertEquals(width, read.getWidth());
        assertEquals(height, read.getHeight());
        assertArrayEquals(pixels, read.getRGB(0, 0, width, height, null, 0, width));
        assertThrows(IllegalArgumentException.class, () -> Png.encode(pixels, width, height + 1));
    }

    private static double light(int grey) { return ContrastRules.relativeLuminance(Recolour.tone(grey)); }
}
