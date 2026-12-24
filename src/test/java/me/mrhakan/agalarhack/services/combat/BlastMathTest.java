package me.mrhakan.agalarhack.services.combat;

import me.mrhakan.agalarhack.services.combat.BlastMath.Body;
import me.mrhakan.agalarhack.services.combat.BlastMath.Difficulty;
import me.mrhakan.agalarhack.services.combat.BlastMath.Trade;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlastMathTest {
    private static final Body BARE = new Body(0, 0, 0, 0, Difficulty.NORMAL);

    @Test void aCrystalAtTheFeetIsTheFullEightyFive() {
        // (1 + 1) / 2 * 7 * 12 + 1
        assertEquals(85, BlastMath.raw(0, BlastMath.CRYSTAL, 1), 1e-4);
        assertEquals(71, BlastMath.raw(0, BlastMath.ANCHOR, 1), 1e-4);
    }

    @Test void itFadesWithDistanceAndEndsAtTwiceThePower() {
        assertTrue(BlastMath.raw(3, 6, 1) > BlastMath.raw(5, 6, 1));
        assertEquals(1, BlastMath.raw(12, 6, 1), 1e-4);
        assertEquals(0, BlastMath.raw(12.01, 6, 1));
    }

    @Test void behindAWallItIsStillOnePoint() { assertEquals(1, BlastMath.raw(2, 6, 0), 1e-4); }

    @Test void difficultyOnlyCountsForPlayers() {
        assertEquals(20, BlastMath.taken(20, BARE), 1e-4);
        assertEquals(0, BlastMath.taken(20, new Body(0, 0, 0, 0, Difficulty.PEACEFUL)));
        assertEquals(11, BlastMath.taken(20, new Body(0, 0, 0, 0, Difficulty.EASY)), 1e-4);
        assertEquals(30, BlastMath.taken(20, new Body(0, 0, 0, 0, Difficulty.HARD)), 1e-4);
        assertEquals(20, BlastMath.taken(20, new Body(0, 0, 0, 0, null)), 1e-4);
    }

    @Test void fullNetheriteWithBlastProtection() {
        // Armour 20 and toughness 12: 20 - 85/5 = 3, but never below a fifth of it, so 4/25 is taken off.
        float armoured = BlastMath.taken(85, new Body(20, 12, 0, 0, Difficulty.NORMAL));
        assertEquals(85 * (1 - 4f / 25), armoured, 1e-3);
        // Four pieces of Blast Protection IV are 32 points, of which 20 count.
        assertEquals(armoured * 0.2f, BlastMath.taken(85, new Body(20, 12, 0, 32, Difficulty.NORMAL)), 1e-3);
        assertEquals(armoured * 0.8f, BlastMath.taken(85, new Body(20, 12, 1, 0, Difficulty.NORMAL)), 1e-3);
    }

    @Test void resistanceFiveIsImmunity() { assertEquals(0, BlastMath.taken(85, new Body(0, 0, 5, 0, null))); }

    @Test void aTradeHasToBeWorthIt() {
        Trade good = new Trade(12, 4);
        assertTrue(good.worth(6, 8, 20, 2));
        assertFalse(good.worth(14, 8, 20, 2), "does too little");
        assertFalse(good.worth(6, 3, 20, 2), "hurts too much");
        assertFalse(good.worth(6, 8, 5, 2), "leaves too little");
    }

    @Test void amongThoseThatKillTheCheapestWins() {
        Trade cheap = new Trade(21, 2), dear = new Trade(60, 7);
        assertTrue(cheap.score(20) > dear.score(20));
        assertTrue(cheap.score(60) < dear.score(60), "and with health to spare the harder hit does");
    }
}
