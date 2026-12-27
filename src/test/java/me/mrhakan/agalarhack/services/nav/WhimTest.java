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
            assertTrue(Math.hypot(east, south) <= 2.001);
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
}
