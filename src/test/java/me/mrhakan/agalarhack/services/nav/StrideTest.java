package me.mrhakan.agalarhack.services.nav;

import java.util.List;
import java.util.function.IntUnaryOperator;
import me.mrhakan.agalarhack.services.nav.Body.Build;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Runs a body along drawn ground by nothing but what {@link Stride} says, and counts the ticks. */
class StrideTest {
    /** Ground five wide with walls beside it, as high as is said at each block of the way. */
    private static Sketch lane(int length, IntUnaryOperator height) {
        Sketch world = Sketch.inTheAir();
        for (int x = -3; x <= length + 6; x++) {
            int ground = height.applyAsInt(Math.clamp(x, 0, length));
            world.box(x, 0, -1, x, ground, 1, '#').box(x, 0, -2, x, ground + 4, -2, 'B').box(x, 0, 2, x, ground + 4, 2, 'B');
        }
        return world;
    }

    record Made(int ticks, double hurt, int bumps, int jumps, double worstMillis, boolean stuck) { }

    static Made run(Sketch world, List<Route.Step> steps, boolean lively, Stride.Ground ground) { return run(world, steps, lively, ground, null); }

    /** @param chance how much sooner or later the view comes round than was thought, tick by tick, or null for exactly so */
    static Made run(Sketch world, List<Route.Step> steps, boolean lively, Stride.Ground ground, java.util.SplittableRandom chance) {
        Route.Step first = steps.getFirst(), last = steps.getLast();
        Body body = new Body(Body.of(world), Build.PLAIN, Harm.BARE).at(first.x() + 0.5, first.floorY(), first.z() + 0.5).moving(0, -0.0784, 0).standing(true, false, 0);
        Stride stride = new Stride(steps, ground);
        float facing = (float) Math.toDegrees(Math.atan2(-(steps.get(1).x() - first.x()), steps.get(1).z() - first.z()));
        int ticks = 0, bumps = 0, jumps = 0;
        double worst = 0;
        while (ticks < 1500 && stride.passed(body.x, body.z) < steps.size() - 1) {
            long began = System.nanoTime();
            List<Stride.Tick> plan = stride.best(body, facing, lively);
            if (ticks > 200) worst = Math.max(worst, (System.nanoTime() - began) / 1e6);
            if (plan.isEmpty() && chance != null) return new Made(ticks, body.hurt, bumps, jumps, worst, true);
            assertFalse(plan.isEmpty(), "no way on from " + body.x + " " + body.y + " " + body.z + " after " + ticks);
            // Until the feet are down again, and at least for a few ticks.
            for (int i = 0; i < plan.size(); i++) {
                Stride.Tick now = plan.get(i);
                double[] to = { now.aimX(), now.aimZ() };
                double wanted = Math.toDegrees(Math.atan2(-(to[0] - body.x), to[1] - body.z)) - facing;
                facing += (float) ((wanted - 360 * Math.round(wanted / 360)) * (chance == null ? Stride.TURN : chance.nextDouble(0.2, 1.5) * Stride.TURN));
                body.tick(Stride.keys(body, facing, to, now.jump(), now.ease()));
                ticks++;
                if (now.jump()) jumps++;
                if (body.bumped) bumps++;
                // As the navigator does: somewhere else than was thought, or down again, and it is thought out anew.
                if (Math.abs(body.x - now.x()) + Math.abs(body.z - now.z()) >= (body.grounded ? 0.1 : 0.6) || Math.abs(body.y - now.y()) >= 0.1 || body.grounded != now.grounded()) { if (body.grounded) break; }
                if (i >= 3 && body.grounded) break;
            }
        }
        return new Made(ticks, body.hurt, bumps, jumps, worst, ticks >= 1500);
    }

    private static Route way(Sketch world, int x, int y, int z, Goal goal) {
        RouteSearch search = new RouteSearch(world, goal, RouteSearch.Rules.WALK_ONLY, x, y, z, 0);
        assertEquals(RouteSearch.Status.FOUND, search.finish());
        return search.route();
    }

    private static final Stride.Ground ANYWHERE = (x, y, z) -> false;
    private static Stride.Ground of(Sketch world) { return (x, y, z) -> RouteSearch.stand(world, x, y, z) >= 0; }

    /** @param stepwise what it takes step by step, measured in the client before there was a {@link Stride} */
    private record Lane(String name, int length, IntUnaryOperator height, int stepwise, int most) { }

    @Test void stepsDoNotCostTheRun() {
        for (Lane lane : List.of(new Lane("level", 64, x -> 0, 193, 190), new Lane("up every block", 40, x -> Math.clamp(x - 8, 0, 24), 277, 270),
                new Lane("up every third block", 56, x -> Math.clamp((x - 5) / 3, 0, 14), 276, 180), new Lane("down every block", 40, x -> 24 - Math.clamp(x - 8, 0, 24), 278, 160),
                new Lane("down every third block", 56, x -> 14 - Math.clamp((x - 5) / 3, 0, 14), 276, 190), new Lane("down two every fifth block", 56, x -> 18 - Math.clamp((x - 5) / 5 * 2, 0, 18), 264, 185),
                new Lane("hills", 80, x -> 4 + (int) Math.round(3 * Math.sin(x / 4.5) + Math.sin(x / 1.9)), 474, 350), new Lane("steps up and down", 60, x -> x / 3 % 2, 308, 215))) {
            Sketch world = lane(lane.length, lane.height);
            Made made = run(world, way(world, 0, lane.height.applyAsInt(0) + 1, 0, Goal.column(lane.length, 0)).steps(), true, of(world));
            assertTrue(made.ticks <= lane.most, lane.name + " takes " + made + ", and step by step " + lane.stepwise);
            assertEquals(0, made.hurt, lane.name);
        }
    }

    /** Nobody has to jump along who does not want to. Up a step there is no other way. */
    @Test void calmlyItJumpsOnlyUpSteps() {
        Sketch level = lane(40, x -> 0), down = lane(40, x -> 12 - Math.clamp((x - 5) / 3, 0, 12)), up = lane(40, x -> Math.clamp((x - 5) / 4, 0, 6));
        assertEquals(0, run(level, way(level, 0, 1, 0, Goal.column(40, 0)).steps(), false, of(level)).jumps);
        assertEquals(0, run(down, way(down, 0, 13, 0, Goal.column(40, 0)).steps(), false, of(down)).jumps);
        int jumps = run(up, way(up, 0, 1, 0, Goal.column(40, 0)).steps(), false, of(up)).jumps;
        assertTrue(jumps >= 6 && jumps <= 14, jumps + " jumps up six steps");
    }

    /** A ledge a block and a half wide over a drop that kills, down and round corners. */
    @Test void doesNotRunOffALedge() {
        Sketch world = Sketch.inTheAir().box(-40, 0, -40, 60, 0, 60, '#');
        int x = 0, z = 0, y = 30;
        world.box(-3, y, -1, 0, y, 0, '#');
        for (int leg = 0; leg < 8; leg++) for (int i = 0; i < 6; i++) {
            if (leg % 2 == 0) x++; else z++;
            if (i % 3 == 1) y--;
            world.set(x, y, z, '#');
        }
        for (boolean lively : new boolean[] { true, false }) {
            Made made = run(world, way(world, 0, 31, 0, Goal.at(x, y + 1, z)).steps(), lively, ANYWHERE);
            assertEquals(0, made.hurt);
            assertTrue(made.ticks < 400, made.toString());
        }
    }

    /**
     * Along the top of a wall one block wide, with corners, and up a block now and then, for a view that comes round now a fifth as fast as was thought and now half
     * as fast again. Before runs were tried with such views too, 17 of 60 fell. Where none bears it there is no run, and the navigator takes one step at a time.
     */
    @Test void leavesRoomForAViewThatIsNotQuiteThere() {
        Sketch world = Sketch.inTheAir().box(-40, 0, -40, 80, 0, 80, '#');
        int x = 0, z = 0, y = 8;
        world.box(-2, 1, -1, 0, y, 1, '#');
        for (int leg = 0; leg < 10; leg++) for (int i = 0; i < 4; i++) {
            if (leg % 2 == 0) x++; else z++;
            if (i == 2) y++;
            world.set(x, y, z, '#');
        }
        List<Route.Step> steps = way(world, 0, 9, 0, Goal.at(x, y + 1, z)).steps();
        int fell = 0, runs = 60;
        for (int seed = 0; seed < runs; seed++) if (run(world, steps, seed % 2 == 0, ANYWHERE, new java.util.SplittableRandom(seed)).hurt > 0) fell++;
        assertTrue(fell <= 5, fell + " times of " + runs);
    }

    @Test void doesNotTrampleFieldsOrTreadOnWhatGoesOff() {
        Sketch world = lane(40, x -> 10 - Math.clamp((x - 5) / 4, 0, 8));
        List<Route.Step> steps = way(world, 0, 11, 0, Goal.column(40, 0)).steps();
        // From some height down onto a field, which begins at the twentieth block.
        Stride.Ground field = new Stride.Ground() {
            @Override public boolean welcome(int x, int y, int z) { return true; }
            @Override public boolean lands(int x, int y, int z) { return x < 20; }
        };
        Body body = new Body(Body.of(world), Build.PLAIN, Harm.BARE).at(16.5, 8, 0.5).moving(0.15, -0.0784, 0).standing(true, true, 0);
        List<Stride.Tick> made = new Stride(steps, field).best(body, -90, true);
        for (int i = 1; i < made.size(); i++) assertFalse(made.get(i).grounded() && !made.get(i - 1).grounded() && made.get(i).x() > 20.3, "came down on it at " + made.get(i));
        Stride.Ground plate = new Stride.Ground() {
            @Override public boolean welcome(int x, int y, int z) { return true; }
            @Override public boolean touchy(int x, int y, int z) { return x == 18 && z == 0; }
        };
        for (Stride.Tick tick : new Stride(steps, plate).best(body, -90, true)) assertFalse(tick.grounded() && Math.floor(tick.x() + 0.3) >= 18 && Math.floor(tick.x() - 0.3) <= 18 && Math.abs(tick.z() - 0.5) < 0.8, "trod on it at " + tick);
    }

    /**
     * Through the one gap in two rows of plates, for a view that does not come round quite as was thought. Coming down right in front of a row at full speed there is no more
     * stopping and no way round, and that is where a run used to end now and then.
     */
    @Test void neverComesDownWhereItCannotStopBeforeATrap() {
        Sketch world = Sketch.inTheAir().box(-10, 0, -20, 60, 0, 20, '#');
        List<Route.Step> steps = new java.util.ArrayList<>();
        for (int i = 0; i <= 34; i++) steps.add(new Route.Step(Route.Move.WALK, i, 1, Math.min(i, 6), 0, 3.6));
        Stride.Ground traps = new Stride.Ground() {
            @Override public boolean welcome(int x, int y, int z) { return true; }
            @Override public boolean touchy(int x, int y, int z) { return (x == 12 || x == 20) && z != 6; }
        };
        int late = 0, runs = 400;
        for (int seed = 0; seed < runs; seed++) {
            var chance = new java.util.SplittableRandom(seed);
            Body body = new Body(Body.of(world), Build.PLAIN, Harm.BARE).at(0.5 + chance.nextDouble(), 1, chance.nextDouble()).moving(0.1, -0.0784, 0.1).standing(true, true, 0);
            Stride stride = new Stride(steps, traps, new Whim(seed * 7919L + 1));
            float facing = -45;
            boolean clear = true;
            for (int ticks = 0; ticks < 200 && clear && body.x < 24; ) {
                List<Stride.Tick> plan = stride.best(body, facing, true);
                if (plan.isEmpty()) { clear = Stride.stopsClear(traps, body.copy(), facing); break; }
                for (int i = 0; i < plan.size() && clear; i++, ticks++) {
                    Stride.Tick now = plan.get(i);
                    double[] to = { now.aimX(), now.aimZ() };
                    double wanted = Math.toDegrees(Math.atan2(-(to[0] - body.x), to[1] - body.z)) - facing;
                    facing += (float) ((wanted - 360 * Math.round(wanted / 360)) * chance.nextDouble(0.4, 1.4) * Stride.TURN);
                    body.tick(Stride.keys(body, facing, to, now.jump(), now.ease()));
                    clear = !body.grounded || !Stride.touches(traps, body);
                    if (i >= 3 && body.grounded) break;
                }
            }
            if (!clear) late++;
        }
        assertEquals(0, late, "times of " + runs);
    }

    @Test void saysSoWhenThereIsNoRunning() {
        // Straight on is a wall that nobody drew into the route.
        Sketch world = lane(20, x -> 0);
        List<Route.Step> steps = way(world, 0, 1, 0, Goal.column(20, 0)).steps();
        world.box(3, 1, -1, 3, 3, 1, 'B');
        Body body = new Body(Body.of(world), Build.PLAIN, Harm.BARE).at(0.5, 1, 0.5).moving(0, -0.0784, 0).standing(true, false, 0);
        List<Stride.Tick> made = new Stride(steps, of(world)).best(body, -90, true);
        assertTrue(made.isEmpty() || made.getLast().x() < 2.71);
        // And right in front of it, it does not pass running at it for a run.
        body.at(2.6, 1, 0.5);
        assertEquals(List.of(), new Stride(steps, of(world)).best(body, -90, true));
    }
}
