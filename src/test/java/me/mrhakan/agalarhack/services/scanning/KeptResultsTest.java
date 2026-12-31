package me.mrhakan.agalarhack.services.scanning;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class KeptResultsTest {
    private final Set<Integer> found = new LinkedHashSet<>(List.of(-20, -3, 0, 4, 9, 18));
    private final KeptResults<Integer> kept = new KeptResults<>();

    /** The player walks from 0 to 5 on a line, and sees 16 to either side. */
    private boolean walk() { return kept.follow(found, place -> Math.abs(place - 5) <= 16, place -> Math.abs(place - 5)); }

    @Test void whatIsStillInReachStaysWhenTheBoxMoves() {
        assertTrue(walk());
        assertEquals(Set.of(-3, 0, 4, 9, 18), found);
        assertFalse(walk());
    }

    @Test void aNearerOneTakesThePlaceOfTheFarthestFromBefore() {
        walk();
        assertEquals(18, kept.makeRoom(found, 6));
        assertEquals(-3, kept.makeRoom(found, 6));
        // Of 0 and 9 neither is farther away than this one.
        assertNull(kept.makeRoom(found, 12));
        assertEquals(Set.of(0, 4, 9), found);
    }

    @Test void whatWentInTheMeantimeMakesNoRoom() {
        walk();
        found.remove(18);
        assertEquals(-3, kept.makeRoom(found, 6));
    }

    @Test void nothingFoundInThisSweepIsPutOutByIt() {
        walk();
        found.add(20);
        for (int place = 0; place < 10; place++) kept.makeRoom(found, 5);
        assertTrue(found.contains(20));
    }
}
