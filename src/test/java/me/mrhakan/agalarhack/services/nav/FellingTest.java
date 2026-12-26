package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.services.nav.Felling.Log;
import me.mrhakan.agalarhack.services.nav.Felling.Part;
import me.mrhakan.agalarhack.services.nav.Felling.Trunk;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FellingTest {
    private static List<Log> column(int x, int z, int from, int to) {
        List<Log> logs = new ArrayList<>();
        for (int y = from; y <= to; y++) logs.add(new Log(x, y, z));
        return logs;
    }

    @Test void knowsATrunkFromABranch() {
        List<Log> tree = column(0, 0, 64, 69);
        tree.addAll(column(1, 0, 68, 69));
        assertEquals(new Trunk(new Log(0, 64, 0), 6), Felling.trunk(0, 67, 0, tree::contains));
        assertNull(Felling.trunk(1, 68, 0, tree::contains));
        assertEquals(1, Felling.trunks(tree, 0, 64, 5).size());
    }

    @Test void beginsWithTheNearestTree() {
        List<Log> wood = column(20, 0, 64, 69);
        wood.addAll(column(5, 0, 64, 68));
        wood.addAll(column(-9, 0, 64, 70));
        assertEquals(List.of(5, -9, 20), Felling.trunks(wood, 0.5, 64, 0.5).stream().map(trunk -> trunk.base().x()).toList());
    }

    @Test void goesFromTheBottomUp() {
        Trunk trunk = new Trunk(new Log(0, 64, 0), 6);
        assertEquals(Part.GO_UP_TO, Felling.next(trunk, up -> true, 5, 4.5));
        assertEquals(Part.LOW, Felling.next(trunk, up -> true, 1.4, 4.5));
        assertEquals(Part.LOW, Felling.next(trunk, up -> up >= 1, 1.4, 4.5));
        assertEquals(Part.STEP_IN, Felling.next(trunk, up -> up >= 2, 1.4, 4.5));
        for (int left = 2; left < 6; left++) { int first = left; assertEquals(Part.UP, Felling.next(trunk, up -> up >= first, 0.1, 4.5)); }
        assertEquals(Part.DONE, Felling.next(trunk, up -> false, 0.1, 4.5));
    }

    /** Six above the ground is the last one an arm of four and a half blocks gets to. The rest takes something to stand on. */
    @Test void stopsWhereTheArmDoes() {
        Trunk tall = new Trunk(new Log(0, 64, 0), 12);
        assertEquals(Part.UP, Felling.next(tall, up -> up >= 6, 0.1, 4.5));
        assertEquals(Part.DONE, Felling.next(tall, up -> up >= 7, 0.1, 4.5));
    }
}
