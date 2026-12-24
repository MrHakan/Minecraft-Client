package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Finds a way through the air where there is a ceiling: the Nether, and caves.
 *
 * <p>Looks at the world in cubes of four blocks, and only goes through those with nothing in them, so
 * what it finds is wide enough to fly. Like {@link RouteSearch} it can be worked at a bit at a time and
 * ends at the edge of what is loaded, to be carried on from there.
 */
public final class AirSearch {
    /** A point to fly through. */
    public record Point(double x, double y, double z) {
        double to(double ox, double oy, double oz) { return Math.sqrt((x - ox) * (x - ox) + (y - oy) * (y - oy) + (z - oz) * (z - oz)); }
    }

    public enum Status { RUNNING, FOUND, PARTIAL, UNREACHABLE }

    private static final int SIZE = 4, MAX_EXPANDED = 30_000;
    private static final double GREED = 1.25, ARRIVED = 10;
    /** An edge of the world nearer than this is no progress. */
    private static final double WORTHWHILE = 32;

    private static final byte FREE = 1, SOLID = 2, UNKNOWN = 3;

    private static final class Node {
        final int x, y, z;
        double spent = Double.POSITIVE_INFINITY, total;
        Node from;
        boolean done;
        Node(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
    }

    private final Terrain terrain;
    private final double toX, toZ;
    private final Map<Long, Byte> cubes = new HashMap<>();
    private final Map<Long, Node> nodes = new HashMap<>();
    private final PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.total, b.total));
    private final Node start;
    private Status status = Status.RUNNING;
    private List<Point> way = List.of();
    private Node nearest;
    private int expanded;

    public AirSearch(Terrain terrain, double x, double y, double z, double toX, double toZ) {
        this.terrain = terrain; this.toX = toX; this.toZ = toZ;
        start = startingFrom((int) Math.floor(x / SIZE), (int) Math.floor(y / SIZE), (int) Math.floor(z / SIZE), x, y, z);
        if (start == null) { status = Status.UNREACHABLE; return; }
        start.spent = 0;
        start.total = left(start) * GREED;
        nearest = start;
        open.add(start);
    }

    /** The cube the body is in, or the nearest that is empty: one is rarely in the middle of a cube. */
    private Node startingFrom(int cx, int cy, int cz, double x, double y, double z) {
        Node best = null;
        double least = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            if (cube(cx + dx, cy + dy, cz + dz) != FREE) continue;
            double far = middle(cx + dx, cy + dy, cz + dz).to(x, y, z);
            if (far < least) { least = far; best = node(cx + dx, cy + dy, cz + dz); }
        }
        return best;
    }

    public Status status() { return status; }
    /** The points to go through, from here to there. */
    public List<Point> way() { return way; }

    public Status advance(long nanos) {
        long until = System.nanoTime() + nanos;
        do {
            for (int i = 0; i < 16 && status == Status.RUNNING; i++) step();
        } while (status == Status.RUNNING && System.nanoTime() - until < 0);
        return status;
    }

    public Status finish() {
        while (status == Status.RUNNING) step();
        return status;
    }

    private void step() {
        Node node = open.poll();
        while (node != null && node.done) node = open.poll();
        if (node == null || ++expanded > MAX_EXPANDED) { partial(); return; }
        node.done = true;
        if (left(node) < ARRIVED) { end(node, Status.FOUND); return; }
        if (left(node) < left(nearest)) nearest = node;
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dy == 0 && dz == 0) continue;
            byte next = cube(node.x + dx, node.y + dy, node.z + dz);
            if (next == UNKNOWN && dy == 0 && middle(node).to(middle(start).x, middle(start).y, middle(start).z) > WORTHWHILE) { end(node, Status.PARTIAL); return; }
            // Around a corner only when the cubes on both sides of it are empty too.
            if (next != FREE || dx != 0 && cube(node.x + dx, node.y, node.z) != FREE || dy != 0 && cube(node.x, node.y + dy, node.z) != FREE
                    || dz != 0 && cube(node.x, node.y, node.z + dz) != FREE) continue;
            Node to = node(node.x + dx, node.y + dy, node.z + dz);
            double spent = node.spent + Math.sqrt(dx * dx + dy * dy * 1.5 + dz * dz) * SIZE * (tight(to) ? 1.6 : 1);
            if (to.done || spent >= to.spent) continue;
            to.spent = spent;
            to.total = spent + left(to) * GREED;
            to.from = node;
            open.add(to);
        }
    }

    private void partial() {
        if (nearest == null || nearest == start || middle(nearest).to(middle(start).x, middle(start).y, middle(start).z) < WORTHWHILE) status = Status.UNREACHABLE;
        else end(nearest, Status.PARTIAL);
    }

    private void end(Node node, Status how) {
        List<Point> points = new ArrayList<>();
        for (Node at = node; at != null; at = at.from) points.add(middle(at));
        Collections.reverse(points);
        way = List.copyOf(points);
        status = how;
    }

    private double left(Node node) { return Math.hypot(toX - (node.x + 0.5) * SIZE, toZ - (node.z + 0.5) * SIZE); }

    private boolean tight(Node node) {
        return cube(node.x + 1, node.y, node.z) == SOLID || cube(node.x - 1, node.y, node.z) == SOLID || cube(node.x, node.y + 1, node.z) == SOLID
                || cube(node.x, node.y - 1, node.z) == SOLID || cube(node.x, node.y, node.z + 1) == SOLID || cube(node.x, node.y, node.z - 1) == SOLID;
    }

    private Node node(int x, int y, int z) { return nodes.computeIfAbsent(key(x, y, z), key -> new Node(x, y, z)); }

    private byte cube(int x, int y, int z) { return cubes.computeIfAbsent(key(x, y, z), key -> look(x * SIZE, y * SIZE, z * SIZE)); }

    private byte look(int x, int y, int z) {
        for (int dy = 0; dy < SIZE; dy++) for (int dx = 0; dx < SIZE; dx++) for (int dz = 0; dz < SIZE; dz++) {
            int cell = terrain.at(x + dx, y + dy, z + dz);
            if ((cell & Terrain.UNKNOWN) != 0) return UNKNOWN;
            if (!Terrain.open(cell) || (cell & Terrain.WATER) != 0) return SOLID;
        }
        return FREE;
    }

    private static Point middle(int x, int y, int z) { return new Point((x + 0.5) * SIZE, (y + 0.5) * SIZE, (z + 0.5) * SIZE); }
    private static Point middle(Node node) { return middle(node.x, node.y, node.z); }
    private static long key(int x, int y, int z) { return (long) (x & 0x3ffffff) << 38 | (long) (z & 0x3ffffff) << 12 | y & 0xfff; }
}
