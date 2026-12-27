package me.mrhakan.agalarhack.likeness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import me.mrhakan.agalarhack.likeness.Walk.Tick;

/**
 * Makes {@code crowd.txt} out of recordings: {@code CrowdMaker <folder of tools/human-play/measure.py people> <crowd.txt>}.
 *
 * <p>Everybody counts the same, however much there is of them. What is written holds no recording and nobody's name, only
 * the distribution over all of them and the distances between one and the rest, in order of size.
 */
public final class CrowdMaker {
    private static final int DRAWS = 20;

    private CrowdMaker() { }

    public static void main(String[] args) throws IOException {
        Map<String, List<List<Tick>>> people = new TreeMap<>();
        Map<String, List<Double>> again = new TreeMap<>();
        try (var files = Files.list(Path.of(args[0]))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".csv")).sorted().toList()) {
                String person = file.getFileName().toString().split("__")[0];
                List<Tick> ticks = read(file);
                people.computeIfAbsent(person, name -> new ArrayList<>()).addAll(Walk.stretches(ticks));
                again.computeIfAbsent(person, name -> new ArrayList<>()).addAll(Twice.again(ticks));
            }
        }
        people.values().removeIf(walks -> walks.stream().mapToInt(List::size).sum() < Crowd.TICKS);
        List<Map<Habit, double[]>> whole = new ArrayList<>();
        for (var walks : people.values()) whole.add(Habit.of(walks));

        Random chance = new Random(1);
        Map<Habit, double[]> usual = new EnumMap<>(Habit.class), apart = new EnumMap<>(Habit.class);
        for (Habit habit : Habit.values()) usual.put(habit, pool(whole, habit, -1));
        List<Map<Habit, Double>> draws = new ArrayList<>();
        int one = 0;
        for (var walks : people.values()) {
            for (int draw = 0; draw < DRAWS; draw++) {
                Map<Habit, double[]> some = Habit.of(some(walks, chance));
                Map<Habit, Double> off = new EnumMap<>(Habit.class);
                for (Habit habit : Habit.values()) if (Crowd.enough(habit, some.get(habit))) off.put(habit, Crowd.distance(Crowd.points(some.get(habit)), pool(whole, habit, one)));
                draws.add(off);
            }
            one++;
        }
        for (Habit habit : Habit.values()) apart.put(habit, draws.stream().filter(draw -> draw.containsKey(habit)).mapToDouble(draw -> draw.get(habit)).sorted().toArray());
        double[] over = draws.stream().mapToDouble(draw -> draw.entrySet().stream().filter(entry -> entry.getValue() > Crowd.at(apart.get(entry.getKey()), 0.95)).count()).sorted().toArray();
        int most = (int) Math.ceil(Crowd.at(over, 0.95));

        // One number for each who came past somewhere at least three times: how far beside their first way the second one was.
        double[] beside = again.values().stream().filter(gaps -> gaps.size() >= 3).mapToDouble(gaps -> Crowd.at(gaps.stream().mapToDouble(Double::doubleValue).sorted().toArray(), 0.5)).sorted().toArray();

        StringBuilder out = new StringBuilder("# How people walk. Made by CrowdMaker from " + people.size() + " people and " + people.values().stream().flatMap(List::stream).mapToInt(List::size).sum()
                + " ticks of walking in the contractor data of\n# OpenAI's Video PreTraining (MIT licence); see docs/HUMAN_PLAY.md. Do not edit: a limit that is changed by hand is no measurement any more.\n");
        out.append("most ").append(most).append('\n');
        out.append("beside").append(numbers(beside));
        for (Habit habit : Habit.values()) out.append("usual ").append(habit).append(numbers(usual.get(habit)));
        for (Habit habit : Habit.values()) out.append("apart ").append(habit).append(numbers(Crowd.points(apart.get(habit))));
        Files.createDirectories(Path.of(args[1]).toAbsolutePath().getParent());
        Files.writeString(Path.of(args[1]), out);
        for (Habit habit : Habit.values()) System.out.printf(Locale.ROOT, "%-13s 10%% %7.3f  middle %7.3f  90%% %7.3f   limit %6.3f   %s%n", habit, Crowd.at(usual.get(habit), 0.1), Crowd.at(usual.get(habit), 0.5), Crowd.at(usual.get(habit), 0.9), Crowd.at(apart.get(habit), 0.95), habit.what);
        System.out.println("the same way twice, blocks apart, for each person: " + Arrays.toString(beside) + " from " + again.values().stream().mapToInt(List::size).sum() + " legs");
        System.out.println(people.size() + " people; habits over the limit at once: " + Arrays.toString(new double[] { Crowd.at(over, 0.5), Crowd.at(over, 0.9), Crowd.at(over, 0.95), Crowd.at(over, 1) }));
    }

    /** All but one of them, each with the same weight. */
    private static double[] pool(List<Map<Habit, double[]>> whole, Habit habit, int but) {
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i < whole.size(); i++) if (i != but && Crowd.enough(habit, whole.get(i).get(habit))) points.add(Crowd.points(whole.get(i).get(habit)));
        return Crowd.points(points.stream().flatMapToDouble(Arrays::stream).sorted().toArray());
    }

    /** As much walking as the navigator is asked for, out of whole stretches in any order. */
    private static List<List<Tick>> some(List<List<Tick>> walks, Random chance) {
        List<List<Tick>> order = new ArrayList<>(walks), some = new ArrayList<>();
        Collections.shuffle(order, chance);
        int ticks = 0;
        for (List<Tick> walk : order) {
            if (ticks >= Crowd.TICKS) break;
            List<Tick> part = walk.size() > Crowd.TICKS - ticks + Walk.SHORTEST ? walk.subList(0, Crowd.TICKS - ticks + Walk.SHORTEST) : walk;
            some.add(part);
            ticks += part.size();
        }
        return some;
    }

    static List<Tick> read(Path file) throws IOException {
        List<Tick> ticks = new ArrayList<>();
        for (String line : Files.readAllLines(file)) {
            String[] at = line.split(",");
            ticks.add(new Tick(Double.parseDouble(at[0]), Double.parseDouble(at[1]), Double.parseDouble(at[2]), Double.parseDouble(at[3]), Double.parseDouble(at[4]), at[5].equals("1"), at[6].equals("1"), at[7].equals("1")));
        }
        return ticks;
    }

    private static String numbers(double[] numbers) {
        StringBuilder line = new StringBuilder();
        for (double number : numbers) line.append(' ').append(new java.math.BigDecimal(number).round(new java.math.MathContext(4)).stripTrailingZeros().toPlainString());
        return line.append('\n').toString();
    }
}
