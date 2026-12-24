package me.mrhakan.agalarhack.services.nav;

/**
 * A body flying on elytra, moved one tick at a time exactly as vanilla moves it, rockets included.
 *
 * <p>Copying one and flying the copy ahead is how {@link Pilot} finds out what a heading leads to.
 */
public final class Glider {
    static final double GRAVITY = 0.08;

    double x, y, z, vx, vy, vz;
    /** Ticks for which a rocket will still push. */
    int boost;

    public Glider(double x, double y, double z, double vx, double vy, double vz, int boost) {
        this.x = x; this.y = y; this.z = z; this.vx = vx; this.vy = vy; this.vz = vz; this.boost = boost;
    }

    Glider copy() { return new Glider(x, y, z, vx, vy, vz, boost); }

    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public double speed() { return Math.sqrt(vx * vx + vy * vy + vz * vz); }
    public double across() { return Math.hypot(vx, vz); }

    /** One tick looking this way. The rocket pushes after the body has moved, as its own entity does. */
    public void tick(double yaw, double pitch) {
        double lean = Math.toRadians(pitch), turn = Math.toRadians(yaw);
        double flat = Math.cos(lean), lookX = -Math.sin(turn) * flat, lookY = -Math.sin(lean), lookZ = Math.cos(turn) * flat;
        double going = Math.hypot(vx, vz), lift = flat * flat;
        vy += GRAVITY * (-1 + lift * 0.75);
        if (vy < 0 && flat > 0) {
            double turned = vy * -0.1 * lift;
            vx += lookX * turned / flat; vy += turned; vz += lookZ * turned / flat;
        }
        if (lean < 0 && flat > 0) {
            double turned = going * -Math.sin(lean) * 0.04;
            vx -= lookX * turned / flat; vy += turned * 3.2; vz -= lookZ * turned / flat;
        }
        if (flat > 0) {
            vx += (lookX / flat * going - vx) * 0.1;
            vz += (lookZ / flat * going - vz) * 0.1;
        }
        vx *= 0.99f; vy *= 0.98f; vz *= 0.99f;
        x += vx; y += vy; z += vz;
        if (boost <= 0) return;
        boost--;
        vx += lookX * 0.1 + (lookX * 1.5 - vx) * 0.5;
        vy += lookY * 0.1 + (lookY * 1.5 - vy) * 0.5;
        vz += lookZ * 0.1 + (lookZ * 1.5 - vz) * 0.5;
    }
}
