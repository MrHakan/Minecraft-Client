package me.mrhakan.agalarhack.likeness;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What people are like, and how far they are from each other.
 *
 * <p>The distance between two distributions is the first Wasserstein distance: how far, on average, one has to be
 * shifted to become the other, in the unit of the habit itself. How far is too far is not for this code to say. Every person
 * recorded was held against all the others in the same way, with as much walking as is asked of the navigator, and
 * the limit is what 95 in 100 of those stay within. {@link CrowdMaker} works that out from the recordings.
 */
public final class Crowd {
    /** Ticks of walking that the limits are for. With less, chance alone takes one further from everybody. */
    public static final int TICKS = 2400;
    static final int POINTS = 100;

    /** How one habit compares: how far off it is, the limit, and how many in 100 people are nearer to the rest than this. */
    public record Score(Habit habit, int count, double middle, double usual, double distance, double limit, double nearer) {
        /** Within what 95 in 100 people stay within. With so many habits it is nothing unusual for somebody to miss one; see {@link Crowd#most()}. */
        public boolean human() { return distance <= limit; }
        /** Further from people than any of those recorded was from the others. That is no matter of chance. */
        public boolean nobody() { return nearer >= 100; }
        @Override public String toString() {
            return String.format(Locale.ROOT, "%-13s %s  middle %7.2f, people %7.2f   off by %6.3f of %6.3f allowed, further than %3.0f%% of people (n=%d)",
                    habit, nobody() ? "OFF " : human() ? "ok  " : "over", middle, usual, distance, limit, nearer, count);
        }
    }

    private final Map<Habit, double[]> usual = new EnumMap<>(Habit.class), apart = new EnumMap<>(Habit.class);
    private final int most;
    private final double[] beside;

    private Crowd(Map<Habit, double[]> usual, Map<Habit, double[]> apart, int most, double[] beside) { this.usual.putAll(usual); this.apart.putAll(apart); this.most = most; this.beside = beside; }

    /** How far beside their first way people go the second time, in blocks: one number for each person, in order. */
    public double[] beside() { return beside.clone(); }

    /** Out of how many habits at once 95 in 100 people are over the limit, at the most. */
    public int most() { return most; }

    public static Crowd recorded() {
        try (InputStream in = Crowd.class.getResourceAsStream("/human-play/crowd.txt")) {
            if (in == null) throw new IllegalStateException("human-play/crowd.txt is missing");
            Map<Habit, double[]> usual = new EnumMap<>(Habit.class), apart = new EnumMap<>(Habit.class);
            int most = -1;
            double[] beside = null;
            BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = lines.readLine()) != null; ) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] parts = line.split(" ");
                double[] numbers = Arrays.stream(parts, parts[0].equals("most") || parts[0].equals("beside") ? 1 : 2, parts.length).mapToDouble(Double::parseDouble).toArray();
                switch (parts[0]) {
                    case "usual" -> usual.put(Habit.valueOf(parts[1]), numbers);
                    case "apart" -> apart.put(Habit.valueOf(parts[1]), numbers);
                    case "most" -> most = (int) numbers[0];
                    case "beside" -> beside = numbers;
                    default -> throw new IllegalStateException("crowd.txt: " + parts[0]);
                }
            }
            if (usual.size() != Habit.values().length || apart.size() != usual.size() || most < 0 || beside == null) throw new IllegalStateException("crowd.txt is not whole; make it again");
            return new Crowd(usual, apart, most, beside);
        } catch (IOException failure) { throw new UncheckedIOException(failure); }
    }

    /** Every habit there are numbers for. One there are fewer than five of, and that is no share, says nothing. */
    public List<Score> compare(Map<Habit, double[]> somebody) {
        List<Score> scores = new ArrayList<>();
        somebody.forEach((habit, numbers) -> {
            if (!enough(habit, numbers)) return;
            double off = distance(points(numbers), usual.get(habit));
            double[] people = apart.get(habit);
            scores.add(new Score(habit, numbers.length, at(numbers, 0.5), at(usual.get(habit), 0.5), off, at(people, 0.95), 100.0 * Arrays.stream(people).filter(one -> one < off).count() / people.length));
        });
        return scores;
    }

    static boolean share(Habit habit) { return habit == Habit.REST_SHARE || habit == Habit.HOP_SHARE || habit == Habit.RUN_SHARE; }
    static boolean enough(Habit habit, double[] numbers) { return numbers.length >= (share(habit) ? 1 : 5); }

    /** The first Wasserstein distance between two distributions, each given as evenly spaced points of it. */
    public static double distance(double[] one, double[] other) {
        double sum = 0;
        for (int i = 0; i < POINTS; i++) sum += Math.abs(one[i] - other[i]);
        return sum / POINTS;
    }

    static double[] points(double[] sorted) {
        double[] points = new double[POINTS];
        for (int i = 0; i < POINTS; i++) points[i] = at(sorted, (i + 0.5) / POINTS);
        return points;
    }

    static double at(double[] sorted, double share) {
        double place = share * (sorted.length - 1);
        int low = (int) place;
        return low + 1 >= sorted.length ? sorted[sorted.length - 1] : sorted[low] + (sorted[low + 1] - sorted[low]) * (place - low);
    }
}
