package me.mrhakan.agalarhack.services.nav;

import java.util.List;
import me.mrhakan.agalarhack.services.nav.RouteSearch.Rules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WalledTest {
    private static final Rules DIGS = new Rules(true, 64, 3, true), WALKS = new Rules(false, 0, 3, true);

    /** Rock to walk on without end, and a room in walls of the given kind at 20, 0. */
    private static Sketch room(char walls) {
        return Sketch.inTheAir().box(-60, 0, -60, 80, 0, 60, '#').box(17, 0, -3, 23, 5, 3, walls).box(18, 1, -2, 22, 4, 2, '.');
    }

    private static boolean walled(Terrain world, Goal goal, Rules rules) { return Walled.in(world, goal, rules, 0, 1, 0); }

    @Test void knowsARoomWithoutADoor() {
        for (Rules rules : List.of(DIGS, WALKS)) assertEquals(true, walled(room('B'), Goal.at(20, 1, 0), rules));
        assertEquals(false, walled(room('#'), Goal.at(20, 1, 0), DIGS), "whoever digs gets in");
        assertEquals(true, walled(room('#'), Goal.at(20, 1, 0), WALKS));
        assertEquals(false, walled(room('B').box(17, 1, 0, 17, 2, 0, '.'), Goal.at(20, 1, 0), WALKS), "through the doorway");
        assertEquals(false, walled(room('B').box(17, 1, 0, 17, 2, 0, 'D'), Goal.at(20, 1, 0), WALKS), "a door is one as well");
        // One block of it open is a window.
        assertEquals(true, walled(room('B').set(17, 2, 0, '.'), Goal.at(20, 1, 0), WALKS));
    }

    @Test void knowsAPlaceThatIsABlock() {
        // The numbers of a furnace, or of the wall of a house, read off the screen.
        assertEquals(true, walled(room('#').set(5, 1, 5, 'B'), Goal.at(5, 1, 5), DIGS));
        assertEquals(false, walled(room('#').set(5, 1, 5, 'B'), Goal.touching(5, 1, 5), DIGS));
        assertEquals(false, walled(room('#').set(5, 1, 5, '='), Goal.at(5, 1, 5), DIGS), "on a chest one still has the feet in its cell");
        assertEquals(false, walled(room('#').set(5, 1, 5, '#'), Goal.at(5, 1, 5), DIGS));
        assertEquals(true, walled(room('#').set(5, 1, 5, '#'), Goal.at(5, 1, 5), WALKS));
        // In the air one needs blocks to stand on.
        assertEquals(true, walled(room('#'), Goal.at(5, 9, 5), WALKS));
        assertEquals(false, walled(room('#'), Goal.at(5, 9, 5), DIGS));
    }

    @Test void saysNothingWhereItCannotKnow() {
        assertEquals(false, walled(room('B'), Goal.column(20, 0), WALKS));
        assertEquals(false, walled(room('B'), Navigator.nearest((x, y, z) -> false), WALKS));
        assertEquals(false, walled(room('?'), Goal.at(20, 1, 0), WALKS), "what is not loaded may be anything");
        assertEquals(false, walled(room('B'), Goal.any(List.of(Goal.at(20, 1, 0), Goal.at(10, 1, 0))), WALKS), "one of them can be got to");
        assertEquals(true, walled(room('B'), Goal.any(List.of(Goal.at(20, 1, 0), Goal.near(20, 1, 1, 1))), WALKS));
    }

    /** Asked at the beginning of a journey, so it may not take long where there is nothing in the way. */
    @Test void isQuickInTheOpen() {
        int[] looked = new int[1];
        Sketch world = room('B');
        Terrain counted = new Terrain() {
            @Override public int at(int x, int y, int z) { looked[0]++; return world.at(x, y, z); }
            @Override public double digTicks(int x, int y, int z) { return world.digTicks(x, y, z); }
        };
        assertEquals(false, walled(counted, Goal.at(60, 1, 30), DIGS));
        assertEquals(true, looked[0] < 3000, looked[0] + " cells looked at");
    }
}
