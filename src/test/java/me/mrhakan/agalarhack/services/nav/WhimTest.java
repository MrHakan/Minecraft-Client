package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WhimTest {
    /** Never so far aside that the navigator takes itself for lost, never with a jerk, and the same in the same place for as long as the journey lasts. */
    @Test void straysALittleAndSlowly() {
        Whim whim = new Whim(42), other = new Whim(43);
        double sum = 0;
        for (int i = 0; i < 4000; i++) {
            double x = i * 0.25 - 500, z = i * 0.1, east = whim.x(x, z), south = whim.z(x, z);
            assertTrue(Math.hypot(east, south) <= 1.201);
            assertTrue(Math.hypot(whim.x(x + 0.25, z) - east, whim.z(x + 0.25, z) - south) < 0.45, "at " + x);
            assertEquals(east, whim.x(x, z));
            sum += Math.hypot(east - other.x(x, z), south - other.z(x, z));
        }
        assertTrue(sum / 4000 > 0.8, "two journeys are " + sum / 4000 + " apart");
        assertEquals(0, Whim.NONE.x(10, 20) + Whim.NONE.z(10, 20) + Whim.NONE.toll(10, 20) + Whim.NONE.usual());
    }

    /** Over hills with trees on them, two journeys to the same place go different ways, and neither is any longer worth speaking of. */
    @Test void takesAnotherWayForTheSamePrice() {
        double apart = 0, plain = 0, own = 0;
        int pairs = 0;
        for (int seed = 0; seed < 5; seed++) {
            SplittableRandom random = new SplittableRandom(seed);
            Sketch hills = Sketch.inTheAir();
            double a = random.nextDouble(6), b = random.nextDouble(6), high = 1 + random.nextDouble(4);
            for (int x = -12; x <= 122; x++) for (int z = -24; z <= 24; z++) {
                int ground = ground(x, z, a, b, high);
                hills.box(x, 0, z, x, ground, z, '#');
                if (random.nextInt(40) == 0 && Math.abs(x) > 1 && Math.abs(x - 110) > 1) hills.box(x, ground + 1, z, x, ground + 4, z, '#');
            }
            int from = ground(0, 0, a, b, high) + 1, to = ground(110, 0, a, b, high) + 1;
            double usual = cost(way(hills, from, to, Whim.NONE));
            List<List<Route.Step>> ways = new ArrayList<>();
            for (int journey = 1; journey <= 3; journey++) {
                ways.add(way(hills, from, to, new Whim(journey * 7919L)));
                own += cost(ways.getLast());
                plain += usual;
            }
            for (int i = 0; i < 3; i++) for (int j = i + 1; j < 3; j++) { apart += gap(ways.get(i), ways.get(j)); pairs++; }
        }
        assertTrue(apart / pairs > 0.4, apart / pairs + " blocks apart");
        assertTrue(own < plain * 1.02, own + " ticks against " + plain);
    }

    /** Along a hillside there is a step up beside the way everywhere. The line may lie on it, and whoever runs along that is neither hurt nor held up, and does not come down the hill. */
    @Test void straysUpAHillside() {
        Sketch hill = Sketch.inTheAir();
        for (int x = -4; x <= 70; x++) for (int z = -5; z <= 5; z++) hill.box(x, 0, z, x, 10 + Math.floorDiv(z, 2), z, '#');
        // The way keeps to the upper of two cells, with the next step up right beside it.
        List<Route.Step> steps = new ArrayList<>();
        for (int x = 0; x <= 60; x++) steps.add(new Route.Step(Route.Move.WALK, x, 11, 1, 0, 4));
        Stride.Ground ground = (x, y, z) -> RouteSearch.stand(hill, x, y, z) >= 0;
        double laid = 0, plain = 0, own = 0;
        for (int journey = 0; journey <= 8; journey++) {
            Whim whim = journey == 0 ? Whim.NONE : new Whim(journey * 7919L);
            Body body = new Body(Body.of(hill), Body.Build.PLAIN, Harm.BARE).at(0.5, 11, 1.5).moving(0, -0.0784, 0).standing(true, false, 0);
            float facing = -90;
            Stride stride = new Stride(steps, ground, whim);
            int ticks = 0;
            for (; ticks < 600 && stride.passed(body.x, body.z) < 57; ticks++) {
                List<Stride.Tick> plan = stride.best(body, facing, false);
                assertFalse(plan.isEmpty(), "no way on from " + body.x + " " + body.y + " " + body.z);
                double[] to = { plan.getFirst().aimX(), plan.getFirst().aimZ() };
                double wanted = Math.toDegrees(Math.atan2(-(to[0] - body.x), to[1] - body.z)) - facing;
                facing += (float) ((wanted - 360 * Math.round(wanted / 360)) * Stride.TURN);
                body.tick(Stride.keys(body, facing, to, plan.getFirst().jump(), plan.getFirst().ease()));
                assertTrue(body.y > 10.9, "came down the hill at " + body.x);
            }
            assertEquals(0, body.hurt);
            if (journey == 0) plain = ticks;
            else own += ticks / 8.0;
            laid = Math.max(laid, stride.length());
            if (journey == 0) assertEquals(60, laid);
        }
        assertTrue(laid > 60.5, "straight on in all of them, " + laid);
        assertTrue(own < plain * 1.08, own + " ticks against " + plain);
    }

    private static int ground(int x, int z, double a, double b, double high) { return 10 + (int) Math.round(high * Math.sin(x / 9.0 + a) + high * Math.sin(z / 7.0 + b) + 1.2 * Math.sin((x + z) / 3.5)); }

    private static List<Route.Step> way(Sketch world, int from, int to, Whim whim) {
        RouteSearch search = new RouteSearch(world, Goal.at(110, to, 0), RouteSearch.Rules.WALK_ONLY, 0, from, 0, 0).feeling(whim);
        assertEquals(RouteSearch.Status.FOUND, search.finish());
        return search.route().steps();
    }

    private static double cost(List<Route.Step> way) { return way.stream().mapToDouble(Route.Step::cost).sum(); }

    private static double gap(List<Route.Step> one, List<Route.Step> other) {
        return one.stream().mapToDouble(step -> other.stream().mapToDouble(there -> Math.hypot(step.x() - there.x(), step.z() - there.z())).min().orElseThrow()).average().orElseThrow();
    }

    /**
     * A lake with rocks that come up to the top of it. Out of the water and in again costs 14 ticks every time, which went unnoticed, and whoever felt like that side
     * of the lake went over up to four of them.
     */
    @Test void nobodyFeelsLikeClimbingEveryRockInALake() {
        SplittableRandom random = new SplittableRandom(4);
        int[][] high = new int[60][25];
        for (int x = 5; x <= 54; x++) for (int z = 0; z < 25; z++) high[x][z] = random.nextInt(6) == 0 ? random.nextInt(1, 5) : 0;
        Terrain lake = new Terrain() {
            @Override public int at(int x, int y, int z) {
                if (y > 0) return REPLACEABLE;
                return Math.abs(z) <= 12 && x >= 5 && x <= 54 && y >= -3 + high[x][z + 12] ? WATER : FULL | KEEP;
            }
            @Override public double digTicks(int x, int y, int z) { return Costs.INFINITE; }
        };
        for (int journey = 0; journey < 60; journey++) {
            RouteSearch search = new RouteSearch(lake, Goal.at(57, 1, 0), new RouteSearch.Rules(false, 0, 3, true), 0, 1, 0, 0).feeling(new Whim(journey * 7919L + 3));
            assertEquals(RouteSearch.Status.FOUND, search.finish());
            java.util.List<Route.Step> steps = search.route().steps();
            int out = 0;
            for (int i = 1; i < steps.size(); i++) if (wet(lake, steps.get(i - 1)) && !wet(lake, steps.get(i))) out++;
            assertTrue(out <= 1, "journey " + journey + " came out of the water " + out + " times");
        }
    }

    private static boolean wet(Terrain terrain, Route.Step step) { return (terrain.at(step.x(), step.y(), step.z()) & Terrain.WATER) != 0; }
}
