package me.mrhakan.agalarhack.skin;

import me.mrhakan.agalarhack.services.ContrastRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The one colour of the tube, and the line of the heart. */
class FalloutSkinTest {
    private static final int PANEL = 0xFFC6C6C6, SLOT = 0xFF8B8B8B, SHADOW = 0xFF373737, LIGHT = 0xFFFFFFFF, WRITING = 0xFF404040;
    private static final FalloutSkin SKIN = FalloutSkin.INSTANCE;

    @Test void whatIsWrittenOnAContainerCanBeRead() {
        int glass = Recolour.PHOSPHOR.tone(PANEL);
        for (int colour : new int[] { WRITING, 0xFFFFFFFF, 0xFFA0A0A0 }) assertTrue(ContrastRules.isReadable(SKIN.ink(colour), glass, ContrastRules.MINIMUM_RATIO), Integer.toHexString(colour));
    }

    @Test void lightAndShadowOfASlotBothTurnIntoLitLines() {
        double slot = light(SLOT), panel = light(PANEL);
        for (int edge : new int[] { SHADOW, LIGHT }) assertTrue(light(edge) > slot * 2 && light(edge) > panel * 2, light(edge) + " on " + slot + " and " + panel);
        assertTrue(light(0xFF51493A) < light(SHADOW) / 2, "the field of the stonecutter is as bright as a line");
        assertTrue(slot > panel, "an arrow, which is as grey as a slot, cannot be seen on a panel");
    }

    @Test void onlyGreyAndWhiteTakeTheColourOfTheTube() {
        int white = SKIN.ink(0x80FFFFFF);
        assertEquals(0x80, white >>> 24, "how far it is seen through stays");
        assertTrue((white >> 8 & 255) > (white >> 16 & 255) && (white >> 8 & 255) > (white & 255));
        for (int colour : new int[] { 0xFF000000, 0xFF500050, 0xFFFF6060, 0xFF80FF20, 0xFF55FFFF }) assertEquals(colour, SKIN.ink(colour), Integer.toHexString(colour));
    }

    @Test void aHeartBeatsFasterTheLessIsLeftAndStopsAtNothing() {
        assertEquals(0, Pulse.rate(0, 20));
        assertTrue(Pulse.rate(4, 20) > Pulse.rate(13, 20) && Pulse.rate(13, 20) > Pulse.rate(20, 20));
        assertEquals(Pulse.rate(20, 20), Pulse.rate(30, 20), "more than the most is no slower than calm");
    }

    @Test void theLineStaysInItsPlace() {
        float most = 0, least = 0;
        for (double at = -3; at < 3; at += 0.003) {
            most = Math.max(most, Pulse.at(at));
            least = Math.min(least, Pulse.at(at));
        }
        assertTrue(most > 0.8 && most <= 1.05 && least < -0.2 && least > -0.45, least + " to " + most);
        assertEquals(Pulse.at(0.38), Pulse.at(7.38), 1e-6);
    }

    private static double light(int grey) { return ContrastRules.relativeLuminance(Recolour.PHOSPHOR.tone(grey)); }
}
