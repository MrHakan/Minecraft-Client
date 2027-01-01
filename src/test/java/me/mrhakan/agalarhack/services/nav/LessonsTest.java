package me.mrhakan.agalarhack.services.nav;

import me.mrhakan.agalarhack.services.nav.RouteSearch.Rules;
import me.mrhakan.agalarhack.services.nav.RouteSearch.Status;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Journeys through worlds of which only so much is loaded at a time. */
class LessonsTest {
    private static final Rules DIG = new Rules(true, 0, 3, true);

    /** A world of which only so much round the traveller is there, with or without a memory for the rest. */
    private static final class Seen implements Terrain {
        final Terrain world;
        final Remembered<Boolean> passed;
        final int view;
        int cx, cz;

        Seen(Terrain world, int view, Remembered<Boolean> passed) { this.world = world; this.view = view; this.passed = passed; }

        @Override public int at(int x, int y, int z) {
            boolean there = Math.abs((x >> 4) - cx) <= view && Math.abs((z >> 4) - cz) <= view || passed != null && passed.at(x >> 4, z >> 4) != null;
            return there ? world.at(x, y, z) : UNKNOWN | KEEP;
        }
        @Override public double digTicks(int x, int y, int z) { return 30; }
        /** On the way to somewhere else all of what can be seen here goes out of sight. */
        void leave() { for (int x = -view; x <= view; x++) for (int z = -view; z <= view; z++) passed.leaves(cx + x, cz + z, true); }
    }

    /** Goes a stretch at a time, as the navigator does. Returns how many it took, or -1 when it was still at it after so many. */
    private static int stretches(Terrain world, int view, Remembered<Boolean> passed, Goal goal, int x, int y, int z, int most) { return stretches(world, view, passed, goal, x, y, z, most, Whim.NONE, new double[2]); }

    /** @param took is given what all of it cost, and how many cells were looked at */
    private static int stretches(Terrain world, int view, Remembered<Boolean> passed, Goal goal, int x, int y, int z, int most, Whim whim, double[] took) {
        Lessons lessons = passed == null ? null : new Lessons();
        Headway headway = new Headway();
        for (int stretch = 1; stretch <= most; stretch++) {
            Seen seen = new Seen(world, view, passed);
            seen.cx = x >> 4;
            seen.cz = z >> 4;
            RouteSearch search = new RouteSearch(seen, goal, DIG, x, y, z, 0, lessons).feeling(whim);
            search.finish();
            if (search.route() == null) return fail("gave up in stretch " + stretch + " at " + x + " " + z);
            took[0] += search.route().steps().stream().mapToDouble(Route.Step::cost).sum();
            took[1] += search.expanded();
            if (passed != null) seen.leave();
            if (search.status() == Status.FOUND) return stretch;
            Route.Step end = search.route().end();
            x = end.x(); y = end.y(); z = end.z();
            // What the navigator gives up over would be a way that it does not find.
            if (passed != null && (!headway.goesOn(goal.estimate(x, y, z)) || headway.aimless() > Headway.MOST_AIMLESS / 2)) return fail("nearly took it for hopeless in stretch " + stretch + " at " + x + " " + z);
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
            int took = stretches(bay(90, bay[0], bay[1]), view, new Remembered<>(), Goal.column(130 + bay[0], 0), 0, 1, 0, 40);
            assertTrue(took > 0 && took <= 20, bay[0] + " deep, " + bay[1] * 2 + " wide, seeing " + view + ": " + took);
        }
    }

    /**
     * Something comes in between, a monster or a step that did not work, when all of the way out of the bay and round to the goal is known, and it is thought out again
     * from there. It used to forget the bay for that, and now and then went back in.
     */
    @Test void aCompleteWayIsALessonToo() {
        Terrain bay = bay(90, 160, 60);
        Goal goal = Goal.column(290, 0);
        Lessons lessons = new Lessons();
        RouteSearch out = new RouteSearch(bay, goal, DIG, 223, 1, 0, 0, lessons);
        assertEquals(Status.FOUND, out.finish());
        // Still in the bay, on the way to the mouth of it.
        Route.Step halfway = out.route().steps().stream().filter(step -> step.x() < 98).findFirst().orElseThrow();
        assertTrue(halfway.x() > 90 && Math.abs(halfway.z()) < 60, halfway.toString());
        RouteSearch again = new RouteSearch(bay, goal, DIG, halfway.x(), halfway.y(), halfway.z(), 0, lessons);
        assertEquals(Status.FOUND, again.finish());
        assertTrue(again.expanded() < out.expanded() / 4, again.expanded() + " cells the second time, " + out.expanded() + " the first");
        assertTrue(again.route().steps().stream().noneMatch(step -> step.x() > 120 && step.x() < 250 && Math.abs(step.z()) < 60), "went back in");
    }

    /**
     * Through rough country with something coming in between every few steps, as it does in the Nether. A hurried search finds a way that is a little longer than it has to be, and
     * taken for the truth that much was learned again every time, until the ground next to the goal looked further away than anywhere else. Through caves that made it two thirds longer.
     */
    @Test void learningTheSameWayAgainMakesItNoLonger() {
        double with = 0, without = 0;
        for (int seed = 1; seed <= 4; seed++) {
            Terrain country = rough(seed);
            for (boolean learns : new boolean[] { true, false }) {
                var chance = new java.util.SplittableRandom(seed);
                Lessons lessons = learns ? new Lessons() : null;
                int x = 5, y = 1, z = 30;
                double ticks = 0;
                for (boolean there = false; !there; ) {
                    RouteSearch search = new RouteSearch(country, Goal.at(75, 1, 30), RouteSearch.Rules.WALK_ONLY, x, y, z, 0, lessons);
                    assertEquals(Status.FOUND, search.finish());
                    java.util.List<Route.Step> steps = search.route().steps();
                    int stop = Math.min(steps.size() - 1, chance.nextInt(1, 5));
                    for (int i = 1; i <= stop; i++) ticks += steps.get(i).cost();
                    there = stop == steps.size() - 1;
                    x = steps.get(stop).x(); y = steps.get(stop).y(); z = steps.get(stop).z();
                    assertTrue(ticks < 20_000, "never got there");
                }
                if (learns) with += ticks; else without += ticks;
            }
        }
        assertTrue(with < without * 1.01, with + " ticks with what was learned, " + without + " without");
    }

    /** A plain full of boulders, thick enough for no straight way to be there, and for many that are nearly as good as each other. */
    private static Terrain rough(long seed) {
        var chance = new java.util.SplittableRandom(seed);
        boolean[][] rock = new boolean[81][61];
        for (int x = 0; x <= 80; x++) for (int z = 0; z <= 60; z++) rock[x][z] = x == 0 || z == 0 || x == 80 || z == 60 || chance.nextInt(100) < 30 && Math.hypot(x - 5, z - 30) > 2 && Math.hypot(x - 75, z - 30) > 2;
        return new Terrain() {
            @Override public int at(int x, int y, int z) { return y <= 0 || y <= 3 && (x < 0 || z < 0 || x > 80 || z > 60 || rock[x][z]) ? FULL | KEEP : REPLACEABLE; }
            @Override public double digTicks(int x, int y, int z) { return Costs.INFINITE; }
        };
    }

    /** Having a way of one's own is for open country. In a dead end it must not make for more looking about, or for a longer way out. */
    @Test void whimsCostNothingInABay() {
        for (int[] bay : new int[][] { { 80, 25 }, { 160, 60 } }) {
            Goal goal = Goal.column(130 + bay[0], 0);
            double[] plain = new double[2];
            stretches(bay(90, bay[0], bay[1]), 5, new Remembered<>(), goal, 0, 1, 0, 40, Whim.NONE, plain);
            for (int journey = 1; journey <= 4; journey++) {
                double[] own = new double[2];
                assertTrue(stretches(bay(90, bay[0], bay[1]), 5, new Remembered<>(), goal, 0, 1, 0, 40, new Whim(journey * 7919L), own) > 0);
                assertTrue(own[0] < plain[0] * 1.05 && own[1] < plain[1] * 1.2, own[0] + " ticks and " + own[1] + " cells against " + plain[0] + " and " + plain[1]);
            }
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
            assertTrue(stretches(maze, 3, new Remembered<>(), goal, 5, 1, 150, 120) > 0, "never arrived in maze " + seed);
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
}
