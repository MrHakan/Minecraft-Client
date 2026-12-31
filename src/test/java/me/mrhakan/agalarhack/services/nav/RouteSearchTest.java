package me.mrhakan.agalarhack.services.nav;

import java.util.List;
import me.mrhakan.agalarhack.services.nav.Route.Move;
import me.mrhakan.agalarhack.services.nav.RouteSearch.Rules;
import me.mrhakan.agalarhack.services.nav.RouteSearch.Status;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RouteSearchTest {
    private static final Rules WALK = Rules.WALK_ONLY, DIG = new Rules(true, 0, 3, false),
            BUILD = new Rules(false, 64, 3, false), LEAP = new Rules(false, 0, 3, true);

    /** A floor at y = 0 to stand on at y = 1, wide enough to walk round things. */
    private static Sketch plain() { return Sketch.inTheAir().box(-20, 0, -20, 60, 0, 20, '#'); }

    private static RouteSearch search(Terrain world, Goal goal, Rules rules, int x, int y, int z) {
        RouteSearch search = new RouteSearch(world, goal, rules, x, y, z, 0);
        search.finish();
        return search;
    }

    private static Route route(Terrain world, Goal goal, Rules rules, int x, int y, int z) {
        RouteSearch search = search(world, goal, rules, x, y, z);
        assertEquals(Status.FOUND, search.status());
        assertTrue(search.route().complete());
        return search.route();
    }

    private static List<Move> moves(Route route) { return route.steps().stream().map(Route.Step::move).toList(); }
    private static long count(Route route, Move move) { return moves(route).stream().filter(move::equals).count(); }

    @Test void straightAcrossFlatGroundCostsWhatSprintingDoes() {
        Route route = route(plain(), Goal.at(20, 1, 0), WALK, 0, 1, 0);
        assertEquals(21, route.steps().size());
        assertEquals(20 * Costs.SPRINT, route.cost(), 1e-6);
        assertEquals(20, count(route, Move.WALK));
    }

    @Test void cutsCornersOnTheDiagonal() {
        Route route = route(plain(), Goal.at(10, 1, 10), WALK, 0, 1, 0);
        assertEquals(10, count(route, Move.WALK));
        assertEquals(10 * Costs.DIAGONAL * Costs.SPRINT, route.cost(), 1e-6);
    }

    @Test void neverCutsACornerThroughAWall() {
        Sketch world = plain().box(1, 1, 0, 1, 2, 0, '#');
        Route route = route(world, Goal.at(1, 1, 1), WALK, 0, 1, 0);
        assertEquals(2, count(route, Move.WALK));
    }

    @Test void walksRoundAWallThatMayNotBeDug() {
        Sketch world = plain().box(5, 1, -6, 5, 3, 6, '#');
        Route route = route(world, Goal.at(10, 1, 0), WALK, 0, 1, 0);
        assertTrue(route.steps().stream().noneMatch(step -> step.x() == 5 && Math.abs(step.z()) <= 6));
    }

    @Test void digsThroughAWallWhenRoundIsLonger() {
        Sketch world = plain().box(5, 1, -20, 5, 3, 20, '#');
        assertEquals(Status.UNREACHABLE, search(boxed(world), Goal.at(10, 1, 0), WALK, 0, 1, 0).status());
        Route route = route(world, Goal.at(10, 1, 0), DIG, 0, 1, 0);
        assertEquals(10 * Costs.SPRINT + 60, route.cost(), 1e-6);
    }

    /** Whoever is twice as fast gets round it in half the time, and no sooner through it. */
    @Test void goesRoundWhatASlowerOneDigsThrough() {
        Sketch world = plain().box(5, 1, -9, 5, 3, 9, '#');
        assertTrue(route(world, Goal.at(10, 1, 0), DIG, 0, 1, 0).steps().stream().anyMatch(step -> step.x() == 5 && step.z() == 0));
        Route round = route(world, Goal.at(10, 1, 0), DIG.running(Costs.SPRINT / 2.5), 0, 1, 0);
        assertTrue(round.steps().stream().noneMatch(step -> step.x() == 5 && Math.abs(step.z()) <= 9), round.toString());
        assertTrue(round.cost() < 60, round.toString());
    }

    /** Closes the plain in, so a search that finds nothing ends. */
    private static Sketch boxed(Sketch world) {
        return world.box(-21, 1, -21, -21, 4, 21, '#').box(61, 1, -21, 61, 4, 21, '#')
                .box(-21, 1, -21, 61, 4, -21, '#').box(-21, 1, 21, 61, 4, 21, '#').box(-21, 4, -21, 61, 4, 21, '#');
    }

    /** A drop on the rim of a field lies one cell above where whoever picks it up stands. */
    @Test void picksUpWhatLiesALittleAboveTheGround() {
        Goal goal = Goal.lying(10, 2, 0);
        assertTrue(goal.reached(10, 2, 0) && goal.reached(10, 1, 0));
        assertTrue(!goal.reached(10, 0, 0) && !goal.reached(10, 3, 0) && !goal.reached(9, 1, 0));
        assertEquals(Status.UNREACHABLE, search(room(), Goal.at(10, 2, 0), WALK, 0, 1, 0).status());
        assertEquals(10 * Costs.SPRINT, route(room(), goal, WALK, 0, 1, 0).cost(), 1e-6);
    }

    @Test void neverDigsWhatHasToStay() {
        Sketch world = room().box(5, 1, -5, 5, 3, 5, '=');
        assertEquals(Status.UNREACHABLE, search(world, Goal.at(10, 1, 0), DIG, 0, 1, 0).status());
    }

    /** With Jesus on, water is walked on, at the speed that has, and one goes under only for what is down there. */
    @Test void keepsToTheTopOfWaterThatCarries() {
        // Four deep, between two walls.
        Sketch lake = Sketch.inTheAir().box(-5, 0, -3, 30, 0, 3, 'B').box(-5, 1, -3, 30, 4, 3, 'B').box(0, 1, -2, 19, 4, 2, '~').box(-5, 5, -3, 30, 7, -3, 'B').box(-5, 5, 3, 30, 7, 3, 'B');
        RouteSearch.Rules carried = WALK.carried(true, 9);
        Route over = route(lake, Goal.at(25, 5, 0), carried, -3, 5, 0);
        assertTrue(over.steps().stream().allMatch(step -> step.y() >= 4), over.toString());
        assertEquals(20 * Costs.ON_WATER, over.steps().stream().filter(step -> step.y() == 4).mapToDouble(Route.Step::cost).sum(), 12);
        assertTrue(over.cost() > route(lake, Goal.at(25, 5, 0), WALK, -3, 5, 0).cost());
        assertEquals(1, route(lake, Goal.at(10, 1, 0), carried, -3, 5, 0).end().y());
    }

    /** With Step on, a rise is walked up, and one of two blocks as well when it is set to that. */
    @Test void walksUpWhatStepLetsItWalkUp() {
        Sketch world = room().box(5, 1, -5, 15, 2, 5, 'B');
        assertEquals(Status.UNREACHABLE, search(world, Goal.at(10, 3, 0), WALK, 0, 1, 0).status());
        assertEquals(Status.UNREACHABLE, search(world, Goal.at(10, 3, 0), WALK.carried(false, 16), 0, 1, 0).status());
        // From the block before it one needs four high to get up two.
        assertEquals(Status.UNREACHABLE, search(world, Goal.at(10, 3, 0), WALK.carried(false, 32), 0, 1, 0).status());
        world.box(-5, 4, -5, 15, 4, 5, '.');
        Route up = route(world, Goal.at(10, 3, 0), WALK.carried(false, 32), 0, 1, 0);
        assertEquals(1, count(up, Move.JUMP));
        assertEquals(10 * Costs.SPRINT + Costs.JUMP / 2, up.cost(), 1e-6);
        world.box(5, 2, -5, 15, 2, 5, '.');
        assertEquals(10 * Costs.SPRINT, route(world, Goal.at(10, 2, 0), WALK.carried(false, 16), 0, 1, 0).cost(), 1e-6);
        assertEquals(10 * Costs.SPRINT + Costs.JUMP, route(world, Goal.at(10, 2, 0), WALK, 0, 1, 0).cost(), 1e-6);
    }

    /** A room of bedrock, so that there is no way round, over or under. */
    private static Sketch room() { return new Sketch('B').box(-5, 1, -5, 15, 3, 5, '.'); }

    @Test void neverLetsLavaOut() {
        // The only way on is through one block with lava behind it.
        Sketch world = new Sketch('#').box(0, 1, 0, 3, 2, 0, '.').box(5, 1, 0, 5, 2, 0, 'L').box(7, 1, 0, 9, 2, 0, '.');
        Route route = route(world, Goal.at(8, 1, 0), DIG, 0, 1, 0);
        for (Route.Step step : route.steps()) {
            for (int[] beside : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                for (int up = 0; up <= 1; up++) {
                    boolean dug = world.block(step.x(), step.y() + up, step.z()) == '#';
                    assertFalse(dug && world.block(step.x() + beside[0], step.y() + up, step.z() + beside[1]) == 'L',
                            "opened a wall that held lava back at " + step);
                }
            }
        }
    }

    @Test void leavesTheGravelAloneThatHoldsLavaUp() {
        for (char above : new char[] { 'L', '.' }) {
            Sketch world = room().box(5, 1, -5, 5, 3, 5, 'B').box(5, 1, 0, 5, 3, 0, 'v').set(5, 4, 0, above);
            var search = new RouteSearch(world, Goal.at(9, 1, 0), DIG, 0, 1, 0, 0);
            var state = RouteSearch.Status.RUNNING;
            while (state == RouteSearch.Status.RUNNING) state = search.advance(50_000_000);
            assertEquals(above == '.', state == RouteSearch.Status.FOUND, "with " + above + " on top of the gravel it ended " + state);
        }
    }

    @Test void climbsAStaircaseAndStepsDownAgain() {
        Sketch world = plain();
        for (int i = 1; i <= 3; i++) world.box(4 + i, 1, -20, 4 + i, i, 20, '#');
        Route route = route(world, Goal.at(12, 1, 0), WALK, 0, 1, 0);
        assertEquals(3, count(route, Move.JUMP));
        assertTrue(count(route, Move.DROP) >= 1);
    }

    @Test void walksOntoASlabWithoutJumping() {
        Sketch world = plain().box(3, 1, -20, 3, 1, 20, 's');
        Route route = route(world, Goal.at(6, 1, 0), WALK, 0, 1, 0);
        assertEquals(0, count(route, Move.JUMP));
        assertEquals(8, route.steps().get(3).rise());
        assertEquals(1.5, route.steps().get(3).floorY());
    }

    @Test void aFenceIsNoStep() {
        Sketch world = boxed(plain()).box(5, 1, -20, 5, 1, 20, 'f');
        assertEquals(Status.UNREACHABLE, search(world, Goal.at(10, 1, 0), WALK, 0, 1, 0).status());
    }

    @Test void dropsNoFurtherThanAllowed() {
        for (int depth = 1; depth <= 5; depth++) {
            Sketch world = Sketch.inTheAir().box(0, 10, 0, 3, 10, 0, '#').box(4, 10 - depth, 0, 8, 10 - depth, 0, '#');
            Status status = search(world, Goal.at(6, 11 - depth, 0), WALK, 0, 11, 0).status();
            assertEquals(depth <= 3 ? Status.FOUND : Status.UNREACHABLE, status, "a drop of " + depth);
        }
    }

    @Test void dropsAnyDistanceIntoWater() {
        Sketch world = Sketch.inTheAir().box(0, 40, 0, 3, 40, 0, '#').box(4, 0, 0, 8, 0, 0, '#').box(4, 1, 0, 4, 2, 0, '~');
        Route route = route(world, Goal.at(4, 2, 0), WALK, 0, 41, 0);
        assertEquals(Move.DROP, route.end().move());
    }

    @Test void swimsAcrossAndClimbsOut() {
        Sketch world = plain().box(5, 0, -20, 9, 0, 20, '~').box(5, -1, -20, 9, -1, 20, '#');
        Route route = route(world, Goal.at(14, 1, 0), WALK, 0, 1, 0);
        assertTrue(count(route, Move.SWIM) >= 4);
        assertTrue(route.steps().stream().filter(step -> step.move() == Move.SWIM).allMatch(step -> step.y() == 0));
    }

    @Test void divesNoDeeperThanABreathLasts() {
        // A shaft of water with something at the bottom of it.
        for (int deep : new int[] { 8, 30 }) {
            Sketch world = Sketch.inTheAir().box(-3, 60, -1, 3, 60, 1, '#').box(0, 60 - deep, 0, 0, 60, 0, '~').box(0, 59 - deep, 0, 0, 59 - deep, 0, '#');
            assertEquals(deep < 10 ? Status.FOUND : Status.UNREACHABLE, search(world, Goal.at(0, 60 - deep, 0), WALK, 2, 61, 0).status(), deep + " deep");
            assertEquals(Status.FOUND, search(world, Goal.at(0, 60 - deep, 0), WALK.holding(Integer.MAX_VALUE), 2, 61, 0).status(), deep + " deep with gills");
        }
    }

    @Test void whoeverIsUnderWaterAlreadyGetsAsFarAsTheirAirLasts() {
        // Sixteen down in the sea, with a shore to get out on. In one breath from the top that would be too far.
        Sketch world = plain().box(5, -16, -20, 30, 0, 20, '~').box(5, -17, -20, 30, -17, 20, '#');
        for (int air : new int[] { 60, 240 }) {
            RouteSearch search = new RouteSearch(world, Goal.at(0, 1, 0), WALK, 10, -16, 0, 0);
            search.airFor(air);
            assertEquals(air > 200 ? Status.FOUND : Status.UNREACHABLE, search.finish(), "with air for " + air);
        }
    }

    @Test void goingDownIntoWaterIsSwimmingNotFalling() {
        // Three deep all the way: along the top is quickest, whatever a step down looks like it costs.
        Sketch world = plain().box(5, -2, -20, 25, 0, 20, '~').box(5, -3, -20, 25, -3, 20, '#');
        Route route = route(world, Goal.at(30, 1, 0), WALK, 0, 1, 0);
        assertTrue(route.steps().stream().allMatch(step -> step.y() >= 0), "went under for nothing");
    }

    @Test void goesRoundRatherThanAgainstTheCurrentWhenItCan() {
        // Two ways through a wall three thick: a flooded one straight ahead, and a dry one off to the side.
        for (char water : new char[] { '~', '>', '<' }) for (boolean dry : new boolean[] { true, false }) {
            Sketch world = plain().box(5, 1, -20, 7, 3, 20, 'B').box(5, 1, 0, 7, 2, 0, water);
            if (dry) world.box(5, 1, 12, 7, 2, 12, '.');
            Route route = route(world, Goal.at(12, 1, 0), WALK, 0, 1, 0);
            boolean swam = route.steps().stream().anyMatch(step -> step.x() == 6 && step.z() == 0);
            assertEquals(water != '<' || !dry, swam, "water " + water + ", another way: " + dry);
        }
    }

    @Test void runningWaterIsPricedByWhichWayItGoes() {
        // One deep and with the head out, across a pool and back.
        double[] ticks = new double[3];
        for (int i = 0; i < 3; i++) {
            Sketch world = plain().box(5, 0, -20, 9, 0, 20, "~><".charAt(i)).box(5, -1, -20, 9, -1, 20, '#');
            ticks[i] = route(world, Goal.at(14, 1, 0), WALK, 0, 1, 0).cost();
        }
        assertEquals(ticks[0], ticks[1], 1e-6, "with the current");
        assertTrue(ticks[2] > ticks[0] + 9, "against it: " + ticks[2] + " for " + ticks[0]);
        // The figures of the game: 0.098 blocks a tick in still water, 0.028 against running water.
        assertEquals(0.098 / 0.028, 1 + Costs.upstream(1, 1, true), 1e-6);
    }

    @Test void doesNotSwimUpIntoALintel() {
        // A doorway two high with water to the top of it, and open water behind.
        Sketch world = Sketch.inTheAir().box(-3, 0, -3, 12, 5, 3, 'B').box(-2, 1, -2, 3, 4, 2, '.').box(4, 1, 0, 4, 2, 0, '~').box(5, 1, -2, 8, 2, 2, '~').box(5, 3, -2, 11, 5, 2, '.');
        Route route = route(world, Goal.at(10, 3, 0), DIG, 0, 1, 0);
        assertTrue(route.steps().stream().noneMatch(step -> step.x() == 4 && step.y() != 1), () -> "through the lintel: " + route.steps());
    }

    @Test void aPocketOfAirIsAsGoodAsTheSurface() {
        // Thirty blocks of flooded tunnel, two high, with and without room for the head halfway.
        for (boolean pocket : new boolean[] { false, true }) {
            Sketch world = Sketch.inTheAir().box(-6, 0, -2, 45, 6, 2, '#').box(-5, 2, 0, 40, 3, 0, '.').box(4, 1, 0, 34, 3, 0, '~');
            if (pocket) world.box(19, 3, 0, 19, 4, 0, '.');
            assertEquals(pocket ? Status.FOUND : Status.UNREACHABLE, search(world, Goal.at(38, 2, 0), WALK, 0, 2, 0).status(), "a pocket of air: " + pocket);
        }
    }

    @Test void climbsALadder() {
        Sketch world = plain().box(5, 1, -20, 5, 6, 20, '#').box(4, 1, 0, 4, 6, 0, 'H');
        Route route = route(world, Goal.at(5, 7, 0), WALK, 0, 1, 0);
        // Six up and one across: a jump gets onto the second rung, and another off the last one.
        assertEquals(4, count(route, Move.CLIMB));
        assertEquals(2, count(route, Move.JUMP));
    }

    @Test void opensAWoodenDoorButNotAnIronOne() {
        Sketch wood = room().box(5, 1, -5, 5, 3, 5, '=').box(5, 1, 0, 5, 2, 0, 'D');
        assertEquals(10 * Costs.SPRINT + 2 * Costs.DOOR, route(wood, Goal.at(10, 1, 0), DIG, 0, 1, 0).cost(), 1e-6);
        Sketch iron = room().box(5, 1, -5, 5, 3, 5, '=').box(5, 1, 0, 5, 2, 0, 'I');
        assertEquals(Status.UNREACHABLE, search(iron, Goal.at(10, 1, 0), DIG, 0, 1, 0).status());
    }

    @Test void bridgesAGapWithTheBlocksItHas() {
        Sketch world = Sketch.inTheAir().box(0, 10, 0, 3, 10, 0, '#').box(10, 10, 0, 14, 10, 0, '#');
        Route route = route(world, Goal.at(12, 11, 0), BUILD, 0, 11, 0);
        assertEquals(6, count(route, Move.BRIDGE));
        assertEquals(Status.UNREACHABLE, search(world, Goal.at(12, 11, 0), new Rules(false, 5, 3, false), 0, 11, 0).status());
    }

    @Test void buildsItsWayDownWhereItIsTooDeepToDrop() {
        for (int high = 3; high <= 9; high++) {
            // On top of a block of rock, with nothing but the way it is going to make for itself.
            Sketch world = plain().box(-2, 1, -2, 2, high, 2, 'B');
            assertEquals(high <= 3 ? Status.FOUND : Status.UNREACHABLE, search(world, Goal.at(12, 1, 0), WALK, 0, high + 1, 0).status(), high + " high without a block");
            Route route = route(world, Goal.at(12, 1, 0), BUILD, 0, high + 1, 0);
            assertEquals(Math.max(0, (high - 2) / 2), count(route, Move.LEDGE), high + " high: " + moves(route));
        }
    }

    @Test void buildsUpToALedge() {
        Sketch world = plain().box(3, 1, -20, 60, 4, 20, '#');
        Route route = route(world, Goal.at(6, 5, 0), BUILD, 0, 1, 0);
        // The last block up is a jump; the three before it have to be built.
        assertEquals(3, count(route, Move.PILLAR));
    }

    @Test void digsAWayDown() {
        Sketch world = new Sketch('#').box(0, 20, 0, 2, 21, 2, '.');
        Route route = route(world, Goal.at(1, 10, 1), DIG, 1, 20, 1);
        assertEquals(10, count(route, Move.DIG_DOWN) + count(route, Move.DROP));
    }

    @Test void leapsGapsOfUpToThree() {
        for (int gap = 1; gap <= 4; gap++) {
            Sketch world = Sketch.inTheAir().box(0, 10, 0, 3, 10, 0, '#').box(4 + gap, 10, 0, 9 + gap, 10, 0, '#');
            RouteSearch search = search(world, Goal.at(6 + gap, 11, 0), LEAP, 0, 11, 0);
            assertEquals(gap <= 3 ? Status.FOUND : Status.UNREACHABLE, search.status(), "a gap of " + gap);
            if (gap <= 3) assertEquals(1, count(search.route(), Move.LEAP));
        }
    }

    /** What failed once is held against every kind of move, or the next route is the same one again. */
    @Test void doesNotLeapOrBuildWhereItFailedBefore() {
        Sketch gap = Sketch.inTheAir().box(0, 10, 0, 3, 10, 1, '#').box(6, 10, 0, 9, 10, 1, '#');
        Route before = route(gap, Goal.at(9, 11, 0), LEAP, 0, 11, 0);
        assertTrue(before.steps().stream().anyMatch(step -> step.move() == Move.LEAP && step.z() == 0));
        Route after = route(gap.blame(6, 11, 0, 60), Goal.at(9, 11, 0), LEAP, 0, 11, 0);
        assertTrue(after.steps().stream().anyMatch(step -> step.move() == Move.LEAP && step.z() == 1));

        // Down in a hole with a step on one side: up by the step, or on a block put underfoot. Whichever failed, the other.
        Sketch hole = plain().box(-3, 1, -3, 9, 2, 3, 'B').box(0, 1, 0, 0, 2, 0, '.').set(0, 2, 1, '.');
        assertEquals(0, count(route(hole, Goal.at(3, 3, 0), BUILD, 0, 1, 0), Move.PILLAR));
        assertEquals(1, count(route(hole.blame(0, 2, 1, 60), Goal.at(3, 3, 0), BUILD, 0, 1, 0), Move.PILLAR));
        assertEquals(0, count(route(hole.blame(0, 2, 0, 120), Goal.at(3, 3, 0), BUILD, 0, 1, 0), Move.PILLAR));
    }

    @Test void leapsUpOneAndDownTwo() {
        for (int up = -3; up <= 2; up++) {
            Sketch world = Sketch.inTheAir().box(-4, 10, 0, 3, 10, 0, '#').box(6, 10 + up, 0, 9, 10 + up, 0, '#');
            assertEquals(up >= -2 && up <= 1 ? Status.FOUND : Status.UNREACHABLE, search(world, Goal.at(8, 11 + up, 0), LEAP, 0, 11, 0).status(), up + " up");
        }
        // Three wide and up as well is more than a run is good for, and so is any of it under a low ceiling.
        Sketch wide = Sketch.inTheAir().box(-4, 10, 0, 3, 10, 0, '#').box(7, 11, 0, 9, 11, 0, '#');
        assertEquals(Status.UNREACHABLE, search(wide, Goal.at(8, 12, 0), LEAP, 0, 11, 0).status());
        Sketch low = Sketch.inTheAir().box(-4, 10, 0, 3, 10, 0, '#').box(6, 11, 0, 9, 11, 0, '#').box(3, 14, 0, 6, 14, 0, '#');
        assertEquals(Status.UNREACHABLE, search(low, Goal.at(8, 12, 0), LEAP, 0, 11, 0).status());
    }

    /** Five deep would not kill anybody. It is still no place to jump about over when there is a way round. */
    @Test void leapsOverWhatIsHarmlessAndGoesRoundWhatIsNot() {
        for (int deep : new int[] { 2, 5 }) {
            // A trench two wide with ground on both sides, and a way round the end of it four blocks off.
            // Two deep it is worth a leap, and one across it: down there would be no way out again.
            Sketch world = Sketch.inTheAir().box(-4, 10, 0, 4, 10, 4, '#').box(7, 10, 0, 15, 10, 4, '#').box(5, 10, 4, 6, 10, 4, '#').box(5, 10 - deep, 0, 6, 10 - deep, 3, '#');
            long leaps = count(route(world, Goal.at(9, 11, 0), LEAP, 2, 11, 0), Move.LEAP);
            assertEquals(deep == 2 ? 1 : 0, leaps, "over a trench " + deep + " deep");
        }
    }

    @Test void fallsAsFarAsItCanAffordAndNoFurther() {
        for (int depth = 3; depth <= 20; depth++) {
            Sketch world = Sketch.inTheAir().box(0, 30, 0, 3, 30, 0, '#').box(4, 30 - depth, 0, 8, 30 - depth, 0, '#');
            RouteSearch search = search(world, Goal.at(6, 31 - depth, 0), new Rules(false, 0, 20, false), 0, 31, 0);
            // Twelve points can be spared out of twenty, and the first three blocks are free.
            assertEquals(depth <= 15 ? Status.FOUND : Status.UNREACHABLE, search.status(), "a drop of " + depth);
            if (depth <= 15) assertTrue(search.route().cost() >= (depth - 3) * Harm.PRICE, "a drop of " + depth + " for " + search.route().cost());
            RouteSearch weak = search(world, Goal.at(6, 31 - depth, 0), new Rules(false, 0, 20, false).with(new Harm(9, 3, 1, 0, false, false)), 0, 31, 0);
            assertEquals(depth <= 4 ? Status.FOUND : Status.UNREACHABLE, weak.status(), "a drop of " + depth + " with little left");
        }
    }

    @Test void takesTheStairsRatherThanTheDamage() {
        // Eight down, and a way round by steps that takes some thirty blocks more.
        Sketch world = Sketch.inTheAir().box(0, 20, 0, 3, 20, 12, '#').box(4, 12, 0, 12, 12, 0, '#');
        for (int i = 0; i <= 8; i++) world.box(4 + i, 20 - i, 12, 4 + i, 20 - i, 12, '#');
        world.box(12, 12, 0, 12, 12, 12, '#');
        Route route = route(world, Goal.at(6, 13, 0), new Rules(false, 0, 20, false), 0, 21, 0);
        assertTrue(route.steps().stream().anyMatch(step -> step.z() == 12), "jumped down eight blocks to save a walk");
    }

    @Test void jumpsDownOntoWhatIsSoft() {
        for (char landing : new char[] { '#', 'h', 'j', 'b' }) {
            Sketch world = Sketch.inTheAir().box(0, 20, 0, 3, 20, 0, '#').box(4, 13, 0, 4, 13, 0, landing).box(5, 13, 0, 8, 13, 0, '#');
            RouteSearch search = search(world, Goal.at(7, 14, 0), WALK, 0, 21, 0);
            assertEquals(landing == '#' ? Status.UNREACHABLE : Status.FOUND, search.status(), "seven down onto " + landing);
        }
    }

    @Test void crossesMagmaOnlyWhenThereIsNoWayRound() {
        Sketch round = plain().box(5, 0, -4, 7, 0, 4, 'm');
        assertTrue(route(round, Goal.at(12, 1, 0), WALK, 0, 1, 0).steps().stream().noneMatch(step -> step.x() >= 5 && step.x() <= 7 && Math.abs(step.z()) <= 4), "walked over the magma");
        Sketch only = room().box(5, 0, -5, 7, 0, 5, 'm');
        Route route = route(only, Goal.at(12, 1, 0), WALK, 0, 1, 0);
        assertTrue(route.cost() > 3 * Costs.SNEAK, "crouching takes its time: " + route.cost());
        assertTrue(route.steps().stream().filter(step -> step.x() >= 5 && step.x() <= 7).allMatch(step -> step.move() == Move.WALK));
        assertEquals(12 * Costs.SPRINT, route(only, Goal.at(12, 1, 0), WALK.with(new Harm(20, 3, 1, 0, true, false)), 0, 1, 0).cost(), 1e-6, "somebody fireproof just walks");
    }

    @Test void leavesWhatAStalactiteHangsFrom() {
        // One way on, through a block with a spike hanging over it.
        Sketch world = room().box(5, 1, -5, 5, 3, 5, 'B').box(5, 1, 0, 5, 2, 0, '#').set(5, 3, 0, 't');
        assertEquals(Status.UNREACHABLE, search(world, Goal.at(9, 1, 0), DIG, 0, 1, 0).status());
    }

    @Test void leapsTheWidestOnlyWithRoomForARun() {
        for (int gap = 1; gap <= 3; gap++) {
            // Standing on one block with a wall in the back.
            Sketch world = Sketch.inTheAir().box(0, 10, 0, 0, 10, 0, '#').box(-1, 10, 0, -1, 14, 0, '#').box(1 + gap, 10, 0, 6 + gap, 10, 0, '#');
            assertEquals(gap <= 2 ? Status.FOUND : Status.UNREACHABLE, search(world, Goal.at(3 + gap, 11, 0), LEAP, 0, 11, 0).status(), "a gap of " + gap);
        }
    }

    @Test void walksRoundLavaRatherThanAlongIt() {
        Sketch world = plain().box(3, 0, -3, 17, 0, 0, 'L').box(3, -1, -3, 17, -1, 0, '#');
        Route route = route(world, Goal.at(20, 1, 1), WALK, 0, 1, 1);
        assertTrue(route.steps().stream().filter(step -> step.x() > 4 && step.x() < 16).noneMatch(step -> step.z() == 1),
                "walked the edge of the lava");
    }

    @Test void doesNotPutAFootOnATrapAtACornerEither() {
        Sketch ground = plain();
        Terrain wired = new Terrain() {
            @Override public int at(int x, int y, int z) { return ground.at(x, y, z); }
            @Override public double digTicks(int x, int y, int z) { return 30; }
            // A line of them with one gap.
            @Override public double caution(int x, int y, int z) { return x == 5 && y == 1 && z != 3 ? 30 : 0; }
            @Override public double danger(int x, int y, int z) { return caution(x, y, z); }
        };
        List<Route.Step> steps = route(wired, Goal.at(10, 1, 0), WALK, 0, 1, 0).steps();
        for (int i = 1; i < steps.size(); i++) for (int x : new int[] { steps.get(i - 1).x(), steps.get(i).x() }) for (int z : new int[] { steps.get(i - 1).z(), steps.get(i).z() })
            assertFalse(x == 5 && z != 3, "a foot on a plate between " + steps.get(i - 1) + " and " + steps.get(i));
    }

    @Test void staysOutOfFire() {
        Sketch world = plain().box(5, 1, -2, 5, 1, 2, '*');
        for (Route.Step step : route(world, Goal.at(10, 1, 0), WALK, 0, 1, 0).steps()) {
            assertNotEquals('*', world.block(step.x(), step.y(), step.z()));
        }
    }

    @Test void sandComingDownIsCounted() {
        Sketch world = boxed(plain()).box(5, 1, -20, 5, 3, 20, '=').box(5, 1, 0, 5, 1, 0, '.').set(5, 2, 0, 'v').set(5, 3, 0, 'v');
        // The block at head height, and the one that falls into its place.
        assertEquals(10 * Costs.SPRINT + 12 + 12 + 4, route(world, Goal.at(10, 1, 0), DIG, 0, 1, 0).cost(), 1e-6);
    }

    @Test void goesToTheEdgeOfWhatIsLoadedAndStopsThere() {
        Sketch world = new Sketch('?').box(-20, 0, -20, 30, 0, 20, '#').box(-20, 1, -20, 30, 6, 20, '.');
        RouteSearch search = search(world, Goal.at(400, 1, 0), WALK, 0, 1, 0);
        assertEquals(Status.PARTIAL, search.status());
        assertFalse(search.route().complete());
        assertEquals(30, search.route().end().x());
        assertTrue(search.expanded() < 500, "looked at " + search.expanded() + " cells to walk straight ahead");
    }

    @Test void aColumnIsReachedAtWhateverHeightItsGroundIs() {
        Sketch world = plain();
        for (int i = 1; i <= 3; i++) world.box(4 + i, 1, -20, 60, i, 20, '#');
        assertEquals(4, route(world, Goal.column(20, 5), WALK, 0, 1, 0).end().y());
    }

    @Test void touchingEndsBesideTheBlock() {
        Sketch world = plain().set(10, 2, 3, '=');
        Route.Step end = route(world, Goal.touching(10, 2, 3), WALK, 0, 1, 0).end();
        assertTrue(Math.abs(10 - end.x()) + Math.abs(3 - end.z()) <= 1);
    }

    @Test void theNearestOfSeveralWins() {
        Goal both = Goal.any(List.of(Goal.at(-15, 1, 0), Goal.at(12, 1, 0)));
        assertEquals(12, route(plain(), both, WALK, 0, 1, 0).end().x());
    }

    @Test void twoRoutesJoinWhereTheyMeet() {
        Route first = route(plain(), Goal.at(10, 1, 0), WALK, 0, 1, 0), second = route(plain(), Goal.at(20, 1, 0), WALK, 10, 1, 0);
        Route joined = first.then(second);
        assertEquals(21, joined.steps().size());
        assertEquals(first.cost() + second.cost(), joined.cost(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> second.then(second));
    }

    @Test void aLongSearchIsQuick() {
        // Rolling ground, 400 blocks across: what a journey over real hills looks like.
        Terrain hills = new Terrain() {
            private int height(int x, int z) { return (int) Math.round(8 * Math.sin(x / 9.0) + 8 * Math.cos(z / 11.0)); }
            @Override public int at(int x, int y, int z) { return y <= height(x, z) ? FULL : REPLACEABLE; }
            @Override public double digTicks(int x, int y, int z) { return 30; }
        };
        int y = (int) Math.round(8 * Math.sin(0) + 8 * Math.cos(0)) + 1;
        RouteSearch search = new RouteSearch(hills, Goal.column(400, 40), new Rules(true, 64, 3, true), 0, y, 0, 0);
        long started = System.nanoTime();
        assertEquals(Status.FOUND, search.finish());
        long took = (System.nanoTime() - started) / 1_000_000;
        assertTrue(took < 5000, "took " + took + " ms for " + search.expanded() + " cells");
    }

    /** Going into a cell aslant failed. It is as good as ever from the front, and no reason to go all the way round. */
    @Test void holdsAFailureAgainstTheStepAndNotTheCell() {
        // A wall with a gap in it, and a longer way round its end.
        Sketch world = plain().box(5, 1, -20, 5, 3, 12, '#').box(5, 1, 0, 5, 3, 0, '.');
        Goal goal = Goal.at(10, 1, 0);
        Route before = route(world, goal, WALK, 0, 1, 0);
        int gap = before.steps().stream().filter(step -> step.x() == 5).findFirst().map(before.steps()::indexOf).orElseThrow();
        Route.Step behind = before.steps().get(gap + 1), beyond = new Route.Step(Move.WALK, 6, 1, 1, 0, 0);
        Faults faults = new Faults();
        faults.failed(before.steps().get(gap), new Route.Step(Move.WALK, 6, 1, 0, 0, 0));
        faults.failed(before.steps().get(gap), beyond);
        faults.failed(before.steps().get(gap), new Route.Step(Move.WALK, 6, 1, -1, 0, 0));
        // Every way out of the gap has failed: then it is round the end after all.
        Route round = route(world.after(faults), goal, WALK, 0, 1, 0);
        assertTrue(round.steps().stream().noneMatch(step -> step.x() == 5 && step.z() == 0), "went back into the gap");
        Faults one = new Faults();
        one.failed(new Route.Step(Move.WALK, 4, 1, -1, 0, 0), new Route.Step(Move.WALK, 5, 1, 0, 0, 0));
        Route again = route(world.after(one), goal, WALK, 0, 1, 0);
        assertTrue(again.steps().stream().anyMatch(step -> step.x() == 5 && step.z() == 0), "one bad step kept it out of the gap");
        assertTrue(again.cost() <= before.cost() + Faults.HINT + 1e-6);
        one.failed(new Route.Step(Move.WALK, 4, 1, 0, 0, 0), new Route.Step(Move.WALK, 5, 1, 0, 0, 0));
        assertEquals(Faults.HINT + Faults.CELL, one.cell(5, 1, 0));
    }

    /** What is held against a step takes no time. Under water it once counted as breath, and the only way through was forbidden instead of dearer. */
    @Test void aFailureUnderWaterCostsNoBreath() {
        Sketch world = Sketch.inTheAir().box(-8, 0, -4, 24, 8, 4, 'B').box(-6, 4, 0, 1, 6, 0, '.').box(1, 1, 0, 1, 4, 0, '~').box(-6, 3, 0, 0, 3, 0, 'B')
            .box(1, 1, 0, 7, 2, 0, '~').box(7, 1, 0, 7, 4, 0, '~').box(7, 5, 0, 20, 6, 0, '.').box(8, 4, 0, 20, 4, 0, '.');
        assertEquals(Status.FOUND, search(world, Goal.at(12, 4, 0), WALK, -4, 4, 0).status());
        Faults faults = new Faults();
        for (int y = 1; y <= 2; y++) faults.failed(new Route.Step(Move.SWIM, 3, y, 0, 0, 0), new Route.Step(Move.SWIM, 4, y, 0, 0, 0));
        assertEquals(Status.FOUND, search(world.after(faults), Goal.at(12, 4, 0), WALK, -4, 4, 0).status());
    }

    @Test void keepsToTheLineOverOpenGround() {
        Route route = route(plain(), Goal.at(50, 1, 17), WALK, 0, 1, 0);
        assertEquals((33 + 17 * Costs.DIAGONAL) * Costs.SPRINT, route.cost(), 1e-6);
        assertEquals(route.cost(), route.steps().stream().mapToDouble(Route.Step::cost).sum(), 1e-6);
        for (Route.Step step : route.steps()) assertTrue(Math.abs(step.z() - step.x() * 17 / 50.0) <= 0.51, step + " is beside the line");
        // Round what stands in the way, and never through a corner.
        Sketch world = plain().box(20, 1, 0, 21, 3, 12, '#').box(35, 1, 10, 36, 3, 18, '#');
        List<Route.Step> steps = route(world, Goal.at(50, 1, 17), WALK, 0, 1, 0).steps();
        for (int i = 1; i < steps.size(); i++) {
            Route.Step a = steps.get(i - 1), b = steps.get(i);
            assertTrue(Math.abs(a.x() - b.x()) <= 1 && Math.abs(a.z() - b.z()) <= 1);
            assertTrue(Terrain.open(world.at(b.x(), 1, b.z())) && Terrain.open(world.at(a.x(), 1, b.z())) && Terrain.open(world.at(b.x(), 1, a.z())), "cuts a corner at " + b);
        }
    }

    /** Ice that is dug with something under it is water a moment later, and that runs into the tunnel. */
    @Test void doesNotDigATunnelThroughIceThatFloodsIt() {
        Sketch berg = Sketch.inTheAir().box(-2, 0, -1, 14, 0, 1, 'B').box(-2, 1, -1, 14, 2, -1, 'B').box(-2, 1, 1, 14, 2, 1, 'B').box(-2, 3, -1, 14, 3, 1, 'B').box(5, 1, 0, 6, 2, 0, 'i');
        assertEquals(Status.UNREACHABLE, search(boxed(berg), Goal.at(10, 1, 0), DIG, 0, 1, 0).status());
        assertEquals(Status.FOUND, search(boxed(berg.box(5, 1, 0, 6, 2, 0, '#')), Goal.at(10, 1, 0), DIG, 0, 1, 0).status());
        // The ice on a lake is another matter: there is water under it anyway.
        Sketch lake = Sketch.inTheAir().box(-3, 0, -3, 9, 6, 3, 'B').box(-2, 1, -2, 8, 3, 2, '~').box(-2, 4, -2, 8, 4, 2, 'i').box(-2, 5, -2, 8, 6, 2, '.');
        assertEquals(Status.FOUND, search(lake, Goal.at(6, 2, 0), DIG, 0, 5, 0).status());
    }

    /** The lava is beside the gravel and not beside what is dug. It comes in all the same, once the gravel is down. */
    @Test void seesLavaBesideWhatIsGoingToFall() {
        Sketch world = Sketch.inTheAir().box(0, 0, 0, 4, 9, 4, '#').box(2, 3, 2, 2, 5, 2, 'v');
        assertTrue(!RouteSearch.holdsBack(world, 2, 2, 2, Terrain.LAVA));
        for (int y = 3; y <= 5; y++) assertTrue(RouteSearch.holdsBack(new Sketch('.').box(0, 0, 0, 4, 9, 4, '#').box(2, 3, 2, 2, 5, 2, 'v').set(3, y, 2, 'L'), 2, 2, 2, Terrain.LAVA), "at " + y);
        assertTrue(!RouteSearch.holdsBack(world.set(3, 6, 2, 'L'), 2, 2, 2, Terrain.LAVA), "above all of it nothing has moved");
    }

    /** Three points of damage for each of these ledges. One is nothing much, and four of them kill whoever has eleven. */
    @Test void addsUpWhatFallsDo() {
        Sketch stairs = Sketch.inTheAir();
        for (int ledge = 0; ledge < 4; ledge++) stairs.box(ledge * 3, 0, -1, ledge * 3 + 2, 30 - ledge * 6, 1, 'B');
        stairs.box(-1, 0, -1, -1, 40, 1, 'B').box(12, 0, -1, 12, 40, 1, 'B').box(0, 0, -2, 11, 40, -2, 'B').box(0, 0, 2, 11, 40, 2, 'B');
        Goal bottom = Goal.at(11, 13, 0);
        Rules careless = new Rules(false, 0, 20, false);
        assertEquals(Status.FOUND, search(stairs, bottom, careless.with(new Harm(20, 3, 1, 0, false, false)), 0, 31, 0).status());
        assertEquals(Status.UNREACHABLE, search(stairs, bottom, careless.with(new Harm(14, 3, 1, 0, false, false)), 0, 31, 0).status());
        assertEquals(Status.FOUND, search(stairs, Goal.at(5, 25, 0), careless.with(new Harm(14, 3, 1, 0, false, false)), 0, 31, 0).status());
    }

    @Test void takingItsTimeFindsNoWorseAWayAndHurryingStillArrives() {
        Sketch world = plain().box(10, 1, -14, 11, 3, 20, '#').box(25, 1, -20, 26, 3, 14, '#').box(40, 1, -14, 41, 3, 20, '#');
        Goal goal = Goal.at(55, 1, 0);
        double usual = route(world, goal, WALK, 0, 1, 0).cost();
        RouteSearch patient = new RouteSearch(world, goal, WALK, 0, 1, 0, 0), late = new RouteSearch(world, goal, WALK, 0, 1, 0, 0);
        patient.takeTime();
        assertEquals(Status.FOUND, patient.finish());
        assertTrue(patient.route().cost() <= usual + 1e-6);
        late.takeTime();
        late.advance(0);
        late.hurry();
        assertEquals(Status.FOUND, late.finish());
        assertTrue(late.route().cost() < usual * 1.4);
    }
}
