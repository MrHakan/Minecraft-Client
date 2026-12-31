package me.mrhakan.agalarhack.services.nav;

/** How long things take, in ticks, worked out from the player's own speeds. Every route cost is made of these. */
final class Costs {
    static final double INFINITE = Double.POSITIVE_INFINITY;
    /** 20 ticks a second over 5.612, 4.317, 1.31 and about 2.2 blocks a second. */
    static final double SPRINT = 20 / 5.612, WALK = 20 / 4.317, SNEAK = 20 / 1.31, SWIM = 20 / 2.2;
    static final double DIAGONAL = Math.sqrt(2);
    /** Along the top of water for somebody whom Jesus holds up: 0.1425 blocks a tick, measured. */
    static final double ON_WATER = 7;
    static final double SWIM_DEEP = 5.5, CLIMB_UP = 20 / 2.35, CLIMB_DOWN = 20 / 3.0;
    /** What a step up costs over walking the same block: the jump, and the speed lost to it. */
    static final double JUMP = 4;
    /** Turning to look back, waiting for the block, and creeping over the edge. */
    static final double BRIDGE = SNEAK + 8;
    /** Creeping over the edge, looking down the wall and putting a block there. The drop onto it comes on top. */
    static final double LEDGE = SNEAK + 12;
    /** A jump, a block placed at the top of it, and landing. */
    static final double PILLAR = 14;
    static final double DOOR = 5;
    /** Lined up and run up to; dear enough that walking round a small hole wins. */
    static final double LEAP = 8;
    /** The same with a step up at the end, which has to be hit well, and with a longer way down. */
    static final double LEAP_UP = 5, LEAP_DOWN = 3;
    static final double OVER_DEATH = 14;
    /** On magma: one mistake and it burns. */
    static final double ON_COALS = 6;
    /** Slime throws one back up, and not always to where one wanted to go. */
    static final double BOUNCE = 40;
    static final double NEAR_LAVA = 8;
    static final double UNDERWATER = 14;
    /** Straight up and down in water, with the key for jumping or sneaking held: 0.14 and 0.18 blocks a tick. */
    static final double SWIM_UP = 7.2, SWIM_DOWN = 5.6;
    /** From running into deep water until one swims flat out: under first, up again and then on. Measured, 14 to 15 ticks behind somebody who swims already. */
    static final double PLUNGE = 14;
    /** Stopping to dig while swimming, and beginning to swim again. With no ground under one's feet, digging takes five times as long. */
    static final double STOP_SWIMMING = 22, AFLOAT = 5;
    /**
     * How much of a swimmer's own push running water takes back: 0.014 blocks a tick of 0.0196. With the head
     * out it is a quarter, because bobbing up and down on top of the water keeps the player out of most of it.
     */
    private static final double CURRENT = 0.014 / 0.0196, CURRENT_ON_TOP = 0.26;

    private static final double[] FALL = new double[81];
    static {
        // Vanilla's own falling: speed gains 0.08 a tick and keeps 98% of itself.
        double y = 0, speed = 0;
        int block = 1, tick = 0;
        while (block < FALL.length) {
            speed = (speed + 0.08) * 0.98;
            y += speed;
            tick++;
            while (block < FALL.length && y >= block) FALL[block++] = tick;
        }
    }

    private Costs() { }

    static double fall(int blocks) { return FALL[Math.clamp(blocks, 0, FALL.length - 1)]; }

    /** What going down this far adds to a block of the way for somebody who runs over the edge and on. Falling, one gets forward all the same: see {@link Stride}. */
    static double down(int blocks) { return DOWN[blocks]; }
    private static final double[] DOWN = { 0, 2, 3.5 };

    /**
     * What running water adds to the ticks of a stretch swum in it.
     *
     * @param against how squarely it runs the other way, 0 to 1. Running along helps, but nothing is counted on it
     */
    static double upstream(double ticks, double against, boolean under) {
        if (against <= 0) return 0;
        double taken = (under ? CURRENT : CURRENT_ON_TOP) * Math.min(against, 1);
        return ticks * taken / (1 - taken);
    }

    /** The least it could take to cover an offset with nothing in the way. */
    static double between(int dx, int dy, int dz) {
        int x = Math.abs(dx), z = Math.abs(dz), less = Math.min(x, z), more = Math.max(x, z);
        double flat = (more - less + less * DIAGONAL) * SPRINT;
        return flat + (dy > 0 ? dy * JUMP : -dy * 1.0);
    }
}
