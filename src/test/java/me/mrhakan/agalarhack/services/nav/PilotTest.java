package me.mrhakan.agalarhack.services.nav;

import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PilotTest {
    /** Hills of any shape, solid from the height given down. */
    private record Hills(IntBinaryOperator height) implements Terrain {
        public int at(int x, int y, int z) { return y < height.applyAsInt(x, z) ? FULL : REPLACEABLE; }
        public double digTicks(int x, int y, int z) { return 30; }
    }

    private record Flight(int ticks, int rockets, double nearest, boolean crashed, Glider end) { }

    /** Flies to within a few blocks of a point, starting from a slow walk off a cliff. */
    private static Flight fly(Terrain world, IntBinaryOperator ground, double toX, double toZ, double low, double high) {
        Pilot pilot = new Pilot(world);
        Glider glider = new Glider(0, 100, 0, 0, 0, 0.5, 0);
        int rockets = 0;
        double nearest = Double.MAX_VALUE;
        for (int tick = 0; tick < 20_000; tick++) {
            pilot = pilot.over(world);
            Pilot.Order order = pilot.fly(glider, toX, toZ, low, high);
            // How long one burns differs, and the pilot does not know.
            if (order.rocket()) { rockets++; glider.boost = 20 + rockets * 7 % 12; }
            double x = glider.x, y = glider.y, z = glider.z;
            glider.tick(order.yaw(), order.pitch());
            if (!Pilot.clear(world, x, y, z, glider.x, glider.y, glider.z, 0, true)) return new Flight(tick, rockets, nearest, true, glider);
            nearest = Math.min(nearest, glider.y - ground.applyAsInt((int) Math.floor(glider.x), (int) Math.floor(glider.z)));
            if (Math.hypot(toX - glider.x, toZ - glider.z) < 12) return new Flight(tick, rockets, nearest, false, glider);
        }
        return new Flight(20_000, rockets, nearest, false, glider);
    }

    private static Flight fly(Hills world, double toX, double toZ, double low, double high) { return fly(world, world.height(), toX, toZ, low, high); }

    private static Flight report(String name, Flight flight) {
        System.out.printf("%s: %d ticks, %d rockets, %.0f at the lowest%n", name, flight.ticks, flight.rockets, flight.nearest);
        assertFalse(flight.crashed, name + " crashed at " + flight.end.x + " " + flight.end.y + " " + flight.end.z);
        return flight;
    }

    @Test void fiveThousandBlocksOnAHandfulOfRockets() {
        Flight flight = report("far", fly(new Hills((x, z) -> 64), 3000, 4000, 90, 200));
        assertTrue(flight.ticks < 4200, "took " + flight.ticks);
        assertTrue(flight.rockets <= 8, "used " + flight.rockets);
        assertTrue(flight.nearest > 15, "came down to " + flight.nearest);
    }

    @Test void overMountains() {
        Hills world = new Hills((x, z) -> 80 + (int) (50 * Math.sin(x / 37.0) * Math.cos(z / 41.0)));
        Flight flight = report("mountains", fly(world, 0, 2000, 150, 260));
        assertTrue(flight.ticks < 1900 && flight.rockets <= 10, "took " + flight.ticks + " and " + flight.rockets);
    }

    @Test void betweenMountainsHigherThanItMayFly() {
        Hills world = new Hills((x, z) -> 80 + (int) (60 * Math.sin(x / 37.0) * Math.cos(z / 41.0)));
        Flight flight = report("valleys", fly(world, 0, 1200, 100, 125));
        assertTrue(flight.ticks < 2000, "took " + flight.ticks);
    }

    @Test void roundATowerInTheWay() {
        Hills world = new Hills((x, z) -> Math.abs(x) < 12 && z > 300 && z < 320 ? 319 : 64);
        assertTrue(report("tower", fly(world, 0, 600, 90, 200)).ticks < 700);
    }

    @Test void doesNotFlyIntoWhatHasNotLoaded() {
        // The world loads no faster than a block a tick, less than half as fast as it would like to fly.
        int[] clock = new int[1];
        Terrain world = new Terrain() {
            public int at(int x, int y, int z) { return z > 120 + clock[0] ? UNKNOWN : y < 64 ? FULL : REPLACEABLE; }
            public double digTicks(int x, int y, int z) { return 30; }
        };
        Pilot pilot = new Pilot(world);
        Glider glider = new Glider(0, 200, 0, 0, 0, 1, 0);
        int rockets = 0;
        for (; clock[0] < 3000 && glider.z < 1000; clock[0]++) {
            pilot = pilot.over(world);
            Pilot.Order order = pilot.fly(glider, 0, 1000, 90, 200);
            if (order.rocket()) { rockets++; glider.boost = 24; }
            glider.tick(order.yaw(), order.pitch());
            assertEquals(0, world.at((int) Math.floor(glider.x), (int) Math.floor(glider.y), (int) Math.floor(glider.z)) & Terrain.UNKNOWN, "flew off the edge of the world at " + glider.z);
        }
        System.out.println("slow world: " + clock[0] + " ticks, " + rockets + " rockets, got to " + glider.z);
        assertTrue(glider.z >= 1000, "only got to " + glider.z);
    }

    /** Solid but for whatever is hollow. */
    private interface Hollow extends Terrain {
        boolean hollow(int x, int y, int z);
        default int at(int x, int y, int z) { return hollow(x, y, z) ? REPLACEABLE : FULL; }
        default double digTicks(int x, int y, int z) { return 30; }
    }

    /** Finds a way through and flies it, finding the next stretch whenever one ends. */
    private static Flight thread(Hollow world, double x, double y, double z, double toX, double toZ) {
        Glider glider = new Glider(x, y, z, 0, 0, 0.4, 0);
        int rockets = 0, searches = 0;
        java.util.List<AirSearch.Point> way = null;
        for (int tick = 0; tick < 6000; tick++) {
            if (way == null) {
                AirSearch search = new AirSearch(world, glider.x, glider.y, glider.z, toX, toZ);
                assertTrue(search.finish() != AirSearch.Status.UNREACHABLE && ++searches < 40, "no way on from " + glider.x + " " + glider.y + " " + glider.z);
                way = search.way();
            }
            Pilot.Order order = new Pilot(world).follow(glider, way);
            if (order == null) {
                if (Math.hypot(toX - glider.x, toZ - glider.z) < 20) return new Flight(tick, rockets, 0, false, glider);
                way = null;
                continue;
            }
            if (order.rocket()) { rockets++; glider.boost = 20 + rockets * 7 % 12; }
            double fx = glider.x, fy = glider.y, fz = glider.z;
            glider.tick(order.yaw(), order.pitch());
            if (!Pilot.clear(world, fx, fy, fz, glider.x, glider.y, glider.z, 0, false)) return new Flight(tick, rockets, 0, true, glider);
        }
        return new Flight(6000, rockets, 0, false, glider);
    }

    @Test void throughAWindingTunnel() {
        // Seven blocks each way from a line that swings from side to side and up and down.
        Hollow tunnel = (x, y, z) -> Math.hypot(x - 30 * Math.sin(z / 45.0), y - 60 - 12 * Math.sin(z / 30.0)) < 8 && z > -12 && z < 620;
        assertTrue(report("tunnel", thread(tunnel, 0.5, 60, 0.5, 0, 600)).ticks < 2200);
    }

    @Test void betweenThePillarsOfTheNether() {
        // A sea of lava below, a roof above, and pillars from one to the other every twenty-odd blocks.
        Hollow nether = (x, y, z) -> y > 34 && y < 116 + 6 * Math.sin(x / 9.0) && Math.hypot(Math.floorMod(x, 26) - 13, Math.floorMod(z + x / 26 * 11, 24) - 12) > 5 + 2 * Math.sin(y / 11.0);
        assertTrue(report("pillars", thread(nether, 0.5, 70, 0.5, 300, 420)).ticks < 1500);
    }

    @Test void glidesInWhenItIsTooLowToSinkThere() {
        for (int away : new int[] { 12, 30, 60 }) {
            Pilot pilot = new Pilot(new Hills((x, z) -> 64));
            Glider glider = new Glider(0, 72, 0, 0, 0, 1.2, 0);
            int tick = 0;
            for (; glider.y > 64 && tick < 1000; tick++) {
                Pilot.Order order = pilot.descend(glider, 0, away, 64);
                if (order.rocket()) glider.boost = 20;
                glider.tick(order.yaw(), order.pitch());
            }
            System.out.printf("in from %d: %d ticks, %.1f off, at %.2f%n", away, tick, glider.z - away, glider.across());
            assertTrue(Math.hypot(glider.x, glider.z - away) < 3, "from " + away + " it came down at " + glider.z);
            assertTrue(glider.vy > -0.5 && glider.across() < 0.6, "hit the ground at " + glider.vy + ", " + glider.across());
        }
    }

    @Test void comesDownOnTheSpotWithoutBeingHurt() {
        for (double speed : new double[] { 0, 0.8, 1.6 }) {
            Pilot pilot = new Pilot(new Hills((x, z) -> 64));
            Glider glider = new Glider(0, 160, 0, speed, 0, 0, 0);
            double fallen = 0;
            int tick = 0;
            for (; glider.y > 64 && tick < 2000; tick++) {
                Pilot.Order order = pilot.descend(glider, 10, -6, 64);
                double y = glider.y;
                glider.tick(order.yaw(), order.pitch());
                fallen += Math.max(0, y - glider.y);
                if (glider.vy > -0.5) fallen = Math.min(fallen, 1);
            }
            System.out.printf("down from 96 at %.1f: %d ticks, %.2f %.2f off, falling %.2f%n", speed, tick, glider.x - 10, glider.z + 6, glider.vy);
            assertTrue(tick < 500, "took " + tick);
            assertTrue(Math.hypot(glider.x - 10, glider.z + 6) < 1, "landed " + glider.x + " " + glider.z);
            assertTrue(fallen < 3, "would have fallen " + fallen);
            assertTrue(glider.vy > -0.4 && glider.across() < 0.35, "hit the ground at " + glider.vy + ", " + glider.across());
        }
    }
}
