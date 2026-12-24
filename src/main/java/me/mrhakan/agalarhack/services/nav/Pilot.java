package me.mrhakan.agalarhack.services.nav;

import java.util.List;

/**
 * Decides where to look, tick by tick, to fly somewhere without hitting anything.
 *
 * <p>With room below it swings: down at 36 degrees until it is fast, up at 40 until it is slow. A
 * steady glide makes ten blocks of way out of one of height, but a dive followed by a climb gets all of
 * the height back and a little more, so in the open one climb under rockets lasts for the whole trip.
 *
 * <p>Whatever it means to do is flown ahead first, for two and a half seconds and with vanilla's own
 * physics. When that would hit something, a whole fan of headings and pitches is tried the same way and
 * the best that hits nothing is taken instead, for one tick. Then all over again.
 */
public final class Pilot {
    /** Where to look, and whether to light a rocket. */
    public record Order(float yaw, float pitch, boolean rocket) { }

    private static final int AHEAD = 50;
    private static final double[] YAWS = { 0, 8, -8, 20, -20, 40, -40, 70, -70, 110, -110, 160 };
    private static final double[] PITCHES = { -50, -35, -22, -12, -5, 0, 5, 12, 22, 35, 50 };
    /** What a block of height is worth in blocks of way: about what a good glide makes of it. */
    private static final double HEIGHT = 7;
    /** Room kept around the body, in blocks. */
    private static final double ROOM = 0.45;
    /** Slower than this it hardly answers to the pitch any more. */
    private static final double SLOW = 0.75;

    /** The swing that gains most height for its speed, found by trying some twenty thousand of them. */
    private static final double DOWN = 36, UP = -40, FAST = 2.4, SPENT = 1.0, TURN = 8;
    /** How much height one swing goes through, with some to spare. */
    public static final int SWING = 95;
    /** Not loaded, but this far off it still has time to be. */
    private static final double YET = 44;

    private final Terrain terrain;
    /** Under rockets until there is height enough to swing in. */
    private boolean climbing;
    private boolean diving = true;
    private double pitch;

    public Pilot(Terrain terrain) { this.terrain = terrain; }

    /** One of these for every tick, since the world changes; what it was in the middle of carries over. */
    public Pilot over(Terrain next) {
        Pilot pilot = new Pilot(next);
        pilot.climbing = climbing; pilot.diving = diving; pilot.pitch = pitch;
        return pilot;
    }

    /**
     * On the way to a point.
     *
     * @param low  the height it must not go below
     * @param high as high as there is any use in going. With {@link #SWING} between the two it swings
     */
    public Order fly(Glider now, double toX, double toZ, double low, double high) {
        double bearing = Math.toDegrees(Math.atan2(toZ - now.z, toX - now.x)) - 90;
        boolean room = high - low >= SWING;
        if (now.y < low || room && now.speed() < SPENT && now.y < low + SWING * 0.55) climbing = true;
        else if (now.y >= (room ? low + SWING : high)) climbing = false;
        if (room && !climbing) {
            Glider ahead = now.copy();
            Pilot thought = over(terrain);
            thought.swing(now, low);
            Order order = new Order((float) bearing, (float) thought.pitch, false);
            boolean fine = true;
            for (int tick = 0; tick < AHEAD && fine; tick++) {
                double x = ahead.x, y = ahead.y, z = ahead.z;
                if (tick > 0) thought.swing(ahead, low);
                ahead.tick(bearing, thought.pitch);
                fine = clear(now, x, y, z, ahead);
            }
            if (fine) { swing(now, low); return order; }
        }
        return search(now, bearing, toX, toZ, high);
    }

    /** One tick of the swing. Near the ground it is up again, fast or not. */
    private void swing(Glider at, double low) {
        if (diving && (at.speed() > FAST || at.y < low + 12)) diving = false;
        else if (!diving && at.speed() < SPENT) diving = true;
        pitch += Math.clamp((diving ? DOWN : UP) - pitch, -TURN, TURN);
    }

    /** The best way that hits nothing, or failing that the one that takes longest to. */
    private Order search(Glider now, double bearing, double toX, double toZ, double high) {
        double away = Math.hypot(toX - now.x, toZ - now.z);
        boolean rocket = now.boost <= 0 && (climbing || now.speed() < SLOW);
        double worth = climbing ? 12 : HEIGHT, best = Double.NEGATIVE_INFINITY, bestYaw = bearing, bestPitch = 0;
        for (double yaw : YAWS) for (double lean : PITCHES) {
            Glider ahead = now.copy();
            // A rocket that is about to be lit counts as lit.
            if (rocket) ahead.boost = 20;
            int good = 0;
            for (; good < AHEAD; good++) {
                double x = ahead.x, y = ahead.y, z = ahead.z;
                ahead.tick(bearing + yaw, lean);
                if (!clear(now, x, y, z, ahead)) break;
            }
            double score = away - Math.hypot(toX - ahead.x, toZ - ahead.z)
                    + worth * (Math.min(ahead.y, high) - Math.min(now.y, high)) + HEIGHT * 0.4 * ahead.speed() * ahead.speed() / (2 * Glider.GRAVITY);
            if (good < AHEAD) score -= 10_000 - good * 100;
            if (score > best) { best = score; bestYaw = bearing + yaw; bestPitch = lean; }
        }
        pitch = bestPitch;
        diving = bestPitch > 0;
        return new Order((float) bestYaw, (float) bestPitch, rocket);
    }

    /**
     * Along a way found through a cave, by the furthest point of it that can be flown to in a straight line.
     *
     * @return null once the last point is close by
     */
    public Order follow(Glider now, List<AirSearch.Point> way) {
        AirSearch.Point last = way.getLast();
        if (last.to(now.x, now.y, now.z) < 8) return null;
        // Where along it this is: the point nearest by, and from there on as far as can be seen.
        int here = 0;
        for (int i = 1; i < way.size(); i++) if (way.get(i).to(now.x, now.y, now.z) < way.get(here).to(now.x, now.y, now.z)) here = i;
        AirSearch.Point aim = way.get(Math.min(here + 1, way.size() - 1));
        for (int i = here + 2; i < way.size() && way.get(i).to(now.x, now.y, now.z) < 48; i++)
            if (clear(terrain, now.x, now.y, now.z, way.get(i).x(), way.get(i).y(), way.get(i).z(), 1, false)) aim = way.get(i);

        double away = aim.to(now.x, now.y, now.z), bearing = Math.toDegrees(Math.atan2(aim.z() - now.z, aim.x() - now.x)) - 90;
        boolean rocket = now.boost <= 0 && (now.speed() < 0.65 || aim.y() - now.y > 5 && now.speed() < 1.1);
        double best = Double.NEGATIVE_INFINITY, bestYaw = bearing, bestPitch = 0;
        for (double yaw : YAWS) for (double lean : PITCHES) {
            Glider ahead = now.copy();
            if (rocket) ahead.boost = 20;
            double nearest = away;
            int good = 0;
            for (; good < AHEAD / 2; good++) {
                double x = ahead.x, y = ahead.y, z = ahead.z;
                ahead.tick(bearing + yaw, lean);
                if (!clear(terrain, x, y, z, ahead.x, ahead.y, ahead.z, ROOM, false)) break;
                nearest = Math.min(nearest, aim.to(ahead.x, ahead.y, ahead.z));
            }
            // Fast is only good as long as there is room to be fast in.
            double score = -nearest + 4 * Math.min(ahead.speed(), 1.2);
            if (good < AHEAD / 2) score -= 10_000 - good * 100;
            if (score > best) { best = score; bestYaw = bearing + yaw; bestPitch = lean; }
        }
        return new Order((float) bestYaw, (float) bestPitch, rocket);
    }

    private boolean clear(Glider now, double x, double y, double z, Glider to) {
        return Math.hypot(to.x - now.x, to.z - now.z) > YET ? clear(terrain, x, y, z, to.x, to.y, to.z, ROOM, true) : clear(terrain, x, y, z, to.x, to.y, to.z, ROOM, false);
    }

    /**
     * Whether a gliding body gets from one point to another with this much room to spare all the way.
     *
     * @param trusting whether what is not loaded counts as air
     */
    static boolean clear(Terrain terrain, double x, double y, double z, double toX, double toY, double toZ, double room, boolean trusting) {
        double far = Math.sqrt((toX - x) * (toX - x) + (toY - y) * (toY - y) + (toZ - z) * (toZ - z));
        int steps = Math.max(1, (int) Math.ceil(far / 0.8));
        double reach = 0.3 + room;
        for (int step = 1; step <= steps; step++) {
            double part = (double) step / steps, px = x + (toX - x) * part, py = y + (toY - y) * part, pz = z + (toZ - z) * part;
            for (int cy = (int) Math.floor(py - room); cy <= (int) Math.floor(py + 0.6 + room); cy++)
                for (int cx = (int) Math.floor(px - reach); cx <= (int) Math.floor(px + reach); cx++)
                    for (int cz = (int) Math.floor(pz - reach); cz <= (int) Math.floor(pz + reach); cz++) {
                        int cell = terrain.at(cx, cy, cz);
                        if ((!Terrain.open(cell) || (cell & Terrain.WATER) != 0) && !(trusting && (cell & Terrain.UNKNOWN) != 0)) return false;
                    }
        }
        return true;
    }

    /**
     * Straight down onto a spot.
     *
     * <p>Looked at from a shallow angle the wings hold a body to a third of a block a tick, which is
     * slow enough to land on without being hurt. What little push there is goes wherever it is
     * looking, so looking against the drift stops it and looking at the spot gets it there. Too low for
     * that, it comes gliding in.
     *
     * @param ground the height of the floor below
     */
    public Order descend(Glider now, double toX, double toZ, double ground) {
        double height = now.y - ground, away = Math.hypot(toX - now.x, toZ - now.z);
        // Sinking covers about as much ground as height. From further off than that it is glided to.
        if (away > 5 + height) {
            double bearing = Math.toDegrees(Math.atan2(toZ - now.z, toX - now.x)) - 90;
            return new Order((float) bearing, height < 3 && now.across() > 0.9 ? -12 : 0, now.boost <= 0 && now.across() < 0.6);
        }
        // Faster while there is height to slow down again in, and as gently as it goes at the end.
        float pitch = height > 28 ? 45 : height > 5 ? 28 : 8;
        double wantX = Math.clamp((toX - now.x) * 0.12, -0.45, 0.45), wantZ = Math.clamp((toZ - now.z) * 0.12, -0.45, 0.45);
        double dx = wantX - now.vx, dz = wantZ - now.vz;
        return new Order((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90), pitch, false);
    }
}
