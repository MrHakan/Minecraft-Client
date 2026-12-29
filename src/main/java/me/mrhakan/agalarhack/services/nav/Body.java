package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;

/**
 * The player's body, moved a tick at a time by the rules of the game: what a set of keys held now leads
 * to, before anybody holds them. It is how the navigator knows that the next step ends in a fall.
 *
 * <p>Running, jumping, sneaking at an edge, bumping into things, stepping up and falling are the game's
 * own, down to the order in which it does them; {@code BodyGameTest} walks both side by side. Swimming
 * is not in here. A body that gets into water has had its fall broken, and that is all that is asked.
 *
 * <p>Free of Minecraft types, so a run-up can be tried out in a unit test.
 */
final class Body {
    record Box(double x0, double y0, double z0, double x1, double y1, double z1) {
        boolean touches(double ax, double ay, double az, double bx, double by, double bz) { return ax < x1 && bx > x0 && ay < y1 && by > y0 && az < z1 && bz > z0; }
    }

    /** What the body moves through. */
    interface Space {
        /** The flags of {@link Terrain}. */
        int at(int x, int y, int z);
        /** Adds what stops a body in this cell, where it is in the world. It may reach out of its cell, as a fence does. */
        void solids(int x, int y, int z, List<Box> into);
        /** How slippery the floor is: 0.6 for nearly everything, more for ice. */
        default double slip(int x, int y, int z) { return 0.6; }
        /** What walking on it, or in it, leaves of one's speed. */
        default double drag(int x, int y, int z) { return 1; }
        /** What it leaves of a jump. */
        default double spring(int x, int y, int z) { return 1; }
    }

    /** What kind of a body it is: its speed without running, and what else potions and boots may change. */
    record Build(double speed, double sneaking, double jump, double gravity, double step, double ledge, double height, Boost boost) {
        /** Without the Step module one sneaks down as far as one steps up. */
        Build(double speed, double sneaking, double jump, double gravity, double step, double height, Boost boost) { this(speed, sneaking, jump, gravity, step, step, height, boost); }
        Build(double speed, double sneaking, double jump, double gravity, double step, double height) { this(speed, sneaking, jump, gravity, step, height, Boost.NONE); }
        static final Build PLAIN = new Build(0.1F, 0.3, 0.42F, 0.08, 0.6F, 1.8F);
    }

    /** Which keys are held, and which way one looks while holding them. */
    record Keys(float yaw, int forward, int left, boolean jump, boolean sneak, boolean sprint) {
        static final Keys NONE = new Keys(0, 0, 0, false, false, false);
        Keys only(boolean sneak) { return new Keys(yaw, 0, 0, false, sneak, false); }
        Keys sneaking() { return new Keys(yaw, forward, left, false, true, false); }
        Keys walking() { return new Keys(yaw, forward, left, false, false, false); }
        Keys back() { return new Keys(yaw, -forward, -left, false, true, false); }
    }

    private static final double WIDE = 0.3, TINY = 1e-7;

    private final Space space;
    private final Build build;
    private final Harm harm;
    double x, y, z, vx, vy, vz;
    boolean grounded, running, bumped, wet;
    /** Whether it was crouching a tick ago, which is when the game takes note of it. */
    boolean low;
    /** How far it has come down since it was last on something. */
    double fallen;
    private int breath;
    /** The block that holds it up: near an edge not the one under the middle, but the nearest that reaches as high. */
    int footX, footZ;
    private boolean footed;
    /** The damage taken since the start, and what did it first. */
    double hurt;
    String cause;

    Body(Space space, Build build, Harm harm) { this.space = space; this.build = build; this.harm = harm; }

    Body at(double x, double y, double z) { this.x = x; this.y = y; this.z = z; return this; }
    Body moving(double vx, double vy, double vz) { this.vx = vx; this.vy = vy; this.vz = vz; return this; }
    Body standing(boolean grounded, boolean running, double fallen) { this.grounded = grounded; this.running = running; this.fallen = fallen; return this; }

    Body copy() {
        Body other = new Body(space, build, harm).at(x, y, z).moving(vx, vy, vz).standing(grounded, running, fallen);
        other.bumped = bumped;
        other.wet = wet;
        other.breath = breath;
        other.footX = footX;
        other.footZ = footZ;
        other.footed = footed;
        other.low = low;
        other.hurt = hurt;
        other.cause = cause;
        return other;
    }

    double speed() { return Math.hypot(vx, vz); }

    /** One tick with these keys held. */
    void tick(Keys keys) {
        if (breath > 0) breath--;
        if (vx * vx + vz * vz < 9e-6) vx = vz = 0;
        if (Math.abs(vy) < 0.003) vy = 0;
        int cx = floor(x), cz = floor(z);
        if (!footed) foothold(0, 0);
        double sin = Math.sin(Math.toRadians(keys.yaw())), cos = Math.cos(Math.toRadians(keys.yaw()));

        if (keys.forward() <= 0 || bumped) running = false;
        else if (keys.sprint() && !low) running = true;

        if (!keys.jump()) breath = 0;
        else if (grounded && breath == 0) {
            double spring = space.spring(cx, floor(y), cz);
            if (spring == 1) spring = space.spring(footX, floor(y - 0.500001), footZ);
            vy = Math.max(build.jump() * spring, vy);
            if (running) { vx -= sin * 0.2; vz += cos * 0.2; }
            breath = 10;
        }

        // What the game makes of the keys: a diagonal is a little faster than straight on, up to the whole of it.
        double ahead = keys.forward(), aside = keys.left(), length = Math.hypot(ahead, aside);
        if (length > 0) {
            ahead /= length;
            aside /= length;
            double strength = 0.98F * (low ? build.sneaking() : 1), less = Math.min(Math.abs(ahead), Math.abs(aside)) / Math.max(Math.abs(ahead), Math.abs(aside));
            strength = Math.min(strength * Math.sqrt(1 + less * less), 1);
            ahead *= strength;
            aside *= strength;
        }
        double slip = grounded ? space.slip(footX, floor(y - 0.500001), footZ) : 1;
        double push = !grounded ? running ? 0.025999999F : 0.02F : build.speed() * (running ? 1.3F : 1) * (slip > 0.6000001 ? 0.21600002F / (slip * slip * slip) : 1);
        vx += (aside * cos - ahead * sin) * push;
        vz += (ahead * cos + aside * sin) * push;

        boolean climbing = (space.at(cx, floor(y), cz) & Terrain.CLIMB) != 0;
        if (climbing) {
            fallen = 0;
            vx = Math.clamp(vx, -0.15F, 0.15F);
            vz = Math.clamp(vz, -0.15F, 0.15F);
            vy = keys.sneak() ? Math.max(vy, 0) : Math.max(vy, -0.15F);
        }

        double wasX = x, wasY = y, wasZ = z;
        move(keys.sneak());
        foothold(x - wasX, z - wasZ);
        if (climbing && (bumped || keys.jump())) vy = 0.2;

        double drag = space.drag(floor(x), floor(y), floor(z));
        if (drag == 1) drag = space.drag(footX, floor(y - 0.500001), footZ);
        vx *= drag * slip * 0.91F;
        vz *= drag * slip * 0.91F;
        vy = (vy - build.gravity()) * 0.98F;
        touch(keys.sneak(), Math.min(wasX, x), Math.min(wasY, y), Math.min(wasZ, z), Math.max(wasX, x), Math.max(wasY, y), Math.max(wasZ, z));
        low = keys.sneak();
        if (length > 0) push();
    }

    /** What the Speed module does after the game has moved the player, if it does anything. */
    void push() {
        if (build.boost() == Boost.NONE || !grounded || wet || low && !build.boost().sneaking()) return;
        double times = build.boost().at(speed());
        vx *= times;
        vz *= times;
    }

    /** Ticks a block takes somebody of this build over level ground, once they are at full speed. */
    static double pace(Build build, boolean sprint, boolean hop) {
        Body body = new Body(LEVEL, build, Harm.BARE).at(0.5, 0, 0.5).standing(true, sprint, 0);
        Keys keys = new Keys(0, 1, 0, hop, false, sprint);
        // A hop is twelve ticks long, so whole ones are counted.
        for (int i = 0; i < 48; i++) body.tick(keys);
        double from = body.z;
        for (int i = 0; i < 48; i++) body.tick(keys);
        return 48 / Math.max(body.z - from, 1e-3);
    }

    private static final Space LEVEL = new Space() {
        @Override public int at(int x, int y, int z) { return y < 0 ? Terrain.FULL : 0; }
        @Override public void solids(int x, int y, int z, List<Box> into) { if (y < 0) into.add(new Box(x, y, z, x + 1, y + 1, z + 1)); }
    };

    /** Goes on with the same keys until it stands still, is wet, or this many ticks are over. */
    Body coast(Keys keys, int ticks) {
        for (int i = 0; i < ticks && !wet; i++) {
            tick(keys);
            if (grounded && speed() < 0.01 && keys.forward() == 0 && keys.left() == 0) break;
        }
        return this;
    }

    // ---------------------------------------------------------------- bumping into things

    private void move(boolean careful) {
        double dx = vx, dy = vy, dz = vz;
        if (careful && dy <= 0 && (grounded || fallen < build.ledge() && !free(0, fallen - build.ledge(), 0))) {
            for (; dx != 0 && free(dx, -build.ledge(), 0); ) dx = shorter(dx);
            for (; dz != 0 && free(0, -build.ledge(), dz); ) dz = shorter(dz);
            for (; dx != 0 && dz != 0 && free(dx, -build.ledge(), dz); ) { dx = shorter(dx); dz = shorter(dz); }
        }
        List<Box> solids = around(Math.min(dx, 0), Math.min(dy, 0) - 1e-5, Math.min(dz, 0), Math.max(dx, 0), Math.max(dy, 0) + build.step(), Math.max(dz, 0));
        double[] went = slide(solids, 0, dx, dy, dz);
        boolean landed = went[1] != dy && dy < 0;
        if ((landed || grounded) && (went[0] != dx || went[2] != dz)) {
            double[] best = went;
            for (Box box : solids) {
                double up = box.y1() - (y + (landed ? went[1] : 0));
                if (up <= 0 || up > build.step()) continue;
                double[] over = slide(solids, landed ? went[1] : 0, dx, up, dz);
                if (over[0] * over[0] + over[2] * over[2] > best[0] * best[0] + best[2] * best[2] + TINY) best = new double[] { over[0], over[1] + (landed ? went[1] : 0), over[2] };
            }
            went = best;
        }
        x += went[0];
        y += went[1];
        z += went[2];
        if (went[1] < 0) fallen -= went[1];
        bumped = Math.abs(went[0] - dx) > 1e-5 || Math.abs(went[2] - dz) > 1e-5;
        if (Math.abs(went[0] - dx) > 1e-5) vx = 0;
        if (Math.abs(went[2] - dz) > 1e-5) vz = 0;
        grounded = landed;
        if (went[1] != dy) vy = 0;
    }

    private static double shorter(double way) { return Math.abs(way) <= 0.05 ? 0 : way - Math.signum(way) * 0.05; }

    /** Down or up first, then along whichever way is further, as the game does it. */
    private double[] slide(List<Box> solids, double lift, double dx, double dy, double dz) {
        double ax = x - WIDE, ay = y + lift, az = z - WIDE, bx = x + WIDE, by = ay + build.height(), bz = z + WIDE;
        for (Box box : solids) if (ax < box.x1() - TINY && bx > box.x0() + TINY && az < box.z1() - TINY && bz > box.z0() + TINY) {
            if (dy < 0 && box.y1() <= ay + TINY) dy = Math.max(dy, Math.min(0, box.y1() - ay));
            else if (dy > 0 && box.y0() >= by - TINY) dy = Math.min(dy, Math.max(0, box.y0() - by));
        }
        ay += dy;
        by += dy;
        for (int turn = 0; turn < 2; turn++) {
            if (turn == 0 == Math.abs(dx) >= Math.abs(dz)) {
                for (Box box : solids) if (ay < box.y1() - TINY && by > box.y0() + TINY && az < box.z1() - TINY && bz > box.z0() + TINY) {
                    if (dx < 0 && box.x1() <= ax + TINY) dx = Math.max(dx, Math.min(0, box.x1() - ax));
                    else if (dx > 0 && box.x0() >= bx - TINY) dx = Math.min(dx, Math.max(0, box.x0() - bx));
                }
                ax += dx;
                bx += dx;
            } else {
                for (Box box : solids) if (ay < box.y1() - TINY && by > box.y0() + TINY && ax < box.x1() - TINY && bx > box.x0() + TINY) {
                    if (dz < 0 && box.z1() <= az + TINY) dz = Math.max(dz, Math.min(0, box.z1() - az));
                    else if (dz > 0 && box.z0() >= bz - TINY) dz = Math.min(dz, Math.max(0, box.z0() - bz));
                }
                az += dz;
                bz += dz;
            }
        }
        return new double[] { dx, dy, dz };
    }

    private List<Box> around(double ax, double ay, double az, double bx, double by, double bz) {
        List<Box> found = new ArrayList<>();
        // One further down, because a fence reaches half a block out of its cell.
        for (int cy = floor(y + ay) - 1; cy <= floor(y + build.height() + by); cy++)
            for (int cx = floor(x - WIDE + ax); cx <= floor(x + WIDE + bx); cx++)
                for (int cz = floor(z - WIDE + az); cz <= floor(z + WIDE + bz); cz++) space.solids(cx, cy, cz, found);
        return found;
    }

    /** Whether the body would fit where it is after this, everything between its feet now and there included. */
    private boolean free(double dx, double down, double dz) {
        for (Box box : around(Math.min(dx, 0), Math.min(down, 0), Math.min(dz, 0), Math.max(dx, 0), 0, Math.max(dz, 0)))
            if (box.touches(x + dx - WIDE + TINY, y + down, z + dz - WIDE + TINY, x + dx + WIDE - TINY, y - TINY, z + dz + WIDE - TINY)) return false;
        return true;
    }

    // ---------------------------------------------------------------- getting hurt

    /**
     * The game takes a step along one axis and then along the other, and counts whatever is brushed on the way: round a
     * corner that is more than the straight line passes, and more than either end of it touches. This counts all there is
     * in between, which is never less.
     */
    private void touch(boolean careful, double ax, double ay, double az, double bx, double by, double bz) {
        if (grounded) {
            if (fallen > 0) hurt(harm.fall(fallen, underfoot()), "a fall of " + Math.round(fallen) + " blocks");
            fallen = 0;
        }
        for (int cy = floor(ay + 1e-5); cy <= floor(by + build.height() - 1e-5); cy++) for (int cx = floor(ax - WIDE + 1e-5); cx <= floor(bx + WIDE - 1e-5); cx++) for (int cz = floor(az - WIDE + 1e-5); cz <= floor(bz + WIDE - 1e-5); cz++) {
            int cell = space.at(cx, cy, cz);
            if ((cell & Terrain.WATER) != 0) { wet = true; fallen = 0; }
            if ((cell & Terrain.LAVA) != 0) hurt(harm.fireproof() ? 0 : Harm.LAVA, "lava");
            else if ((cell & Terrain.UNKNOWN) == 0 && (cell & Terrain.HURTS) != 0) hurt(Harm.FIRE, "something that hurts to be in");
            else if ((cell & Terrain.HOT) != 0 && (cell & Terrain.SEARS) == 0) hurt(Harm.PRICK, "something that hurts to touch");
        }
        if (grounded && !careful && (underfoot() & Terrain.SEARS) != 0) hurt(harm.fireproof() ? 0 : Harm.PRICK, "a floor that burns");
    }

    private int underfoot() { return space.at(footX, floor(y - 1e-5), footZ); }

    /** Having just stepped off it in this very tick, one is still held up by where one came from. */
    private void foothold(double cameX, double cameZ) {
        footed = true;
        footX = floor(x);
        footZ = floor(z);
        if (grounded && !holds(x, z) && (cameX != 0 || cameZ != 0)) holds(x - cameX, z - cameZ);
    }

    private boolean holds(double x, double z) {
        double nearest = Double.MAX_VALUE;
        int cy = floor(y - 1e-5);
        for (int cx = floor(x - WIDE + TINY); cx <= floor(x + WIDE - TINY); cx++) for (int cz = floor(z - WIDE + TINY); cz <= floor(z + WIDE - TINY); cz++) {
            under.clear();
            space.solids(cx, cy, cz, under);
            double off = (cx + 0.5 - x) * (cx + 0.5 - x) + (cz + 0.5 - z) * (cz + 0.5 - z);
            if (off >= nearest) continue;
            for (Box box : under) if (Math.abs(box.y1() - y) < 1e-5 && box.touches(x - WIDE + TINY, y - 1e-4, z - WIDE + TINY, x + WIDE - TINY, y, z + WIDE - TINY)) { nearest = off; footX = cx; footZ = cz; break; }
        }
        return nearest < Double.MAX_VALUE;
    }
    private final List<Box> under = new ArrayList<>();

    private void hurt(double much, String by) {
        if (much <= 0 || harm.immortal()) return;
        if (cause == null) cause = by;
        hurt += much;
    }

    private static int floor(double at) { return (int) Math.floor(at); }

    /** A space made of nothing but a {@link Terrain}, every block as wide as its cell but for a cactus, which leaves room to touch it. */
    static Space of(Terrain terrain) {
        return new Space() {
            @Override public int at(int x, int y, int z) { return terrain.at(x, y, z); }
            @Override public void solids(int x, int y, int z, List<Box> into) {
                int cell = terrain.at(x, y, z), top = Terrain.top(cell);
                double thin = (cell & Terrain.HOT) != 0 && (cell & Terrain.SEARS) == 0 ? 1 / 16.0 : 0;
                if (top > 0) into.add(new Box(x + thin, y, z + thin, x + 1 - thin, y + top / 16.0, z + 1 - thin));
                else if ((cell & (Terrain.OBSTACLE | Terrain.UNKNOWN)) != 0) into.add(new Box(x, y, z, x + 1, y + 1, z + 1));
            }
        };
    }
}
