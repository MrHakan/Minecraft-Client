package me.mrhakan.agalarhack.ui.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.mrhakan.agalarhack.ui.Box;

/**
 * Who is where on the HUD, so that nothing of the client's covers what the game or a theme has there, or each other.
 *
 * <p>Whatever would lie on something goes to the nearest place that is free, and a list becomes as short as the room there is.
 * Only the places of the last frame are remembered, so everything is back as soon as nothing is in its way any more.
 *
 * <p>All of it in the HUD's own units, see {@link me.mrhakan.agalarhack.services.HudScale}, and free of Minecraft for the tests.
 */
public final class HudRoom {
    /** Those with the older right to their place first. A notice is there to be read now, and gone in a few seconds. */
    private static final List<String> ORDER = List.of("branding", "notifications", "modules", "map", "info", "target", "radar", "keystrokes");
    /** Between two things, and between them and the edge of the screen. */
    static final int GAP = 3, EDGE = 2;

    private List<Box> game = List.of();
    private Map<String, Box> places = new HashMap<>(), before = Map.of();
    private int width, height;

    /** A new frame. @param game what is on the screen that is not the client's */
    public void begin(List<Box> game, int width, int height) {
        this.game = game;
        this.width = width;
        this.height = height;
        before = places;
        places = new HashMap<>();
    }

    /** Where something was drawn last, or null when there was nothing to draw or no room for it. */
    public Box last(String id) { return places.containsKey(id) ? places.get(id) : before.get(id); }

    /** Something that lies where it lies. The others go round it. */
    public Box put(String id, Box at) {
        places.put(id, at);
        return at;
    }

    /** Whether something can stay where it is because none of its pieces is in the way, though the rectangle round all of them may be. */
    public boolean clear(String id, List<Box> pieces) {
        List<Box> taken = taken(id);
        return pieces.stream().allMatch(piece -> free(piece, taken));
    }

    /** The place nearest to the usual one, on the same side of the screen, or null when there is none. */
    public Box nearest(String id, Box usual) {
        List<Box> taken = taken(id);
        if (free(usual, taken)) return put(id, usual);
        List<Integer> columns = new ArrayList<>(List.of(usual.x()));
        for (Box other : taken) {
            columns.add(other.x() - GAP - usual.width());
            columns.add(other.right() + GAP);
        }
        Box best = null;
        int least = Integer.MAX_VALUE;
        for (int x : columns) {
            boolean across = x + usual.width() / 2 < width / 2 != usual.x() + usual.width() / 2 < width / 2;
            if (x != usual.x() && (across || x < EDGE || x + usual.width() > width - EDGE)) continue;
            for (int[] stretch : stretches(x, usual.width(), taken)) {
                if (stretch[1] - stretch[0] < usual.height()) continue;
                int y = Math.clamp(usual.y(), stretch[0], stretch[1] - usual.height());
                // Sideways is worth half as much again: that way lies the middle of the screen.
                int away = 3 * Math.abs(x - usual.x()) + 2 * Math.abs(y - usual.y());
                if (away >= least) continue;
                least = away;
                best = new Box(x, y, usual.width(), usual.height());
            }
        }
        return put(id, best);
    }

    /**
     * A list, which stays in its column and loses rows where there is not room for all of them: in the first free stretch it fits
     * into, seen from the edge that holds it, or else in the longest. Null when not even one row fits.
     *
     * @param head how high it is without any rows @param below whether the lower edge of the screen holds it
     */
    public Box column(String id, Box usual, int head, int row, boolean below) {
        List<Box> taken = taken(id);
        if (free(usual, taken)) return put(id, usual);
        List<int[]> stretches = stretches(usual.x(), usual.width(), taken);
        if (below) Collections.reverse(stretches);
        int[] best = { 0, 0 };
        for (int[] stretch : stretches) {
            if (stretch[1] - stretch[0] > best[1] - best[0]) best = stretch;
            if (best[1] - best[0] >= usual.height()) break;
        }
        int rows = (Math.min(usual.height(), best[1] - best[0]) - head) / row, high = head + rows * row;
        if (rows < 1) return put(id, null);
        return put(id, new Box(usual.x(), Math.clamp(below ? usual.bottom() - high : usual.y(), best[0], best[1] - high), usual.width(), high));
    }

    /** What something has to keep clear of: the game, and whatever of the client's comes before it. */
    private List<Box> taken(String id) {
        List<Box> taken = new ArrayList<>(game);
        for (String other : ORDER) {
            if (other.equals(id)) break;
            Box at = last(other);
            if (at != null) taken.add(at);
        }
        return taken;
    }

    private static boolean free(Box at, List<Box> taken) {
        for (Box other : taken) if (HudGeometry.overlaps(at.x(), at.y(), at.width(), at.height(), other.x() - GAP, other.y() - GAP, other.width() + 2 * GAP, other.height() + 2 * GAP)) return false;
        return true;
    }

    /** The free stretches of a column from top to bottom, each as where it begins and where it ends. */
    private List<int[]> stretches(int x, int wide, List<Box> taken) {
        List<int[]> free = new ArrayList<>();
        int from = EDGE;
        for (Box other : taken.stream().sorted(Comparator.comparingInt(Box::y)).toList()) {
            if (other.x() - GAP >= x + wide || other.right() + GAP <= x) continue;
            if (other.y() - GAP > from) free.add(new int[] { from, Math.min(other.y() - GAP, height - EDGE) });
            from = Math.max(from, other.bottom() + GAP);
        }
        if (from < height - EDGE) free.add(new int[] { from, height - EDGE });
        return free;
    }
}
