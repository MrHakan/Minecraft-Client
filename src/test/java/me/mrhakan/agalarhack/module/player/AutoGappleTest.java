package me.mrhakan.agalarhack.module.player;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AutoGappleTest {
    /** Regeneration as an apple gives it, and as a beacon does. */
    private static final int APPLE = 1, BEACON = 0, NONE = -1;

    @Test void eatsWhenHurtAndNothingIsHealing() {
        assertTrue(AutoGapple.helps(12, 0, NONE, 0, 12));
        assertFalse(AutoGapple.helps(12.5f, 0, NONE, 0, 12));
    }

    @Test void waitsForWhatTheLastAppleStillGives() {
        // Four hearts are to come, which is as much as it takes.
        assertFalse(AutoGapple.helps(9, 0, APPLE, 100, 12));
        // Too little, but another one would only begin the same healing anew.
        assertFalse(AutoGapple.helps(3, 4, APPLE, 100, 12));
        assertTrue(AutoGapple.helps(3, 0, APPLE, 100, 12), "the golden hearts are gone, and those a second one does bring back");
        assertTrue(AutoGapple.helps(9, 4, NONE, 0, 12));
    }

    @Test void healingFarAheadIsNoHelpNow() {
        // An enchanted one heals for twenty seconds. Only the next five count.
        assertTrue(AutoGapple.helps(4, 0, APPLE, 400, 12));
        assertTrue(AutoGapple.helps(4, 8, BEACON, 100, 12), "a beacon never stops, and heals half as fast");
    }
}
