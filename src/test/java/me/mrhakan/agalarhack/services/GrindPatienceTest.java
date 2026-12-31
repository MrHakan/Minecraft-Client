package me.mrhakan.agalarhack.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GrindPatienceTest {
    private final GrindPatience patience = new GrindPatience();

    /** Pauses with these reasons one after the other, and says after how many tries it was left to the player, or 0. */
    private int tries(int most, java.util.function.IntFunction<String> reason, java.util.function.IntFunction<String> task) {
        for (int time = 1; time <= most; time++) {
            patience.meets(reason.apply(time), task.apply(time));
            patience.tryAgain();
            if (!patience.left()) return time;
        }
        return 0;
    }

    @Test void theSameTroubleSomewhereElseIsStillTheSame() {
        assertEquals(5, tries(50, time -> "No animals for beef within 160 blocks of " + time * 31 + " 64 " + -time * 17 + "; travel to animals", time -> "food reserve 0/8: hunt beef 0/1"));
    }

    @Test void whateverGetsSomethingDoneGoesOn() {
        assertEquals(0, tries(50, time -> "Could not get to " + time + " 64 0: no way there", time -> "gather log (" + time + "/64)"));
    }

    @Test void twoTroublesTakingTurnsEndAsWell() {
        assertEquals(9, tries(50, time -> time % 2 == 0 ? "Placement rejected at 1 2 3" : "Step out of placement at 1 2 3", time -> "build starter house 12/171"));
    }

    @Test void anotherTroubleHasItsOwnTries() {
        assertEquals(0, tries(4, time -> "Free a slot", time -> "smith"));
        assertTrue(patience.meets("Station did not open", "smith"));
        assertTrue(patience.left());
    }

    @Test void nothingIsNewAboutTheTroubleItIsWaitingFor() {
        assertTrue(patience.meets("Free a slot", "smith"));
        assertFalse(patience.meets("Free a slot", "smith"));
    }

    @Test void thePlayerMayAlwaysHaveItTryAgain() {
        assertEquals(5, tries(50, time -> "Free a slot", time -> "smith"));
        patience.anew();
        patience.meets("Free a slot", "smith");
        assertTrue(patience.left());
    }
}
