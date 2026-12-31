package me.mrhakan.agalarhack.services;

import java.util.HashMap;
import java.util.Map;
import me.mrhakan.agalarhack.services.HouseRules.Cell;
import me.mrhakan.agalarhack.services.HouseRules.What;
import org.junit.jupiter.api.Test;

import static me.mrhakan.agalarhack.services.HouseRules.What.*;
import static org.junit.jupiter.api.Assertions.*;

/** Trees, houses and hillsides, drawn into a meadow: everything below zero is ground, and everything above is air until something is put there. */
class HouseRulesTest {
    private final Map<Cell, What> drawn = new HashMap<>();
    private final HouseRules.Look look = (x, y, z) -> drawn.getOrDefault(new Cell(x, y, z), y < 0 ? GROUND : OPEN);

    private void put(What what, int x, int y, int z) { drawn.put(new Cell(x, y, z), what); }
    private void box(What what, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) put(what, x, y, z);
    }

    /** As the game grows an oak: leaves round the two highest logs, and a smaller storey of them on top. */
    private void oak(int x, int y, int z, int tall) {
        for (int up = tall - 3; up <= tall; up++) {
            int wide = up < tall - 1 ? 2 : 1;
            for (int dx = -wide; dx <= wide; dx++) for (int dz = -wide; dz <= wide; dz++)
                if (look.at(x + dx, y + up, z + dz) == OPEN && !(Math.abs(dx) == wide && Math.abs(dz) == wide)) put(LEAVES, x + dx, y + up, z + dz);
        }
        for (int up = 0; up < tall; up++) put(LOG, x, y + up, z);
    }

    /** Four corner posts, planks between them, a door, and beams with a roof of planks on top. */
    private void house(int x, int z, What walls) {
        box(walls, x, 0, z, x + 5, 2, z + 4);
        box(OPEN, x + 1, 0, z + 1, x + 4, 2, z + 3);
        for (int corner = 0; corner < 4; corner++) box(LOG, x + corner % 2 * 5, 0, z + corner / 2 * 4, x + corner % 2 * 5, 3, z + corner / 2 * 4);
        box(LOG, x, 3, z, x + 5, 3, z);
        box(LOG, x, 3, z + 4, x + 5, 3, z + 4);
        box(BUILT, x, 4, z, x + 5, 4, z + 4);
    }

    private boolean tree(int x, int y, int z) {
        assertEquals(LOG, look.at(x, y, z), "there is no log at " + x + " " + y + " " + z);
        return HouseRules.tree(look, HouseRules.logs(look, x, y, z));
    }

    /** Asks about every log there is. */
    private void all(boolean tree, String what) {
        drawn.forEach((cell, kind) -> { if (kind == LOG) assertEquals(tree, tree(cell.x(), cell.y(), cell.z()), what + ", the log at " + cell); });
    }

    @Test void anOakIsATreeDownToItsLastLog() {
        oak(0, 0, 0, 6);
        for (int felled = 0; felled < 6; felled++) {
            all(true, "an oak with " + felled + " logs gone");
            put(OPEN, 0, felled, 0);
        }
    }

    @Test void thickAndBentOnesAreTreesAsWell() {
        // A dark oak, with the stumps of branches that hang beside its trunk under the leaves.
        box(LOG, 0, 0, 0, 1, 7, 1);
        for (int[] stump : new int[][] { { -1, 0 }, { 2, 0 }, { -1, 1 }, { 2, 1 }, { 0, -1 }, { 1, 2 } }) box(LOG, stump[0], 4, stump[1], stump[0], 7, stump[1]);
        box(LEAVES, -3, 8, -3, 4, 9, 4);
        // An acacia, whose trunk goes off across a corner.
        box(LOG, 20, 0, 0, 20, 3, 0);
        put(LOG, 21, 4, 0);
        put(LOG, 22, 5, 0);
        box(LEAVES, 20, 6, -2, 24, 6, 2);
        put(LEAVES, 21, 5, 0); put(LEAVES, 23, 5, 0); put(LEAVES, 22, 5, 1); put(LEAVES, 22, 5, -1);
        // An old oak with a branch that rises by one over five blocks.
        oak(40, 0, 0, 9);
        for (int out = 1; out <= 5; out++) put(LOG, 40 + out, out < 3 ? 6 : 7, 0);
        box(LEAVES, 44, 8, -1, 46, 8, 1);
        all(true, "a tree");
    }

    @Test void oneThatStandsOnASlopeOrInTheWaterIsATree() {
        oak(0, 0, 0, 6);
        box(GROUND, 1, 0, -3, 4, 1, 3);
        box(GROUND, 0, 0, 1, 0, 0, 3);
        all(true, "an oak at the foot of a hill");
    }

    @Test void aWallThatTheLeavesHaveGrownAgainstIsNothingAgainstTheTree() {
        box(BUILT, 2, 0, -4, 2, 7, 4);
        oak(0, 0, 0, 6);
        put(LEAVES, 1, 4, 0);
        all(true, "an oak beside a wall");
    }

    @Test void aHouseIsNoTreeWithTheGardenTreeLeaningOnItEither() {
        house(0, 0, BUILT);
        all(false, "a house");
        // Its leaves lie on the roof and hang down beside the corner post.
        oak(-2, 0, 0, 6);
        for (int y = 1; y <= 5; y++) put(LEAVES, -1, y, 0);
        for (Cell cell : java.util.List.copyOf(drawn.keySet())) if (drawn.get(cell) == LOG)
            assertEquals(cell.x() == -2, tree(cell.x(), cell.y(), cell.z()), "the log at " + cell);
    }

    /** Village walls of cobblestone or terracotta, which lie about in the wild as well. */
    @Test void postsBetweenWallsOfWildStoneAreAHouse() {
        house(0, 0, LAID);
        box(OPEN, 0, 4, 0, 5, 4, 4);
        box(LEAVES, 0, 4, 0, 5, 4, 4);
        all(false, "a house in a village");
    }

    /** Nothing but logs, not even a door, and with the crown of a tree over it. */
    @Test void aHutOfLogsAloneIsNoTree() {
        for (int wide = 4; wide <= 7; wide++) {
            drawn.clear();
            box(LOG, 0, 0, 0, wide - 1, 3, wide - 1);
            box(OPEN, 1, 0, 1, wide - 2, 2, wide - 2);
            box(OPEN, 1, 0, 0, 1, 1, 0);
            box(LEAVES, -1, 4, -1, wide, 5, wide);
            all(false, "a hut " + wide + " wide");
        }
    }

    @Test void aFenceOfLogsUnderTheTreesIsNoTree() {
        box(LOG, 0, 0, 0, 8, 2, 0);
        box(LEAVES, 0, 3, -1, 8, 4, 1);
        all(false, "a palisade");
    }

    @Test void logsWithoutLeavesAreLeftAlone() {
        box(LOG, 0, 0, 0, 0, 4, 0);
        box(LOG, 5, 0, 0, 9, 0, 0);
        all(false, "a post and a log on the ground");
        // A hedge that somebody has planted on top is no crown.
        box(BUILT, -1, 5, -1, 1, 5, 1);
        all(false, "a post with a hedge on it");
    }

    @Test void aTreeSomebodyLivesInIsTheirs() {
        oak(0, 0, 0, 8);
        box(BUILT, 1, 4, -1, 3, 4, 1);
        all(false, "a tree with a house in it");
    }

    // ---------------------------------------------------------------- stone

    private boolean ground(int x, int y, int z) { return HouseRules.ground(look, x, y, z); }

    @Test void aHillsideIsGround() {
        box(GROUND, 0, 0, 0, 9, 4, 9);
        assertTrue(ground(0, 2, 4), "its side");
        assertTrue(ground(0, 4, 0), "its corner");
        assertTrue(ground(5, 4, 5), "its top");
        assertTrue(ground(5, -1, -5), "the meadow");
    }

    @Test void theGroundIsLeftAloneBesideABuilding() {
        house(0, 0, BUILT);
        assertFalse(ground(2, -1, -1), "in front of the door");
        assertFalse(ground(2, -3, 2), "under the floor");
        assertTrue(ground(2, -1, -1 - HouseRules.BESIDE), "a few steps away");
        // A hill that begins right behind it.
        box(GROUND, 0, 0, 6, 20, 8, 20);
        assertFalse(ground(2, 1, 6), "the foot of the hill behind the house");
        assertTrue(ground(2, 1, 9), "further into the hill");
    }

    @Test void wallsRoofsAndPillarsAreNotGround() {
        // Of natural stone and nothing else, and large enough for its middle to be far from any door.
        box(GROUND, 0, 0, 0, 20, 10, 0);
        box(GROUND, 0, 10, 0, 20, 10, 20);
        box(GROUND, 30, 0, 0, 30, 6, 0);
        assertFalse(ground(10, 5, 0), "a wall");
        assertFalse(ground(10, 10, 10), "a roof");
        assertFalse(ground(30, 3, 0), "a pillar");
    }

    /** Nobody's, and with its bricks and gold it is left alone all the same. The stone it stands on is there to be had a little further on. */
    @Test void aRuinedPortalKeepsTheStoneAroundIt() {
        box(BUILT, 0, -1, 0, 3, 0, 1);
        assertFalse(ground(1, -2, 0));
        assertTrue(ground(1, -1 - HouseRules.BESIDE - 1, 0));
        assertTrue(ground(-HouseRules.BESIDE - 1, -1, 0));
    }
}
