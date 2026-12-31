package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.services.Gaze.Pace;
import me.mrhakan.agalarhack.services.Gaze.View;
import me.mrhakan.agalarhack.services.Gaze.Want;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GazeTest {
    /** Turns until the hand rests, and gives the view after every tick. */
    private static List<View> turn(Gaze gaze, float yaw, float pitch, Want want) {
        List<View> way = new ArrayList<>(List.of(new View(yaw, pitch)));
        for (int i = 0; i < 100; i++) {
            // A stroke may have hardly anything left for its last tick. It is at rest when it was so before as well.
            boolean rested = gaze.resting() && i > 0;
            View now = way.getLast(), next = gaze.step(now.yaw(), now.pitch(), want);
            if (rested && gaze.resting() && next.equals(now)) return way;
            way.add(next);
        }
        throw new AssertionError("never came to rest");
    }


    /** The medians measured in the recordings, and the range the middle eighty in a hundred lie in. */
    @Test void takesAsLongAsPeopleDo() {
        int[][] measured = { { 9, 2, 6 }, { 18, 3, 8 }, { 37, 4, 11 }, { 70, 5, 15 }, { 130, 5, 19 } };
        for (int[] one : measured) {
            double sum = 0;
            int usual = 0;
            for (int seed = 0; seed < 200; seed++) {
                int ticks = turn(new Gaze(seed), 0, 0, new Want(one[0], 0, 3, Pace.CALM)).size() - 1;
                sum += ticks;
                if (ticks >= one[1] && ticks <= one[2]) usual++;
                // A stroke and its correction, both of them slow.
                assertTrue(ticks >= 2 && ticks <= one[2] * 2 + 3, one[0] + " degrees took " + ticks);
            }
            // Eight in ten of people's strokes do, each by itself. Counted as here, a stroke and its correction as one, it is 72 to 82 in 100 of theirs, and 1 in 200 is longer than the limit above.
            assertTrue(usual >= 140, one[0] + " degrees took as long as usual only " + usual + " times of 200");
            assertTrue(sum / 200 >= one[1] + 0.5 && sum / 200 <= one[2], one[0] + " degrees took " + sum / 200 + " on average");
        }
    }

    /** Never a jump at either end. Fastest in the middle on the whole, but any one stroke may be fastest early or late, and no two are the same. */
    @Test void gathersSpeedAndSlowsDownAgain() {
        List<Double> middles = new ArrayList<>();
        for (int seed = 0; seed < 300; seed++) {
            List<View> way = turn(new Gaze(seed), 0, 0, new Want(120, 0, 5, Pace.CALM));
            double fastest = 0, first = way.get(1).yaw();
            int when = 0;
            for (int i = 1; i < way.size(); i++) if (way.get(i).yaw() - way.get(i - 1).yaw() > fastest) { fastest = way.get(i).yaw() - way.get(i - 1).yaw(); when = i; }
            // A correction may follow, and then the last tick of the big one is not the last of all.
            assertTrue(first < fastest / 2, "seed " + seed + " began with " + first + " of " + fastest);
            assertTrue(fastest <= 50.01, "nobody turned " + fastest + " degrees in a tick");
            middles.add((when - 0.5) / (way.size() - 1));
        }
        middles.sort(null);
        assertEquals(0.45, middles.get(150), 0.12);
        assertTrue(middles.get(30) < 0.35 && middles.get(270) > 0.55, "from " + middles.get(30) + " to " + middles.get(270));
    }

    @Test void endsUpWhereItWasMeantTo() {
        for (int seed = 0; seed < 300; seed++) {
            Want want = new Want(seed * 47 % 360 - 180, seed * 31 % 170 - 85, 1, Pace.CALM);
            View end = turn(new Gaze(seed), 12, -20, want).getLast();
            assertTrue(Math.abs(end.pitch()) <= 90);
            double off = RotationMath.apart(end.yaw(), end.pitch(), want.yaw(), want.pitch());
            assertTrue(off <= 1.001, "ended " + off + " off");
        }
    }

    /** Whatever it was asked for before, and however often that changed, it gets to where it is wanted in the end. */
    @Test void alwaysArrivesHoweverOftenItWasInterrupted() {
        var chance = new java.util.SplittableRandom(11);
        for (int seed = 0; seed < 4000; seed++) {
            Gaze gaze = new Gaze(seed);
            View view = new View(chance.nextInt(-900, 900), chance.nextInt(-90, 91));
            Want want = null;
            for (int change = 0; change < 6; change++) {
                float pitch = chance.nextInt(4) == 0 ? 90 - chance.nextInt(8) : chance.nextInt(-90, 91);
                want = new Want(chance.nextInt(-180, 180), pitch, chance.nextInt(1, 5), Pace.values()[chance.nextInt(3)]);
                for (int i = chance.nextInt(9); i > 0; i--) view = gaze.step(view.yaw(), view.pitch(), want);
            }
            int ticks = 0;
            while (RotationMath.apart(view.yaw(), view.pitch(), want.yaw(), want.pitch()) > want.slack() + 0.01 || !gaze.resting()) {
                assertTrue(++ticks < 60, "seed " + seed + " still at " + view + " for " + want);
                view = gaze.step(view.yaw(), view.pitch(), want);
            }
        }
    }

    /**
     * However the mark jumps about, and in the middle of whatever stroke: of all the ticks in which people moved their view, one in
     * four hundred was faster than this, and one in three thousand faster than what is left for an emergency.
     */
    @Test void isNeverFasterThanAHand() {
        var chance = new java.util.SplittableRandom(5);
        for (int seed = 0; seed < 4000; seed++) {
            Gaze gaze = new Gaze(seed);
            View view = new View(chance.nextInt(-900, 900), chance.nextInt(-90, 91));
            Want want = null;
            for (int tick = 0, change = 0; tick < 80; tick++) {
                if (change-- <= 0) {
                    want = new Want(chance.nextInt(-180, 180), chance.nextInt(-90, 91), chance.nextInt(0, 5), Pace.values()[chance.nextInt(3)]);
                    change = chance.nextInt(1, 14);
                }
                View next = gaze.step(view.yaw(), view.pitch(), want);
                double turned = Math.hypot(next.yaw() - view.yaw(), next.pitch() - view.pitch());
                assertTrue(turned <= (want.pace() == Pace.URGENT ? 70.01 : 50.01), "seed " + seed + " turned " + turned + " in a tick, " + want.pace());
                view = next;
            }
        }
    }

    @Test void leavesSmallErrorsAlone() {
        Gaze gaze = new Gaze(1);
        assertEquals(new View(10, 5), gaze.step(10, 5, new Want(13, 6, 6, Pace.CALM)));
        assertTrue(gaze.resting());
        assertNotEquals(new View(10, 5), gaze.step(10, 5, new Want(30, 6, 6, Pace.CALM)));
    }

    /** With the eyes on the sky every way is nearly the same way. The mouse still has to go all of it. */
    @Test void doesNotSpinWhenLookingStraightUp() {
        for (int seed = 0; seed < 200; seed++) {
            List<View> way = turn(new Gaze(seed), 0, -84, new Want(170, -80, 2, Pace.CALM));
            for (int i = 1; i < way.size(); i++) assertTrue(Math.abs(way.get(i).yaw() - way.get(i - 1).yaw()) < 60, "spun by " + (way.get(i).yaw() - way.get(i - 1).yaw()));
        }
    }

    @Test void goesTheShortWayRound() {
        for (View view : turn(new Gaze(5), 170, 0, new Want(-170, 0, 1, Pace.CALM))) assertTrue(view.yaw() > 165 && view.yaw() < 195, "went by " + view.yaw());
    }

    /** While turning, one tick in twenty of those people make changes by more than 13.8 degrees from the one before. Here no more do. */
    @Test void keepsUpWithAMarkThatMoves() {
        int moving = 0, jerks = 0;
        for (int seed = 0; seed < 50; seed++) {
            Gaze gaze = new Gaze(seed);
            View view = new View(0, 0);
            double before = 0;
            for (int i = 0; i < 80; i++) {
                View next = gaze.step(view.yaw(), view.pitch(), new Want(40 + i * 2, 10, 2, Pace.CALM));
                double speed = next.yaw() - view.yaw();
                if (speed > 0.6) { moving++; if (Math.abs(speed - before) > 13.8) jerks++; }
                before = speed;
                view = next;
            }
            assertTrue(Math.abs(view.yaw() - 198) < 20, "seed " + seed + " was at " + view.yaw());
        }
        assertTrue(jerks <= moving * 0.05, jerks + " jerks in " + moving + " ticks");
    }

    @Test void hurriesWhenItHasTo() {
        int calm = 0, urgent = 0;
        for (int seed = 0; seed < 100; seed++) {
            calm += turn(new Gaze(seed), 0, 0, new Want(150, 20, 3, Pace.CALM)).size();
            urgent += turn(new Gaze(seed), 0, 0, new Want(150, 20, 3, Pace.URGENT)).size();
        }
        assertTrue(urgent < calm * 0.7, urgent + " against " + calm);
        // In the middle of a calm turn already when it starts to matter.
        Gaze gaze = new Gaze(4);
        View view = new View(0, 0);
        for (int i = 0; i < 2; i++) view = gaze.step(view.yaw(), view.pitch(), new Want(150, 0, 3, Pace.CALM));
        assertTrue(turn(gaze, view.yaw(), view.pitch(), new Want(150, 0, 3, Pace.URGENT)).size() < 10);
    }

    @Test void peekingChangesNothing() {
        Gaze one = new Gaze(8), other = new Gaze(8);
        View a = new View(0, 0), b = a;
        Want want = new Want(80, 30, 1, Pace.CALM);
        for (int i = 0; i < 30; i++) {
            View seen = one.peek(a.yaw(), a.pitch(), want);
            a = one.step(a.yaw(), a.pitch(), want);
            b = other.step(b.yaw(), b.pitch(), want);
            assertEquals(b, a);
            if (i > 0 && i < 6) assertEquals(a.yaw(), seen.yaw(), 0.01, "tick " + i);
        }
    }

    @Test void startsAnewWhenThePlayerMovesTheMouse() {
        Gaze gaze = new Gaze(2);
        Want want = new Want(100, 0, 1, Pace.CALM);
        View view = new View(0, 0);
        for (int i = 0; i < 4; i++) view = gaze.step(view.yaw(), view.pitch(), want);
        View next = gaze.step(view.yaw() - 60, view.pitch(), want);
        assertTrue(Math.abs(next.yaw() - view.yaw() + 60) < 12, "the speed of a stroke that was broken off is gone");
    }

    /** Whatever shape chance gives a stroke, no hand is still in one tick and at full speed in the next. */
    @Test void neverGetsGoingWithAJerk() {
        double worst = 0;
        for (int seed = 0; seed < 400; seed++) {
            var chance = new java.util.SplittableRandom(seed);
            Gaze gaze = new Gaze(seed);
            float yaw = 0, pitch = 10;
            double before = 0, mark = 0;
            for (int tick = 0; tick < 160; tick++) {
                // Somewhere else every now and then, and never quite still, as it is for whoever walks.
                if (tick % 20 == 0) mark = yaw + chance.nextDouble(-110, 110);
                mark += chance.nextDouble(-1.5, 1.5);
                Gaze.View next = gaze.step(yaw, pitch, new Gaze.Want((float) mark, 14, 5, seed % 2 == 0 ? Gaze.Pace.CALM : Gaze.Pace.BRISK));
                double turned = Math.hypot(next.yaw() - yaw, next.pitch() - pitch);
                worst = Math.max(worst, turned - before);
                before = turned;
                yaw = next.yaw();
                pitch = next.pitch();
            }
        }
        org.junit.jupiter.api.Assertions.assertTrue(worst <= 23, "went off with a jerk of " + worst + " degrees");
    }
}
