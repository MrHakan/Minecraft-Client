package me.mrhakan.agalarhack.skin;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import me.mrhakan.agalarhack.services.ContrastRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Red on maroon is easily too dark to be read, so what the skin writes is measured where it is written. */
class CyberpunkSkinTest {
    private static final Path WIDGETS = Path.of("src/main/resources/skins/cyberpunk/assets/minecraft/textures/gui/sprites/widget");
    /** The greys of the game's containers: a panel and a slot. */
    private static final int PANEL = 0xFFC6C6C6, SLOT = 0xFF8B8B8B;

    private static void readable(String what, int ink, int ground, double ratio) {
        assertTrue(ContrastRules.isReadable(ink, ground, ratio), what + ": " + ContrastRules.contrastRatio(ink, ground));
    }

    /** The colour of a button where its label is, over a black backdrop, which is as bright as the picture makes it. */
    private static int middleOf(String button) throws IOException {
        BufferedImage picture = ImageIO.read(WIDGETS.resolve(button + ".png").toFile());
        int argb = picture.getRGB(picture.getWidth() / 2, picture.getHeight() / 2), alpha = argb >>> 24;
        return 0xFF000000 | (argb >> 16 & 255) * alpha / 255 << 16 | (argb >> 8 & 255) * alpha / 255 << 8 | (argb & 255) * alpha / 255;
    }

    @Test void labelsCanBeReadOnTheirButtons() throws IOException {
        readable("a button", CyberpunkSkin.LABEL, middleOf("button"), 4.5);
        readable("a value", CyberpunkSkin.SAID, middleOf("button"), 4.5);
        readable("a slider", CyberpunkSkin.LABEL, middleOf("slider"), 4.5);
        readable("pointed at", CyberpunkSkin.LIT, middleOf("button_highlighted"), 4.5);
        readable("nothing to press", CyberpunkSkin.DEAD, middleOf("button_disabled"), 4.5);
    }

    @Test void whatTheGameWritesCanBeReadOnPanelsAndSlots() {
        Recolour paint = CyberpunkSkin.INSTANCE.paint();
        for (int written : new int[] { 0xFF404040, 0xFFFFFFFF, 0xFFA0A0A0, 0xFF808080 }) {
            int ink = CyberpunkSkin.INSTANCE.ink(written);
            assertEquals(255, ink >>> 24, "ink that can be seen through");
            readable("on a panel", ink, paint.tone(PANEL) | 0xFF000000, 4.5);
            readable("on a slot", ink, paint.tone(SLOT) | 0xFF000000, 4.5);
        }
        assertEquals(0x40D01234, CyberpunkSkin.INSTANCE.ink(0x40D01234), "a colour that means something");
    }

    @Test void aScaleOfColoursKeepsWhatHasAColourOfItsOwn() {
        Recolour paint = Recolour.coloured(new int[][] { { 0, 0x000000 }, { 100, 0x640032 }, { 255, 0xFFFFFF } }, 255, 0);
        assertEquals(0xFF320019, paint.tone(0xFF323232), "half way between two points");
        assertEquals(0xFF640032, paint.tone(0xFF646464));
        assertEquals(0xFFFFFFFF, paint.tone(0xFFFFFFFF));
        assertEquals(0xFFFF2010, paint.tone(0xFFFF2010), "a flame");
        assertEquals(0, paint.tone(0) >>> 24, "nothing");
    }
}
