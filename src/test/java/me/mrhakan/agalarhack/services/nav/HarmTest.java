package me.mrhakan.agalarhack.services.nav;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HarmTest {
    private static final int STONE = Terrain.FULL;

    @Test void aFallHurtsFromFourBlocksOn() {
        assertEquals(0, Harm.BARE.fall(3, STONE));
        assertEquals(0, Harm.BARE.fall(3.9, STONE));
        assertEquals(1, Harm.BARE.fall(4, STONE));
        assertEquals(20, Harm.BARE.fall(23, STONE));
    }

    @Test void whatIsLandedOnCounts() {
        assertEquals(0, Harm.BARE.fall(60, STONE | Terrain.BOUNCY));
        assertEquals(0, Harm.BARE.fall(60, Terrain.WATER));
        assertEquals(4, Harm.BARE.fall(23, STONE | Terrain.SOFT));
        // A bed counts the fall as half as long, which is not the same as half the damage.
        assertEquals(0, Harm.BARE.fall(7.9, STONE | Terrain.HALVES_FALLS));
        assertEquals(7, Harm.BARE.fall(20, STONE | Terrain.HALVES_FALLS));
    }

    @Test void whatIsWornCounts() {
        // Feather falling four on one boot, protection four on all four: twelve and sixteen points, of which twenty count.
        assertEquals(0.8, Harm.absorbed(28), 1e-9);
        assertEquals(0.48, Harm.absorbed(12), 1e-9);
        assertEquals(17 * 0.2, new Harm(20, 3, 1, Harm.absorbed(28), false, false).fall(20, STONE), 1e-9);
        assertEquals(0, new Harm(20, 3, 1, 0, false, true).fall(200, STONE));
        assertEquals(1, new Harm(20, 5, 1, 0, false, false).fall(6, STONE), "jump boost makes the free part longer");
    }

    @Test void neverSpendsWhatItCannotSpare() {
        assertEquals(0, Harm.BARE.price(0));
        assertTrue(Harm.BARE.price(2) > Harm.BARE.price(1));
        assertTrue(Double.isInfinite(Harm.BARE.price(13)));
        assertTrue(Double.isInfinite(new Harm(8, 3, 1, 0, false, false).price(1)));
        assertEquals(0, new Harm(1, 3, 1, 0, false, false).price(0), "a harmless way is open to everybody");
    }
}
