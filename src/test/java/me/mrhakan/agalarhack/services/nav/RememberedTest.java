package me.mrhakan.agalarhack.services.nav;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RememberedTest {
    @Test void keepsWhatWasSeenLast() {
        Remembered<String> seen = new Remembered<>();
        seen.leaves(3, -4, "grass");
        seen.leaves(3, -4, "a hole");
        assertEquals("a hole", seen.at(3, -4));
        assertNull(seen.at(-4, 3));
        assertNull(seen.at(3, 4));
        assertEquals(1, seen.size());
    }

    @Test void neverGrowsWithoutEnd() {
        Remembered<Integer> seen = new Remembered<>();
        for (int i = 0; i < Remembered.MOST; i++) seen.leaves(i, 0, i);
        // Seen again just now, so it is not the oldest any more.
        seen.leaves(0, 0, -1);
        seen.leaves(-1, 0, -2);
        assertEquals(Remembered.MOST, seen.size());
        assertEquals(-1, seen.at(0, 0));
        assertNull(seen.at(1, 0));
        assertEquals(2, seen.at(2, 0));
    }

    @Test void isKeptForAWhileAfterAJourneyAndThenLetGo() {
        Remembered<String> seen = new Remembered<>();
        seen.tick(true);
        seen.leaves(0, 0, "here");
        for (int i = 0; i < Remembered.KEPT - 1; i++) seen.tick(false);
        assertEquals("here", seen.at(0, 0));
        assertTrue(seen.listens());
        seen.tick(false);
        assertNull(seen.at(0, 0));
        assertFalse(seen.listens(), "with nobody travelling there is nothing to remember it for");
        seen.tick(true);
        assertTrue(seen.listens());
    }
}
