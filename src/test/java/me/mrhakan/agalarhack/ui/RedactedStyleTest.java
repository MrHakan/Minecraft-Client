package me.mrhakan.agalarhack.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RedactedStyleTest {
    @Test void aButtonIsAlwaysTurnedTheSameWayWhateverItsValueIs() {
        assertEquals(RedactedStyle.tilt("FOV: Normal", 150, 20, 1.8), RedactedStyle.tilt("FOV: 90", 150, 20, 1.8));
        assertNotEquals(RedactedStyle.tilt("Options...", 150, 20, 1.8), RedactedStyle.tilt("Quit Game", 150, 20, 1.8));
    }

    /** What is drawn turned is still clicked where it stood before. */
    @Test void theEndsStayWhereTheMouseFindsThem() {
        boolean left = false, right = false;
        for (int width = 8; width <= 400; width += 4) {
            for (String label : new String[] { "", "Done", "Options...", "Singleplayer", "Geri", "GUI Scale: 3" }) {
                float angle = RedactedStyle.tilt(label, width, 20, 1.8);
                assertTrue(Math.abs(Math.sin(angle) * width / 2) <= 1.81, label + " at " + width + " is off by " + Math.sin(angle) * width / 2);
                assertTrue(Math.abs(Math.toDegrees(angle)) <= 2.21);
                assertTrue(angle != 0, "it lies straight");
                left |= angle < 0;
                right |= angle > 0;
            }
        }
        assertTrue(left && right, "they all lean the same way");
    }
}
