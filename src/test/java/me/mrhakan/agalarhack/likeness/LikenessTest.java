package me.mrhakan.agalarhack.likeness;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiFunction;
import me.mrhakan.agalarhack.likeness.Walk.Tick;
import me.mrhakan.agalarhack.services.Gaze;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Whether the measure measures, and whether the hand of {@link Gaze} is one of the hands it was taken from. {@code LikenessGameTest} does the walking. */
class LikenessTest {
    private static final Crowd PEOPLE = Crowd.recorded();

    /** So many ticks along straight lines of so many blocks each, turning by so much after each, with a view that does what it is told. */
    private static List<Tick> course(int ticks, double speed, int leg, double bend, BiFunction<Double, Double, Double> hand) {
        List<Tick> walk = new ArrayList<>();
        double x = 0, z = 0, way = 0, yaw = 0;
        for (int i = 0; i < ticks; i++) {
            if (i > 0 && i % leg == 0) way += (i / leg % 2 == 0 ? 1 : -1) * bend;
            yaw = hand.apply(yaw, way);
            walk.add(new Tick(x, 64, z, yaw, 12, true, true, false));
            x -= Math.sin(Math.toRadians(way)) * speed;
            z += Math.cos(Math.toRadians(way)) * speed;
        }
        return walk;
    }

    private static List<Crowd.Score> scores(List<Tick> walk) { return PEOPLE.compare(Habit.of(Walk.stretches(walk))); }
    private static long over(List<Crowd.Score> scores) { return scores.stream().filter(score -> !score.human()).count(); }

    @Test void aDistanceIsHowFarOneWouldHaveToBeShifted() {
        double[] some = Crowd.points(new Random(1).doubles(5000).sorted().toArray()), further = Arrays.stream(some).map(one -> one + 3).toArray();
        assertEquals(0, Crowd.distance(some, some), 1e-12);
        assertEquals(3, Crowd.distance(some, further), 1e-9);
    }

    @Test void straightOnIsStraightAndACornerIsAsWideAsItIs() {
        Map<Habit, double[]> straight = Habit.of(Walk.stretches(course(300, 0.28, 1000, 0, (yaw, way) -> way)));
        assertEquals(0, Crowd.at(straight.get(Habit.WINDING), 1), 1e-9);
        assertEquals(0, straight.get(Habit.CORNER).length);
        assertEquals(1, straight.get(Habit.REST_SHARE)[0], 1e-9);
        assertEquals(1, straight.get(Habit.RUN_SHARE)[0], 1e-9);
        // Round a quarter of a circle of three blocks: four fifths of it are 3.8 blocks long.
        List<Tick> round = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            double gone = Math.clamp((i - 50) * 0.28 / 3, 0, Math.PI / 2), after = Math.max(0, (i - 50) * 0.28 - 3 * Math.PI / 2), before = Math.min(0, (i - 50) * 0.28);
            round.add(new Tick(-(3 - 3 * Math.cos(gone)) - after, 64, before + 3 * Math.sin(gone), 0, 0, true, true, false));
        }
        double[] corners = Habit.of(Walk.stretches(round)).get(Habit.CORNER);
        assertEquals(1, corners.length);
        assertEquals(3.8, corners[0], 0.7);
    }

    @Test void whatIsNoWalkIsLeftOut() {
        List<Tick> walk = course(200, 0.28, 1000, 0, (yaw, way) -> way), broken = new ArrayList<>(walk);
        Tick at = walk.get(100);
        broken.set(100, new Tick(at.x(), at.y(), at.z(), at.yaw(), at.pitch(), false, true, false));
        assertEquals(1, Walk.stretches(walk).size());
        assertEquals(2, Walk.stretches(broken).size());
        assertEquals(0, Walk.stretches(course(200, 0.01, 1000, 0, (yaw, way) -> way)).size());
    }

    @Test void theSameWayTwiceIsNoWayApart() {
        List<Tick> one = course(300, 0.28, 1000, 0, (yaw, way) -> way), beside = one.stream().map(at -> new Tick(at.x() + 0.5, at.y(), at.z(), 0, 0, true, true, false)).toList();
        assertTrue(Twice.gaps(one, one).size() > 3);
        assertTrue(Twice.gaps(one, one).stream().allMatch(gap -> gap == 0));
        assertTrue(Twice.gaps(one, beside).stream().allMatch(gap -> Math.abs(gap - 0.5) < 0.01));
    }

    /** A test nobody has seen fail proves nothing. These are the ways a machine walks, and each has to be told from people. */
    @Test void aMachineIsToldFromPeople() {
        // At once, at a steady speed, and a fifth of what is left each tick, which is how aim assistants are usually written.
        Map<String, BiFunction<Double, Double, Double>> machines = Map.of("at once", (yaw, way) -> way,
                "steadily", (yaw, way) -> yaw + Math.clamp(way - yaw, -10, 10), "ever slower", (yaw, way) -> yaw + (way - yaw) * 0.2);
        machines.forEach((name, hand) -> {
            List<Crowd.Score> scores = scores(course(Crowd.TICKS, 0.28, 70, 60, hand));
            assertTrue(over(scores) > PEOPLE.most(), name + " passes for a person: " + scores);
        });
    }

    /**
     * In what the hand is known not to be like people's yet. Every stroke of it has the one shape that the average of many
     * strokes has, while single ones are uneven and fastest early or late. A limit is never moved for it, and
     * this list may only ever get shorter; see docs/HUMAN_PLAY.md.
     */
    private static final Set<Habit> FOUND = EnumSet.of(Habit.STROKE_PEAK, Habit.STROKE_MIDDLE);

    /** Turns from 6 to 100 degrees, one after another, by the hand of the client. Only how it turns, not when or where to. */
    @Test void theHandTurnsLikeAPersons() {
        int hands = 20;
        Map<Habit, Integer> over = new EnumMap<>(Habit.class);
        Map<Habit, Crowd.Score> last = new EnumMap<>(Habit.class);
        for (long seed = 1; seed <= hands; seed++) for (Crowd.Score score : scores(turns(seed))) {
            if (!EnumSet.of(Habit.STROKE_TIME, Habit.STROKE_PEAK, Habit.STROKE_MIDDLE).contains(score.habit())) continue;
            over.merge(score.habit(), score.human() ? 0 : 1, Integer::sum);
            last.put(score.habit(), score);
        }
        assertEquals(3, over.size());
        // One person in twenty is over it. A hand that is more often than not is none of theirs.
        Set<Habit> off = EnumSet.noneOf(Habit.class);
        over.forEach((habit, times) -> { if (times * 2 > hands) off.add(habit); });
        assertEquals(FOUND, off, "over the limit so many times of " + hands + ": " + over + "\n" + last.values());
    }

    private static List<Tick> turns(long seed) {
        Gaze gaze = new Gaze(seed);
        Random chance = new Random(seed);
        List<Tick> walk = new ArrayList<>();
        float yaw = 0, pitch = 12, to = 0, down = 12;
        for (int i = 0; i < Crowd.TICKS; i++) {
            if (gaze.resting() && chance.nextInt(4) == 0) {
                to = yaw + (float) (Math.exp(chance.nextDouble(Math.log(6), Math.log(100))) * (chance.nextBoolean() ? 1 : -1));
                down = (float) Math.clamp(12 + chance.nextGaussian() * 9, -20, 40);
            }
            Gaze.View view = gaze.step(yaw, pitch, new Gaze.Want(to, down, 5, Gaze.Pace.CALM));
            yaw = view.yaw();
            pitch = view.pitch();
            walk.add(new Tick(0, 64, i * 0.28, yaw, pitch, true, true, false));
        }
        return walk;
    }
}
