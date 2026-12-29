package me.mrhakan.agalarhack.services.nav;

/**
 * Where somebody would rather walk who has no reason to walk just there: a little to one side of the way here, a little to the other further on. It is
 * drawn anew for every journey, and for as long as that lasts it is the same in the same place, so that whoever thinks again two steps later does not
 * change their mind. It changes slowly, which costs next to nothing in length.
 */
final class Whim {
    /** How far from one turning to the next, and how far to the side at the most, both in blocks. */
    private static final double WIDE = 8, FAR = 3.5;
    /**
     * What it costs at the most to pass a place one does not feel like, in ticks. It makes for other ways round the same tree, and up the same hill. How much of it an
     * estimate of what is still to come reckons with: with all of it a search takes the first way that will do, which is always the same, and with none it looks at ten times the cells.
     */
    private static final double TOLL = 1.4, RECKONED = 0.12;
    /** Nowhere but straight along the way. */
    static final Whim NONE = new Whim(0, 0);

    private final long seed;
    private final double far;

    Whim(long seed) { this(seed, FAR); }
    private Whim(long seed, double far) { this.seed = seed; this.far = far; }

    /** How far to go aside at a place, eastwards and southwards. */
    double x(double x, double z) { return at(x, z, 0) * within(x, z); }
    double z(double x, double z) { return at(x, z, 1) * within(x, z); }

    /** Any further aside, and the navigator takes it for having been knocked off the way. */
    private double within(double x, double z) { return Math.min(1, MOST / Math.max(Math.hypot(at(x, z, 0), at(x, z, 1)), 1e-6)); }
    private static final double MOST = 1.2;

    /** What a cell costs on top, 0 to {@link #TOLL}. */
    double toll(int x, int z) { return far == 0 ? 0 : (1 + at(x, z, 2) / far) / 2 * TOLL; }

    /** What an estimate of what is still to come has to add for a block. */
    double usual() { return far == 0 ? 0 : TOLL * RECKONED; }

    private double at(double x, double z, int which) {
        double u = x / WIDE, v = z / WIDE;
        int i = (int) Math.floor(u), j = (int) Math.floor(v);
        double s = smooth(u - i), t = smooth(v - j);
        double near = drawn(i, j, which) * (1 - s) + drawn(i + 1, j, which) * s, off = drawn(i, j + 1, which) * (1 - s) + drawn(i + 1, j + 1, which) * s;
        return (near * (1 - t) + off * t) * far;
    }

    private static double smooth(double share) { return share * share * (3 - 2 * share); }

    /** A number between -1 and 1 that is always the same for the same corner. */
    private double drawn(int i, int j, int which) {
        long mixed = seed ^ i * 0x9E3779B97F4A7C15L ^ j * 0xC2B2AE3D27D4EB4FL ^ which * 0x165667B19E3779F9L;
        mixed = (mixed ^ mixed >>> 32) * 0xD6E8FEB86659FD93L;
        mixed = (mixed ^ mixed >>> 32) * 0xD6E8FEB86659FD93L;
        return ((mixed ^ mixed >>> 32) >> 11) * 0x1.0p-52;
    }
}
