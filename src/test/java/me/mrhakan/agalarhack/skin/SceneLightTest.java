package me.mrhakan.agalarhack.skin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SceneLightTest {
    /** Dust drifts, lamps blink and the picture of the old tube flickers by this number, and by nothing else. */
    @Test
    void timeStandsStillForWhoeverWantsNothingToMove() {
        assertEquals(1.5f, SceneLight.seconds(1_500_000_000L, true));
        assertEquals(1.5f, SceneLight.seconds(3_601_500_000_000L, true), "every hour it begins again, or a float would run out of digits");
        assertEquals(SceneLight.seconds(1_500_000_000L, false), SceneLight.seconds(9_700_000_000L, false));
    }
}
