package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Which of many blocks to go for. Blocks that touch, or nearly, are one vein, and a vein of eight is
 * worth walking further for than a single block next door.
 */
final class Veins {
    private Veins() { }

    /** Blocks at most this far apart belong together. */
    private static final int TOUCH = 2;
    /** The effort of getting to any vein at all, in blocks of distance. */
    private static final double SETTING_OFF = 10;
    /** Veins nearly as good as the best are left for the route search to choose between, since it knows the ground. */
    private static final double NEARLY = 1.35;

    interface At { int x(); int y(); int z(); }

    /** @return the blocks of the veins that give most for the way to them, never none when there are any */
    static <B extends At> List<B> best(List<B> blocks, ToDoubleFunction<B> distance) {
        List<List<B>> veins = new ArrayList<>();
        List<B> left = new ArrayList<>(blocks);
        while (!left.isEmpty()) {
            List<B> vein = new ArrayList<>();
            vein.add(left.removeLast());
            for (int i = 0; i < vein.size(); i++) {
                B from = vein.get(i);
                for (int j = left.size() - 1; j >= 0; j--) if (touch(from, left.get(j))) vein.add(left.remove(j));
            }
            veins.add(vein);
        }
        ToDoubleFunction<List<B>> price = vein -> (vein.stream().mapToDouble(distance).min().orElseThrow() + SETTING_OFF) / vein.size();
        double cheapest = veins.stream().mapToDouble(price).min().orElse(0);
        return veins.stream().filter(vein -> price.applyAsDouble(vein) <= cheapest * NEARLY).sorted(Comparator.comparingDouble(price)).flatMap(List::stream).limit(32).toList();
    }

    private static boolean touch(At a, At b) { return Math.max(Math.max(Math.abs(a.x() - b.x()), Math.abs(a.y() - b.y())), Math.abs(a.z() - b.z())) <= TOUCH; }
}
