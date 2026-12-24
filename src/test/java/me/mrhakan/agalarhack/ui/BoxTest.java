package me.mrhakan.agalarhack.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BoxTest {
    @Test void aWindowIsCentredAndNeverLargerThanTheScreen() {
        // 320x240 is the smallest scaled screen Minecraft allows.
        for (int[] screen : new int[][] {{320, 240}, {427, 240}, {640, 480}, {1920, 1080}}) {
            Box box = Box.centred(screen[0], screen[1], 640, 420);
            assertTrue(box.x() >= 4 && box.y() >= 4 && box.right() <= screen[0] - 4 && box.bottom() <= screen[1] - 4);
            assertTrue(Math.abs(box.x() - (screen[0] - box.right())) <= 1);
            assertTrue(box.width() <= 640 && box.height() <= 420);
        }
        assertEquals(new Box(4, 4, 312, 232), Box.centred(320, 240, 640, 420));
    }

    @Test void theRightAndBottomEdgesAreOutside() {
        Box box = new Box(10, 20, 5, 5);
        assertTrue(box.contains(10, 20) && box.contains(14.9, 24.9));
        assertFalse(box.contains(15, 22) || box.contains(12, 25) || box.contains(9.9, 22));
    }
}
