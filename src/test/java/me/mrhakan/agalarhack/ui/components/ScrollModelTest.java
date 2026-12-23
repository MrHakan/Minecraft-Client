package me.mrhakan.agalarhack.ui.components;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ScrollModelTest {
    private static ScrollModel of(int rows, int visible) {
        ScrollModel scroll = new ScrollModel();
        scroll.layout(rows, visible);
        return scroll;
    }

    @Test void staysInsideTheList() {
        ScrollModel scroll = of(10, 4);
        assertFalse(scroll.scrollBy(-1, 0, 0));
        assertTrue(scroll.scrollBy(99, 0, 0));
        assertEquals(6, scroll.top());
        assertFalse(scroll.scrollBy(1, 0, 0));
    }

    @Test void aListThatFitsDoesNotScroll() {
        ScrollModel scroll = of(4, 4);
        assertFalse(scroll.scrollable());
        assertFalse(scroll.scrollBy(1, 0, 0));
        assertNull(scroll.thumb(100, 10, 0));
        assertEquals(0, scroll.rowAt(50, 100, 10));
        assertNull(of(0, 4).thumb(100, 10, 0));
    }

    @Test void aShorterListPullsThePositionBack() {
        ScrollModel scroll = of(20, 5);
        scroll.scrollTo(15, 0, 0);
        scroll.layout(8, 5);
        assertEquals(3, scroll.top());
        scroll.layout(20, 5);
        assertEquals(3, scroll.top(), "a relayout keeps a position that is still valid");
    }

    @Test void revealScrollsNoFurtherThanItMust() {
        ScrollModel scroll = of(20, 5);
        assertFalse(scroll.reveal(4, 0, 0));
        assertTrue(scroll.reveal(5, 0, 0));
        assertEquals(1, scroll.top());
        assertTrue(scroll.reveal(0, 0, 0));
        assertEquals(0, scroll.top());
    }

    @Test void glidesFromWhereItIsAndRestsOnAWholeRow() {
        ScrollModel scroll = of(20, 5);
        scroll.scrollTo(4, 1000, 100);
        assertEquals(0, scroll.position(1000));
        double middle = scroll.position(1050);
        assertTrue(middle > 0 && middle < 4);
        scroll.scrollTo(8, 1050, 100);
        assertEquals(middle, scroll.position(1050), 1e-9, "a second turn of the wheel must not jump");
        assertEquals(8, scroll.position(1150));
        scroll.scrollTo(2, 2000, 0);
        assertEquals(2, scroll.position(2000), "reduced motion arrives at once");
    }

    @Test void theThumbSpansTheTrackAndLeadsBackToItsRow() {
        ScrollModel scroll = of(20, 5);
        assertArrayEquals(new int[] {0, 25}, scroll.thumb(100, 10, 0));
        for (int row = 0; row <= scroll.maximum(); row++) {
            scroll.scrollTo(row, 0, 0);
            int[] thumb = scroll.thumb(100, 10, 0);
            assertTrue(thumb[0] >= 0 && thumb[0] + thumb[1] <= 100);
            assertEquals(row, scroll.rowAt(thumb[0] + thumb[1] / 2.0, 100, 10));
        }
        assertEquals(14, of(1000, 3).thumb(60, 14, 0)[1], "a very long list keeps a thumb that can be grabbed");
    }
}
