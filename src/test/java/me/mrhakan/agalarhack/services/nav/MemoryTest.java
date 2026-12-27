package me.mrhakan.agalarhack.services.nav;

import java.util.HashMap;
import java.util.Map;
import me.mrhakan.agalarhack.services.nav.RouteSearch.Rules;
import me.mrhakan.agalarhack.services.nav.RouteSearch.Status;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MemoryTest {
    private static final Rules DIG = new Rules(true, 0, 3, true);

    /** A world of which only so much round the traveller is there, with or without a memory for the rest. */
    private static final class Seen implements Terrain {
        final Terrain world;
        final Memory memory;
        final int view;
        final Map<Long, int[]> read = new HashMap<>();
        int cx, cz;

        Seen(Terrain world, int view, Memory memory) { this.world = world; this.view = view; this.memory = memory; }

        @Override public int at(int x, int y, int z) {
            long section = (long) (x >> 4) << 40 ^ (long) (z >> 4 & 0xfffff) << 20 ^ y >> 4 & 0xfffff;
            int index = (y & 15) << 8 | (z & 15) << 4 | x & 15;
            if (Math.abs((x >> 4) - cx) > view || Math.abs((z >> 4) - cz) > view) return memory == null ? UNKNOWN | KEEP : memory.at(section, index);
            int cell = world.at(x, y, z);
            read.computeIfAbsent(section, missing -> { int[] cells = new int[4096]; java.util.Arrays.fill(cells, -1); return cells; })[index] = cell;
            return cell;
        }
        @Override public double digTicks(int x, int y, int z) { return 30; }
    }

    /** Goes a stretch at a time, as the navigator does. Returns how many it took, or -1 when it was still at it after so many. */
    private static int stretches(Terrain world, int view, Memory memory, Goal goal, int x, int y, int z, int most) {
        Lessons lessons = memory == null ? null : new Lessons();
        for (int stretch = 1; stretch <= most; stretch++) {
            Seen seen = new Seen(world, view, memory);
            seen.cx = x >> 4;
            seen.cz = z >> 4;
            RouteSearch search = new RouteSearch(seen, goal, DIG, x, y, z, 0, lessons);
            search.finish();
            if (search.route() == null) return fail("gave up in stretch " + stretch + " at " + x + " " + z);
            if (memory != null) seen.read.forEach((section, cells) -> memory.keep(section, cells, -1));
            if (search.status() == Status.FOUND) return stretch;
            Route.Step end = search.route().end();
            x = end.x(); y = end.y(); z = end.z();
        }
        return -1;
    }

    /** Level ground on rock, and a bay nobody can dig through, open to the west. */
    private static Terrain bay(int from, int deep, int half) {
        return new Terrain() {
            @Override public int at(int x, int y, int z) {
                if (y <= -3) return FULL | KEEP;
                boolean wall = y <= 6 && (x >= from && x <= from + deep && Math.abs(z) == half || x == from + deep && Math.abs(z) <= half);
                return wall ? FULL | KEEP : y <= 0 ? FULL : REPLACEABLE;
            }
            @Override public double digTicks(int x, int y, int z) { return 30; }
        };
    }

    @Test void withoutAMemoryADeadEndIsForEver() {
        assertEquals(-1, stretches(bay(90, 160, 60), 5, null, Goal.column(290, 0), 0, 1, 0, 14));
    }

    @Test void withOneItGetsOutOfEveryBay() {
        for (int[] bay : new int[][] { { 80, 25 }, { 130, 25 }, { 160, 60 }, { 240, 60 }, { 160, 110 }, { 300, 40 } }) for (int view : new int[] { 4, 8 }) {
            int took = stretches(bay(90, bay[0], bay[1]), view, new Memory(), Goal.column(130 + bay[0], 0), 0, 1, 0, 40);
            assertTrue(took > 0 && took <= 20, bay[0] + " deep, " + bay[1] * 2 + " wide, seeing " + view + ": " + took);
        }
    }

    /** Long walls nobody can dig through, any way they fall. As long as there is a way at all, it gets there. */
    @Test void getsThroughAnyMazeThereIsAWayThrough() {
        int tried = 0;
        for (int seed = 0; seed < 12; seed++) {
            var chance = new java.util.SplittableRandom(seed);
            boolean[][] wall = new boolean[360][300];
            for (int i = 0; i < 26; i++) {
                int x = chance.nextInt(20, 340), z = chance.nextInt(5, 295), far = chance.nextInt(40, 160);
                boolean across = chance.nextBoolean();
                for (int j = 0; j < far; j++) { int wx = across ? x + j : x, wz = across ? z : z + j; if (wx < 345 && wz < 299) wall[wx][wz] = true; }
            }
            Terrain maze = new Terrain() {
                @Override public int at(int x, int y, int z) {
                    boolean solid = x <= 0 || z <= 0 || x >= 359 || z >= 299 || wall[x][z];
                    return y <= 0 || solid && y <= 6 ? FULL | KEEP : REPLACEABLE;
                }
                @Override public double digTicks(int x, int y, int z) { return 30; }
            };
            for (int x = 1; x < 12; x++) for (int z = 140; z < 160; z++) wall[x][z] = false;
            Goal goal = Goal.column(352, 150);
            if (new RouteSearch(maze, goal, DIG, 5, 1, 150, 0).finish() != Status.FOUND) continue;
            tried++;
            assertTrue(stretches(maze, 3, new Memory(), goal, 5, 1, 150, 120) > 0, "never arrived in maze " + seed);
        }
        assertTrue(tried >= 6, "only " + tried + " mazes had a way through");
    }

    @Test void lessonsKeepTheMostAndForgetOnDemand() {
        Lessons lessons = new Lessons();
        assertEquals(0, lessons.at(1, 2, 3));
        for (int i = -3000; i < 3000; i++) lessons.learn(i, -64 + i % 300, -i, 100 + i % 7);
        lessons.learn(-5, -69, 5, 50);
        assertEquals(6000, lessons.count());
        assertEquals(95, lessons.at(-5, -69, 5));
        assertEquals(0, lessons.at(-5, -69, 6));
        lessons.forget();
        assertEquals(0, lessons.at(-5, -69, 5));
    }

    @Test void remembersWhatAWayIsPlannedBy() {
        Memory memory = new Memory();
        int[] cells = new int[4096];
        java.util.Arrays.fill(cells, -1);
        int[] some = { Terrain.REPLACEABLE, Terrain.FULL, Terrain.FULL | Terrain.KEEP, Terrain.WATER | Terrain.REPLACEABLE, Terrain.LAVA | Terrain.REPLACEABLE,
                Terrain.CLIMB, 24 | Terrain.OBSTACLE | Terrain.KEEP, Terrain.HURTS | Terrain.REPLACEABLE, Terrain.FULL | Terrain.HOT | Terrain.SEARS, Terrain.FULL | Terrain.FALLS };
        System.arraycopy(some, 0, cells, 0, some.length);
        memory.keep(7, cells, -1);
        int matters = Terrain.TOP | Terrain.WATER | Terrain.LAVA | Terrain.HURTS | Terrain.HOT | Terrain.CLIMB | Terrain.OBSTACLE | Terrain.FALLS | Terrain.UNKNOWN;
        for (int i = 0; i < some.length; i++) assertEquals(some[i] & matters, memory.at(7, i) & matters, "cell " + i);
        assertTrue((memory.at(7, 2) & Terrain.KEEP) != 0 && (memory.at(7, 1) & Terrain.KEEP) == 0);
        assertTrue((memory.at(7, some.length) & Terrain.UNKNOWN) != 0, "what was not read is not known");
        assertTrue((memory.at(8, 0) & Terrain.UNKNOWN) != 0);
        // A door that opens is no wall, and one of iron is.
        assertTrue(Terrain.open(Memory.recall(Memory.kind(Terrain.SHUT_X | Terrain.OPENS | Terrain.KEEP))));
        assertFalse(Terrain.open(Memory.recall(Memory.kind(Terrain.SHUT_X | Terrain.KEEP))));
    }

    @Test void whatIsSeenAgainCountsMoreThanWhatWas() {
        Memory memory = new Memory();
        int[] cells = new int[4096];
        java.util.Arrays.fill(cells, -1);
        cells[5] = Terrain.FULL;
        memory.keep(1, cells, -1);
        cells[5] = Terrain.REPLACEABLE;
        memory.keep(1, cells, -1);
        assertTrue(Terrain.open(memory.at(1, 5)));
        // Coming past where it is not loaded takes nothing away.
        cells[5] = Terrain.UNKNOWN | Terrain.KEEP;
        memory.keep(1, cells, -1);
        assertTrue(Terrain.open(memory.at(1, 5)));
        memory.forget();
        assertTrue(memory.empty());
    }
}
