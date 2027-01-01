package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import me.mrhakan.agalarhack.services.nav.Route.Move;

import static me.mrhakan.agalarhack.services.nav.Terrain.*;

/**
 * Finds the quickest way from one cell to a goal: A* over the moves a player can make, each priced
 * in the ticks it takes.
 *
 * <p>A search is advanced a slice at a time so that it never holds up a frame; the caller decides how
 * long a slice is. It reads the world through {@link Terrain} only.
 *
 * <p>The world ends where it stops being loaded. A search that runs into that edge does not go on
 * filling in everything behind it: the first time the most promising cell left borders on the
 * unknown, that cell is the way out, and the route ends there to be carried on once more has loaded.
 */
public final class RouteSearch {
    /**
     * What the player may do to get there.
     *
     * @param blocks  how many blocks may be placed; 0 for none
     * @param maxDrop furthest fall onto solid ground, in blocks
     * @param breath  how long the head may be under water at a stretch, in ticks
     * @param harm    what falls and hot floors do to whoever is going, and how much of that there is to spare
     * @param afloat  whether water holds the player up, as it does with Jesus on. They keep to the top of it then, and do not swim
     * @param run     ticks that a block of level ground takes, however fast that is
     * @param step    the highest rise that is walked up without a jump, in sixteenths of a block. More than a block of it takes them up walls, as Step does
     */
    public record Rules(boolean dig, int blocks, int maxDrop, boolean leap, int breath, Harm harm, boolean afloat, int step, double run) {
        /** A third of what there is: as much again to come back the same way, and the rest for whatever holds one up. */
        static final int BREATH = 110;
        public Rules(boolean dig, int blocks, int maxDrop, boolean leap) { this(dig, blocks, maxDrop, leap, BREATH, Harm.BARE, false, STEP, Costs.SPRINT); }
        Rules holding(int breath) { return new Rules(dig, blocks, maxDrop, leap, breath, harm, afloat, step, run); }
        Rules running(double run) { return new Rules(dig, blocks, maxDrop, leap, breath, harm, afloat, step, run); }
        Rules with(Harm harm) { return new Rules(dig, blocks, maxDrop, leap, breath, harm, afloat, step, run); }
        Rules carried(boolean afloat, int step) { return new Rules(dig, blocks, maxDrop, leap, breath, harm, afloat, Math.clamp(step, STEP, HIGHEST_STEP), run); }
        public static final Rules WALK_ONLY = new Rules(false, 0, 3, false);
    }

    public enum Status {
        RUNNING,
        /** All the way to the goal. */
        FOUND,
        /** As far as can be seen, or as far as was worth working out. */
        PARTIAL,
        /** Everywhere that can be reached was tried and the goal was not there. */
        UNREACHABLE
    }

    private static final int MAX_EXPANDED = 160_000;
    /**
     * How much more a tick still to come counts than one already spent. At 1 the route is the very best
     * one and the search fills everything around it. Measured over hills, 1.4 costs 1 to 2% in route
     * length for 256 blocks, 10% in the worst case, and looks at a seventh of the cells; see docs/PATHFINDING_PLAN.md.
     */
    private static final double GREED = 1.4;
    /** The same for whoever has the time, because the way before it is still being walked: 0.2 to 0.8% longer than the best, for three times the cells. */
    private static final double PATIENT = 1.2;
    /**
     * So many ticks have to be saved to look at a cell once more. A search as greedy as this one finds most cells a little cheaper later on. Following every tenth of a tick up
     * took three times the cells in a dead end, up to the most there may be, and found nothing better.
     */
    private static final double AGAIN = 2;
    /** A route shorter than this, squared, is not worth starting on when it does not reach the goal. */
    private static final int WORTHWHILE = 25;
    /** How much a detour may cost against the ground it gains, tried in this order for a partial route. */
    private static final double[] PATIENCE = { 0.6, 0.3, 0.1, 0.02 };
    private static final int HALF = FULL / 2;
    /** Highest rise walked up without a jump, and with one: 0.6 and 1.25 blocks. */
    private static final int STEP = 9, JUMP = 20;
    /** As high as anything lets one walk up. */
    private static final int HIGHEST_STEP = 4 * FULL;
    private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    private static final int[][] CORNERS = { { 1, 1 }, { 1, -1 }, { -1, 1 }, { -1, -1 } };
    private static final int NONE = -1;
    private static final Move[] MOVES = Move.values();

    private final Terrain terrain;
    private final Goal goal;
    private final Rules rules;
    private final Lessons lessons;
    private double greed = GREED;
    private Status status = Status.RUNNING;
    private Route route;
    private int expanded;

    // Nodes, in parallel arrays: a search makes tens of thousands and an object each would be most of its time.
    private int count;
    private int[] nx = new int[4096], ny = new int[4096], nz = new int[4096], parent = new int[4096], slot = new int[4096];
    private byte[] move = new byte[4096], rise = new byte[4096];
    private short[] placed = new short[4096];
    private double[] spent = new double[4096], left = new double[4096];
    /** What it costs to be in a cell, whatever move leads there. It takes some looking about, so it is worked out once. */
    private double[] extra = new double[4096];
    /** How much the way there hurts altogether. Each fall by itself may be nothing much, and four of them the end. */
    private float[] hurt = new float[4096];
    /** Ticks since the last breath. */
    private float[] held = new float[4096];
    private int[] table = new int[16384];
    private int[] heap = new int[4096];
    /** The scores of what is in the heap, in the same order. Looked up by way of the node, each comparison is two misses of the cache. */
    private double[] scores = new double[4096];
    private int heaped;

    private final int[] best = new int[PATIENCE.length];
    private final double[] bestScore = new double[PATIENCE.length];

    // The node being expanded, and whether its floor burns whoever does not tread carefully.
    private int from;
    private boolean edge, hot;

    /** @param startRise how far above the bottom of its cell the player stands, in sixteenths */
    public RouteSearch(Terrain terrain, Goal goal, Rules rules, int x, int y, int z, int startRise) { this(terrain, goal, rules, x, y, z, startRise, null); }

    /** @param lessons what earlier stretches of the same journey found out, and where this one leaves what it does; null for a search that stands alone */
    RouteSearch(Terrain terrain, Goal goal, Rules rules, int x, int y, int z, int startRise, Lessons lessons) {
        this.lessons = lessons;
        this.terrain = terrain;
        this.goal = goal;
        this.rules = rules;
        Arrays.fill(table, NONE);
        Arrays.fill(bestScore, Double.POSITIVE_INFINITY);
        from = NONE;
        offer(Move.START, x, y, z, startRise, 0, 0);
    }

    /** For whoever sets out under water: for how many ticks what air is left lasts until the first breath. Before the search begins. */
    void airFor(double ticks) { if (rules.breath() != Integer.MAX_VALUE) held[0] = (float) (rules.breath() - ticks); }

    /** Where whoever goes would rather go, with nothing to choose between two ways. Before the search begins. */
    RouteSearch feeling(Whim whim) { this.whim = whim; return this; }
    private Whim whim = Whim.NONE;

    /** Looks for a better way, which takes longer. Before the search begins. */
    void takeTime() { greed = PATIENT; }

    /** No more time after all: goes on from what there is as greedily as usual. */
    void hurry() {
        if (greed == GREED) return;
        greed = GREED;
        for (int at = 0; at < heaped; at++) scores[at] = score(heap[at]);
        for (int at = heaped / 2 - 1; at >= 0; at--) sink(at);
    }

    public Status status() { return status; }
    /** The route once there is one, or null. */
    public Route route() { return route; }
    public int expanded() { return expanded; }

    /** Works for about this long. */
    public Status advance(long nanos) {
        long until = System.nanoTime() + nanos;
        do {
            for (int i = 0; i < 64 && status == Status.RUNNING; i++) step();
        } while (status == Status.RUNNING && System.nanoTime() - until < 0);
        return status;
    }

    /** Works until there is an answer. For tests and for places that can wait. */
    public Status finish() {
        while (status == Status.RUNNING) step();
        return status;
    }

    private void step() {
        if (heaped == 0) { end(edge ? partial() : NONE, edge ? Status.PARTIAL : Status.UNREACHABLE); return; }
        int node = pop();
        if (goal.reached(nx[node], ny[node], nz[node])) { end(node, Status.FOUND); return; }
        if (++expanded > MAX_EXPANDED && lessons != null && lessons.recall()) { again(); return; }
        if (expanded > MAX_EXPANDED) { enqueue(node); end(lessons == null ? partial() : onward(), Status.PARTIAL); return; }
        from = node;
        boolean atEdge = expand(nx[node], ny[node], nz[node], rise[node]);
        edge |= atEdge;
        if (atEdge && far(node)) end(node, Status.PARTIAL);
    }

    /** From the beginning, because there is more known now than there was. */
    private void again() {
        double breath = held[0];
        int x = nx[0], y = ny[0], z = nz[0], h = rise[0];
        count = heaped = expanded = 0;
        edge = false;
        from = NONE;
        Arrays.fill(table, NONE);
        Arrays.fill(bestScore, Double.POSITIVE_INFINITY);
        offer(Move.START, x, y, z, h, 0, 0);
        held[0] = (float) breath;
    }

    private void end(int node, Status result) {
        if (node == NONE) { status = Status.UNREACHABLE; return; }
        List<Route.Step> steps = new ArrayList<>();
        for (int at = node; at != NONE; at = parent[at]) {
            steps.add(new Route.Step(MOVES[move[at]], nx[at], ny[at], nz[at], rise[at],
                    parent[at] == NONE ? 0 : spent[at] - spent[parent[at]] - whim.toll(nx[at], nz[at])));
        }
        Collections.reverse(steps);
        route = new Route(Straight.of(terrain, steps, rules.run()), result == Status.FOUND, spent[node]);
        if (lessons != null && result == Status.PARTIAL) teach(lessons, node, left[node]);
        // All of the way is known. Something may come in between, and from halfway out of a dead end it would have to be found out about all over again. A search in a hurry may
        // find a way that is longer than it has to be by as much as its greed, and that much is no lesson.
        if (lessons != null && result == Status.FOUND) teach(lessons.kept(), node, spent[node] / greed - spent[node]);
        status = result;
    }

    /** The best place to have got to without reaching the goal, or {@link #NONE}. */
    private int partial() {
        for (int i = 0; i < PATIENCE.length; i++) if (far(best[i])) return best[i];
        return NONE;
    }

    /**
     * The best place to have got to, of those from where it goes on to what has not been looked at. Anywhere else the way on is
     * known already, and leads back to one of these: the far end of a dead end is near the goal and still nowhere to go.
     */
    private int onward() {
        for (double patience : PATIENCE) {
            int chosen = NONE;
            double least = Double.POSITIVE_INFINITY;
            for (int i = 0; i < heaped; i++) {
                double score = left[heap[i]] + patience * spent[heap[i]];
                if (score < least) { least = score; chosen = heap[i]; }
            }
            if (chosen != NONE && far(chosen)) return chosen;
        }
        return partial();
    }

    /** From everywhere that was looked at the way on is by where this stretch ends, so it is at least as far as from there and the way to it. */
    private void teach(Lessons lessons, int end, double more) {
        double all = spent[end] + more;
        for (int node = 0; node < count; node++) {
            if (slot[node] != NONE || node == end || all - spent[node] < left[node] + Lessons.WORTH) continue;
            lessons.learn(nx[node], ny[node], nz[node], all - spent[node]);
        }
    }

    private boolean far(int node) {
        long dx = nx[node] - nx[0], dy = ny[node] - ny[0], dz = nz[node] - nz[0];
        return dx * dx + dy * dy + dz * dz >= WORTHWHILE;
    }

    // ---------------------------------------------------------------- what can be done from a cell

    /** Offers every move out of a cell. Returns whether the cell borders on what is not loaded. */
    private boolean expand(int x, int y, int z, int h) {
        int here = terrain.at(x, y, z), above = terrain.at(x, y + 1, z);
        boolean water = (here & WATER) != 0, climb = !water && (here & CLIMB) != 0;
        // At the surface of water the feet float about half a block up, which is what a bank is climbed from.
        if (water) h = (above & WATER) != 0 ? 0 : HALF;
        boolean loose = water || climb;
        hot = !loose && h == 0 && searing(terrain.at(x, y - 1, z)) && !rules.harm().fireproof();
        double headroom = clear(x, y + 2, z);
        boolean unloaded = false;
        for (int[] side : SIDES) {
            int tx = x + side[0], tz = z + side[1];
            if ((terrain.at(tx, y, tz) & UNKNOWN) != 0) { unloaded = true; continue; }
            straight(x, y, z, h, here, above, tx, tz, side, loose, water, headroom);
        }
        if ((here & (SHUT_X | SHUT_Z)) == 0) {
            for (int[] corner : CORNERS) diagonal(x, y, z, h, corner[0], corner[1], headroom);
        }
        if (water) {
            // Up is only a way to go with room for the head there: under a lintel or a sheet of ice there is none.
            if ((above & WATER) != 0) offer(Move.SWIM, x, y + 1, z, 0, Costs.SWIM_UP + headroom + ((terrain.at(x, y + 2, z) & WATER) != 0 ? Costs.UNDERWATER : 0), 0);
            else if ((above & CLIMB) != 0) offer(Move.CLIMB, x, y + 1, z, 0, Costs.CLIMB_UP + headroom, 0);
            if ((terrain.at(x, y - 1, z) & WATER) != 0) offer(Move.SWIM, x, y - 1, z, 0, Costs.SWIM_DOWN + Costs.UNDERWATER, 0);
        } else if (climb) {
            if ((above & CLIMB) != 0) offer(Move.CLIMB, x, y + 1, z, 0, Costs.CLIMB_UP + clear(x, y + 2, z), 0);
            int below = terrain.at(x, y - 1, z);
            if ((below & (CLIMB | WATER)) != 0) offer(Move.CLIMB, x, y - 1, z, 0, Costs.CLIMB_DOWN, 0);
        } else if (h == 0) {
            pillar(x, y, z, here, headroom);
            digDown(x, y, z);
        }
        return unloaded;
    }

    private void straight(int x, int y, int z, int h, int here, int above, int tx, int tz, int[] side,
            boolean loose, boolean water, double headroom) {
        int axis = side[0] != 0 ? SHUT_X : SHUT_Z;
        int feet = terrain.at(tx, y, tz), head = terrain.at(tx, y + 1, tz);
        double doors = door(here, axis) + door(feet, axis) + door(above, axis) + door(head, axis);
        // Upper and lower half are one door, and opening either opens both.
        if (doors > Costs.DOOR) doors = doors == Costs.INFINITE ? doors : Costs.DOOR;
        if (doors != Costs.INFINITE) {
            int stand = stand(tx, y, tz);
            if (stand != NONE) {
                double open = clear(tx, y + 1, tz) + (stand > 3 ? clear(tx, y + 2, tz) : 0);
                if (water && open > 0) open = open * Costs.AFLOAT + Costs.STOP_SWIMMING;
                int up = stand - h;
                if (loose || up <= STEP) offer(water || (feet & WATER) != 0 ? Move.SWIM : Move.WALK, tx, y, tz, stand, pace(tx, y, tz, feet) + plunge(tx, y, tz) + upstream(x, y, z, tx, tz) + open + doors, 0);
                else if (up <= JUMP) offer(Move.JUMP, tx, y, tz, stand, pace(tx, y, tz, feet) + jump(up) + open + headroom + doors, 0);
            } else if (h == 0 && !loose && open(feet) && searing(terrain.at(tx, y - 1, tz))) {
                // Crouching, magma does nothing. It takes four times as long, so there has to be a reason to.
                offer(Move.WALK, tx, y, tz, 0, pace(tx, y, tz, feet) + (rules.harm().fireproof() ? 0 : Costs.SNEAK + Costs.ON_COALS) + clear(tx, y + 1, tz) + doors, 0);
            } else if (!open(feet) && floor(terrain.at(tx, y - 1, tz))) {
                offer(Move.WALK, tx, y, tz, 0, pace(tx, y, tz, 0) + clear(tx, y, tz) + clear(tx, y + 1, tz) + doors, 0);
            }
        }

        // Up one, off the floor or out of the water.
        if (!water || (above & WATER) == 0) up(tx, y + 1, tz, h, headroom);
        if (!loose && headroom == 0 && rules.step() > FULL) stepUp(x, y, z, h, tx, tz);

        if (doors == Costs.INFINITE || !(open(feet) || (feet & (KEEP | UNSAFE)) == 0)) return;
        double through = clear(tx, y, tz) + clear(tx, y + 1, tz);
        if (through == Costs.INFINITE) return;
        int under = terrain.at(tx, y - 1, tz);
        // Whoever crouches does not get over an edge.
        if (!hot && (open(under) || (under & (KEEP | UNSAFE)) == 0)) drop(x, y, z, h, tx, tz, side, through + doors);
        if (loose || h != 0 || top(under) != 0 || (under & REPLACEABLE) == 0) return;
        if (placed[from] < rules.blocks()) {
            double risk = (under & LAVA) != 0 || !harmless(tx, y - 1, tz) ? Costs.OVER_DEATH / 2 : 0;
            offer(Move.BRIDGE, tx, y, tz, 0, Costs.BRIDGE + risk + through, 1);
            ledge(y, tx, tz, through);
        }
        if (rules.leap() && !hot && headroom == 0 && through == 0 && doors == 0 && (under & WATER) == 0) leap(x, y, z, side);
    }

    /** How far down a ledge goes. One more, and the arm does not get there from over the edge. */
    private static final int LEDGE = 2;

    /** Down a wall that is too high to drop from, onto a block put against it on the way. */
    private void ledge(int y, int tx, int tz, double through) {
        if (rules.maxDrop() < LEDGE || harmless(tx, y - 1, tz)) return;
        for (int down = 1; down <= LEDGE + 1; down++) if (!clean(terrain.at(tx, y - down, tz))) return;
        int at = y - LEDGE - 1;
        if ((terrain.at(tx, at, tz) & REPLACEABLE) == 0) return;
        for (int[] side : SIDES) if ((terrain.at(tx + side[0], at, tz + side[1]) & (TOP | OBSTACLE | UNSAFE)) == FULL) {
            offer(Move.LEDGE, tx, at + 1, tz, 0, Costs.LEDGE + Costs.fall(LEDGE) + through, 1);
            return;
        }
    }

    private void up(int tx, int ty, int tz, int h, double headroom) {
        if (headroom == Costs.INFINITE) return;
        int stand = stand(tx, ty, tz);
        double open;
        if (stand != NONE) {
            if ((terrain.at(tx, ty, tz) & WATER) != 0) return;
            open = 0;
        } else if (floor(terrain.at(tx, ty - 1, tz)) && !open(terrain.at(tx, ty, tz))) {
            stand = 0;
            open = clear(tx, ty, tz);
        } else return;
        if (FULL + stand - h > JUMP) return;
        open += clear(tx, ty + 1, tz) + (stand > 3 ? clear(tx, ty + 2, tz) : 0);
        offer(Move.JUMP, tx, ty, tz, stand, pace(tx, ty, tz, 0) + jump(FULL + stand - h) + open + headroom, 0);
    }

    /** What going up so many sixteenths costs besides the way. */
    private double jump(int up) { return up <= rules.step() ? 0 : Costs.JUMP; }

    /** Straight up the side of something higher than a jump, for whoever can. Nothing is dug for it, and there has to be room for them over where they stand. */
    private void stepUp(int x, int y, int z, int h, int tx, int tz) {
        for (int up = 2; up * FULL - h <= rules.step(); up++) {
            if (!Terrain.open(terrain.at(x, y + up + 1, z))) return;
            int stand = stand(tx, y + up, tz);
            if (stand == NONE || (terrain.at(tx, y + up, tz) & (WATER | CLIMB)) != 0 || up * FULL + stand - h > rules.step()) continue;
            if (!Terrain.open(terrain.at(tx, y + up + 1, tz)) || stand > 3 && !Terrain.open(terrain.at(tx, y + up + 2, tz))) continue;
            offer(Move.JUMP, tx, y + up, tz, stand, pace(tx, y + up, tz, 0) + Costs.JUMP / 2, 0);
            return;
        }
    }

    /** Over the edge: the first cell down may have to be dug, everything under that has to be open already. */
    private void drop(int x, int y, int z, int h, int tx, int tz, int[] side, double through) {
        double dig = clear(tx, y - 1, tz);
        if (dig == Costs.INFINITE) return;
        int stand = dig > 0 ? floor(terrain.at(tx, y - 2, tz)) ? 0 : NONE : stand(tx, y - 1, tz);
        if (stand != NONE) {
            offer(Move.DROP, tx, y - 1, tz, stand, pace(tx, y - 1, tz, terrain.at(tx, y - 1, tz) & WATER) + plunge(tx, y - 1, tz) + (through + dig == 0 ? Costs.down(1) : Costs.fall(1)) + through + dig, 0);
            return;
        }
        if (dig == 0) fall(Move.DROP, x, y, z, h, tx, tz, y - 2, Costs.WALK + through);
    }

    /** Down an open shaft from {@code ty} to whatever is at the bottom, if that can be survived. */
    private void fall(Move how, int x, int y, int z, int h, int tx, int tz, int ty, double cost) {
        for (int fallen = y - ty; fallen < 64; fallen++, ty--) {
            int cell = terrain.at(tx, ty, tz);
            int stand = stand(tx, ty, tz);
            if (stand != NONE) {
                double far = fallen + (h - stand) / (double) FULL, harm = 0, price = 0;
                if ((cell & WATER) == 0) {
                    int landing = stand > 0 || (cell & CLIMB) != 0 ? cell : terrain.at(tx, ty - 1, tz);
                    // How far is up to the player as long as it is onto something hard. Hay is there to be jumped on.
                    if (cushion(landing) == 0 && (int) (far + 1e-6) > rules.maxDrop()) return;
                    harm = rules.harm().fall(far, landing);
                    price = price(harm) + (cushion(landing) == BOUNCY ? Costs.BOUNCE : 0);
                }
                // Two blocks are run off like one. From higher up one goes to the edge and looks.
                boolean runs = how == Move.DROP && cost == Costs.WALK && fallen <= 2 && price == 0 && (cell & (WATER | CLIMB)) == 0;
                offer(how, tx, ty, tz, stand, runs ? pace(tx, ty, tz, cell) + Costs.down(fallen) : cost + Costs.fall(fallen) + 2 + price + plunge(tx, ty, tz), 0, harm);
                return;
            }
            if (!open(cell)) return;
        }
    }

    /**
     * Whether to miss one's footing here would be no more than a nuisance. Not whether one would live: a way along the top
     * of a wall is a bad one long before it is a deadly one, and leads to places there is no way down from.
     */
    private boolean harmless(int x, int y, int z) {
        for (int fallen = 1; fallen < 64; fallen++, y--) {
            int cell = terrain.at(x, y, z);
            if ((cell & WATER) != 0) return true;
            if (stand(x, y, z) != NONE) return fallen <= rules.maxDrop() || cushion(terrain.at(x, y - 1, z)) != 0 && rules.harm().fall(fallen + Harm.HOP, terrain.at(x, y - 1, z)) == 0;
            if (!open(cell)) return false;
        }
        return false;
    }

    /** Across a gap of one to three blocks: onto ground level with this, one higher where the gap is short, or up to two lower. */
    private void leap(int x, int y, int z, int[] side) {
        // The longest ones need a run, and there is none with a wall in the back.
        int longest = open(terrain.at(x - side[0], y, z - side[1])) && open(terrain.at(x - side[0], y + 1, z - side[1])) ? 4 : 3;
        for (int far = 2; far <= longest; far++) {
            int tx = x + side[0] * far, tz = z + side[1] * far, over = far - 1;
            int ox = x + side[0] * over, oz = z + side[1] * over;
            // The whole arc has to be open, a block higher than walking would need.
            for (int up = 0; up <= 2; up++) if (!clean(terrain.at(ox, y + up, oz))) return;
            if (!clean(terrain.at(tx, y + 1, tz)) || !clean(terrain.at(tx, y + 2, tz))) return;
            boolean deadly = false;
            for (int gap = 1; gap < far && !deadly; gap++) deadly = !harmless(x + side[0] * gap, y - 1, z + side[1] * gap);
            double risk = deadly ? Costs.OVER_DEATH : 0;
            if (stand(tx, y + 1, tz) == 0 && (terrain.at(tx, y + 1, tz) & (WATER | CLIMB)) == 0) {
                // Up as well, which takes the speed of a run, and room for the head at the top of it.
                if (far <= 3 && longest == 4 && clean(terrain.at(x, y + 3, z)) && clean(terrain.at(ox, y + 3, oz)) && clean(terrain.at(tx, y + 3, tz)))
                    offer(Move.LEAP, tx, y + 1, tz, 0, Costs.SPRINT * far + Costs.LEAP + Costs.LEAP_UP + risk, 0);
                return;
            }
            for (int down = 0; down <= 2; down++) {
                int cell = terrain.at(tx, y - down, tz);
                if (!clean(cell)) break;
                if (stand(tx, y - down, tz) != 0 || (cell & CLIMB) != 0) continue;
                int landing = terrain.at(tx, y - down - 1, tz);
                double harm = rules.harm().fall(down + Harm.HOP, landing);
                if (down > rules.maxDrop()) break;
                offer(Move.LEAP, tx, y - down, tz, 0, Costs.SPRINT * far + Costs.LEAP + (down > 1 ? Costs.LEAP_DOWN : 0) + risk + price(harm), 0, harm);
                // One down is as good as across. Two down may be the bottom of what is to be got across, with no way out again.
                if (down <= 1) return;
                break;
            }
        }
    }

    private static boolean clean(int cell) { return open(cell) && (cell & (SHUT_X | SHUT_Z | WATER)) == 0; }

    private void diagonal(int x, int y, int z, int h, int dx, int dz, double headroom) {
        int tx = x + dx, tz = z + dz;
        // Both corners passed on the way have to leave room for the shoulders.
        if (!clean2(tx, y + 1, z) || !clean2(x, y + 1, tz)) return;
        boolean low = clean2(tx, y, z) && clean2(x, y, tz);
        // Going across the corner, a foot comes down in both of them.
        double corners = low ? terrain.caution(tx, y, z) + terrain.caution(x, y, tz) : 0;
        int head = terrain.at(tx, y + 1, tz);
        if (!open(head) || (head & (SHUT_X | SHUT_Z)) != 0) return;
        int feet = terrain.at(tx, y, tz);
        if ((feet & (SHUT_X | SHUT_Z)) != 0) return;
        if (low) {
            int stand = stand(tx, y, tz);
            if (stand != NONE) {
                if (stand > 3 && !open(terrain.at(tx, y + 2, tz))) return;
                if (stand - h <= STEP) offer((feet & WATER) != 0 ? Move.SWIM : Move.WALK, tx, y, tz, stand, pace(tx, y, tz, feet) * Costs.DIAGONAL + plunge(tx, y, tz) + upstream(x, y, z, tx, tz) + corners, 0);
                return;
            }
            if (open(feet)) {
                int lower = hot ? NONE : stand(tx, y - 1, tz);
                if (lower != NONE) offer(Move.DROP, tx, y - 1, tz, lower, pace(tx, y - 1, tz, terrain.at(tx, y - 1, tz) & WATER) * Costs.DIAGONAL + plunge(tx, y - 1, tz) + Costs.fall(1) + corners, 0);
                return;
            }
        }
        int upper = stand(tx, y + 1, tz);
        if (upper == NONE || (terrain.at(tx, y + 1, tz) & WATER) != 0 || FULL + upper - h > JUMP || headroom != 0) return;
        if (!open(terrain.at(tx, y + 2, tz)) || !clean2(tx, y + 2, z) || !clean2(x, y + 2, tz)) return;
        if (upper > 3 && !open(terrain.at(tx, y + 3, tz))) return;
        offer(Move.JUMP, tx, y + 1, tz, upper, pace(tx, y + 1, tz, 0) * Costs.DIAGONAL + jump(FULL + upper - h), 0);
    }

    /** Open to squeeze past, and not something that hurts to brush against. */
    private boolean clean2(int x, int y, int z) {
        int cell = terrain.at(x, y, z);
        return open(cell) && (cell & (SHUT_X | SHUT_Z)) == 0;
    }

    private void pillar(int x, int y, int z, int here, double headroom) {
        if (placed[from] >= rules.blocks() || (here & REPLACEABLE) == 0) return;
        offer(Move.PILLAR, x, y + 1, z, 0, Costs.PILLAR + headroom, 1);
    }

    private void digDown(int x, int y, int z) {
        int under = terrain.at(x, y - 1, z);
        if (open(under)) return;
        double dig = clear(x, y - 1, z);
        if (dig == Costs.INFINITE) return;
        if (floor(terrain.at(x, y - 2, z))) offer(Move.DIG_DOWN, x, y - 1, z, 0, dig + Costs.fall(1) + 2, 0);
        else fall(Move.DIG_DOWN, x, y, z, 0, x, z, y - 2, dig);
    }

    // ---------------------------------------------------------------- what a cell is like

    /** How high above the bottom of this cell the feet would rest, or {@link #NONE} when they would not. */
    private int stand(int x, int y, int z) { return stand(terrain, x, y, z); }

    static int stand(Terrain terrain, int x, int y, int z) {
        int cell = terrain.at(x, y, z);
        if ((cell & (OBSTACLE | UNSAFE)) != 0 || top(cell) >= FULL) return NONE;
        if ((cell & (WATER | CLIMB)) != 0) return 0;
        if (top(cell) > 0) return (cell & HOT) != 0 ? NONE : top(cell);
        return floor(terrain.at(x, y - 1, z)) ? 0 : NONE;
    }

    /** Ticks to make a cell something a body fits in: nothing when it is, infinite when it never will be. */
    private double clear(int x, int y, int z) {
        int cell = terrain.at(x, y, z);
        if (open(cell)) return 0;
        if (!rules.dig() || (cell & (KEEP | UNSAFE)) != 0) return Costs.INFINITE;
        if (holdsBack(terrain, x, y, z, LAVA | WATER)) return Costs.INFINITE;
        // On a lake it leaves no more than a hole in the ice. In a tunnel it puts the tunnel under water.
        if ((cell & MELTS) != 0 && top(terrain.at(x, y - 1, z)) > 0) return Costs.INFINITE;
        int above = terrain.at(x, y + 1, z);
        double cost = terrain.digTicks(x, y, z);
        // What hangs there comes down point first.
        if ((above & FALLS) != 0 && (above & HOT) != 0) return Costs.INFINITE;
        // Gravel and sand come down into the hole, one after another.
        for (int up = 1; up <= 12 && (above & FALLS) != 0; above = terrain.at(x, y + ++up, z)) cost += terrain.digTicks(x, y + up, z) + 4;
        return cost;
    }

    /** Whether a liquid would come in if this block were taken away: from beside it, from above, or after the gravel and sand above has come down. */
    static boolean holdsBack(Terrain terrain, int x, int y, int z, int liquids) {
        int around = terrain.at(x + 1, y, z) | terrain.at(x - 1, y, z) | terrain.at(x, y, z + 1) | terrain.at(x, y, z - 1);
        int above = terrain.at(x, y + 1, z);
        for (int up = 1; up <= 12 && (above & FALLS) != 0; ) {
            // Once that has come down, what is beside where it was comes in overhead.
            around |= terrain.at(x + 1, y + up, z) | terrain.at(x - 1, y + up, z) | terrain.at(x, y + up, z + 1) | terrain.at(x, y + up, z - 1);
            above = terrain.at(x, y + ++up, z);
        }
        return ((around | above) & liquids) != 0;
    }

    private double door(int cell, int axis) {
        if ((cell & axis) == 0) return 0;
        return (cell & OPENS) != 0 ? Costs.DOOR : Costs.INFINITE;
    }

    /** Ticks to cross one block of this floor, and what it costs to be there. */
    private double pace(int x, int y, int z, int cell) {
        double ticks;
        if ((cell & WATER) != 0) {
            boolean deep = (terrain.at(x, y - 1, z) & WATER) != 0;
            boolean under = (terrain.at(x, y + 1, z) & WATER) != 0;
            ticks = rules.afloat() && !under ? Costs.ON_WATER : (deep ? Costs.SWIM_DEEP : Costs.SWIM) + (under ? Costs.UNDERWATER : 0);
        } else {
            ticks = rules.run() * (((cell | terrain.at(x, y - 1, z)) & SLOW) != 0 ? 2.5 : 1);
        }
        int around = terrain.at(x + 1, y, z) | terrain.at(x - 1, y, z) | terrain.at(x, y, z + 1) | terrain.at(x, y, z - 1)
                | terrain.at(x + 1, y - 1, z) | terrain.at(x - 1, y - 1, z) | terrain.at(x, y - 1, z + 1) | terrain.at(x, y - 1, z - 1);
        if ((around & LAVA) != 0) ticks += Costs.NEAR_LAVA;
        return ticks;
    }

    /** What it takes to get going in the water that somebody comes into with dry feet. Where they can wade they do, and lose nothing. */
    private double plunge(int x, int y, int z) {
        if ((terrain.at(x, y, z) & WATER) == 0 || (terrain.at(x, y - 1, z) & WATER) == 0 || rules.afloat() || (terrain.at(nx[from], ny[from], nz[from]) & WATER) != 0) return 0;
        return Costs.PLUNGE;
    }

    /** Ticks lost to water running the other way, half of them in the cell left and half in the one swum to. */
    private double upstream(int x, int y, int z, int tx, int tz) {
        return upstreamIn(x, y, z, tx - x, tz - z) + upstreamIn(tx, y, tz, tx - x, tz - z);
    }

    private double upstreamIn(int x, int y, int z, int dx, int dz) {
        int feet = terrain.at(x, y, z), head = terrain.at(x, y + 1, z);
        if (((feet | head) & FLOWS) == 0) return 0;
        double far = dx != 0 && dz != 0 ? Costs.DIAGONAL : 1;
        boolean under = (head & WATER) != 0;
        // The body is in both cells, and the game takes the mean of what they do to it.
        double push = push(feet, dx / far, dz / far);
        if (under) push = (push + push(head, dx / far, dz / far)) / 2;
        return Costs.upstream(((terrain.at(x, y - 1, z) & WATER) != 0 ? Costs.SWIM_DEEP : Costs.SWIM) * far / 2, -push, under);
    }

    // ---------------------------------------------------------------- the open list

    private void offer(Move how, int x, int y, int z, int height, double cost, int blocks) { offer(how, x, y, z, height, cost, blocks, 0); }

    /** What it costs to be hurt this much on top of all that was before. */
    private double price(double harm) { return harm > 0 && !rules.harm().affords(hurt[from] + harm) ? Costs.INFINITE : rules.harm().price(harm); }

    private void offer(Move how, int x, int y, int z, int height, double cost, int blocks, double harm) {
        if (cost == Costs.INFINITE || Double.isNaN(cost)) return;
        // Kept apart from what the step costs, for it takes no time: under water it would count as holding one's breath.
        double blame = from == NONE ? 0 : terrain.blame(nx[from], ny[from], nz[from], x, y, z);
        int node = find(x, y, z);
        // Most cells are offered from all sides, and nearly always for more than they have been reached for already.
        // One that is done with is looked at again only when that is worth it, for then everything behind it is as well.
        if (node != NONE && spent[from] + cost + blame + extra[node] >= spent[node] - (slot[node] == NONE ? AGAIN : 1e-9)) return;
        double more = from == NONE ? 0 : node != NONE ? extra[node] : terrain.blame(x, y, z) + terrain.danger(x, y, z) + whim.toll(x, z);
        double total = from == NONE ? cost : spent[from] + cost + blame + more, breath = 0;
        if (from != NONE && (terrain.at(x, y + 1, z) & WATER) != 0) {
            // The time it takes, without what was put on top to make a dive unattractive.
            breath = held[from] + (cost > Costs.UNDERWATER ? Math.max(Costs.SWIM_DEEP, cost - Costs.UNDERWATER) : cost);
            if (breath > rules.breath()) return;
        }
        if (node == NONE) { node = add(x, y, z); extra[node] = more; }
        spent[node] = total;
        held[node] = (float) breath;
        hurt[node] = (float) ((from == NONE ? 0 : hurt[from]) + harm);
        parent[node] = from;
        move[node] = (byte) how.ordinal();
        rise[node] = (byte) height;
        placed[node] = (short) ((from == NONE ? 0 : placed[from]) + blocks);
        for (int i = 0; i < PATIENCE.length; i++) {
            double score = left[node] + PATIENCE[i] * total;
            if (score < bestScore[i]) { bestScore[i] = score; best[i] = node; }
        }
        if (slot[node] == NONE) enqueue(node); else rise(slot[node]);
    }

    private void enqueue(int node) {
        if (heaped == heap.length) { heap = Arrays.copyOf(heap, heaped * 2); scores = Arrays.copyOf(scores, heaped * 2); }
        slot[node] = heaped;
        heap[heaped++] = node;
        rise(slot[node]);
    }

    private int find(int x, int y, int z) {
        for (int at = hash(x, y, z) & table.length - 1; table[at] != NONE; at = at + 1 & table.length - 1) {
            int node = table[at];
            if (nx[node] == x && ny[node] == y && nz[node] == z) return node;
        }
        return NONE;
    }

    private int add(int x, int y, int z) {
        if (count == nx.length) grow();
        int node = count++;
        nx[node] = x; ny[node] = y; nz[node] = z;
        slot[node] = NONE;
        // Goals reckon with an ordinary run.
        double estimate = goal.estimate(x, y, z) * (rules.run() + whim.usual()) / Costs.SPRINT;
        left[node] = lessons == null ? estimate : Math.max(estimate, lessons.at(x, y, z));
        insert(node);
        return node;
    }

    private void insert(int node) {
        int at = hash(nx[node], ny[node], nz[node]) & table.length - 1;
        while (table[at] != NONE) at = at + 1 & table.length - 1;
        table[at] = node;
    }

    private void grow() {
        int size = count * 2;
        nx = Arrays.copyOf(nx, size); ny = Arrays.copyOf(ny, size); nz = Arrays.copyOf(nz, size);
        parent = Arrays.copyOf(parent, size); slot = Arrays.copyOf(slot, size);
        move = Arrays.copyOf(move, size); rise = Arrays.copyOf(rise, size); placed = Arrays.copyOf(placed, size);
        spent = Arrays.copyOf(spent, size); left = Arrays.copyOf(left, size); extra = Arrays.copyOf(extra, size); held = Arrays.copyOf(held, size); hurt = Arrays.copyOf(hurt, size);
        table = new int[size * 4];
        Arrays.fill(table, NONE);
        for (int node = 0; node < count; node++) insert(node);
    }

    private static int hash(int x, int y, int z) {
        int mixed = x * 0x9E3779B1 ^ z * 0x85EBCA77 ^ y * 0xC2B2AE3D;
        return mixed ^ mixed >>> 15;
    }

    private double score(int node) { return spent[node] + greed * left[node]; }

    private int pop() {
        int first = heap[0], last = heap[--heaped];
        slot[first] = NONE;
        if (heaped > 0) { heap[0] = last; slot[last] = 0; sink(0); }
        return first;
    }

    private void rise(int at) {
        int node = heap[at];
        double score = score(node);
        while (at > 0) {
            int up = at - 1 >> 1;
            if (scores[up] <= score) break;
            heap[at] = heap[up]; scores[at] = scores[up]; slot[heap[at]] = at;
            at = up;
        }
        heap[at] = node; scores[at] = score; slot[node] = at;
    }

    private void sink(int at) {
        int node = heap[at];
        double score = score(node);
        for (int down; (down = 2 * at + 1) < heaped; at = down) {
            if (down + 1 < heaped && scores[down + 1] < scores[down]) down++;
            if (scores[down] >= score) break;
            heap[at] = heap[down]; scores[at] = scores[down]; slot[heap[at]] = at;
        }
        heap[at] = node; scores[at] = score; slot[node] = at;
    }
}
