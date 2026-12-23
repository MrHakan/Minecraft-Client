package me.mrhakan.agalarhack.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The two shapes everything is drawn from; what they look like is for the visual acceptance test. */
class PixelShapesTest {
    /** The whole shape, drawn as text, because that is the thing being claimed. */
    private static String draw(int size) {
        StringBuilder out = new StringBuilder();
        for (int row = -size; row <= size; row++) {
            int half = PixelShapes.starHalfWidth(size, row);
            for (int x = -size; x <= size; x++) out.append(Math.abs(x) <= half ? '#' : '.');
            out.append('\n');
        }
        return out.toString();
    }

    @Test void theStarHasEightPoints() {
        assertEquals("""
                ...#...
                .#####.
                .#####.
                #######
                .#####.
                .#####.
                ...#...
                """, draw(3));
        assertEquals("""
                .....#.....
                ....###....
                ..#######..
                ..#######..
                .#########.
                ###########
                .#########.
                ..#######..
                ..#######..
                ....###....
                .....#.....
                """, draw(5));
    }

    @Test void theStarIsTheSameFromEverySide() {
        for (int size = 1; size <= 12; size++) {
            for (int row = -size; row <= size; row++) {
                for (int x = 0; x <= size; x++) {
                    boolean here = x <= PixelShapes.starHalfWidth(size, row);
                    boolean turned = Math.abs(row) <= PixelShapes.starHalfWidth(size, x);
                    assertEquals(here, turned, "size " + size + " at " + x + "," + row);
                }
            }
            assertEquals(-1, PixelShapes.starHalfWidth(size, size + 1));
        }
    }

    @Test void cornersAreCutLessTheFurtherInARowIs() {
        assertEquals(1, PixelShapes.cornerInset(2, 0));
        assertEquals(0, PixelShapes.cornerInset(2, 1));
        for (int radius = 0; radius <= 12; radius++) {
            for (int row = 0; row < radius; row++) {
                int inset = PixelShapes.cornerInset(radius, row);
                assertTrue(inset >= PixelShapes.cornerInset(radius, row + 1) && inset < radius + 1);
            }
            assertEquals(0, PixelShapes.cornerInset(radius, radius));
        }
    }
}
