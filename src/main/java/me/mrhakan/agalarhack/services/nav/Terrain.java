package me.mrhakan.agalarhack.services.nav;

/**
 * What a route search needs to know about the world, one block at a time.
 *
 * <p>Each block is one {@code int}: the low bits are how high its collision box reaches in
 * sixteenths, the rest are the flags below. Nothing here names a Minecraft class, so searches run
 * against a drawing of a few blocks in a unit test exactly as they run against loaded chunks.
 */
public interface Terrain {
    /** Mask for the height of the collision box, in sixteenths of a block. 0 is nothing to bump into. */
    int TOP = 0x3f;
    int FULL = 16;

    /** Something is in the way that is no floor: a fence, a pane, an open trapdoor. */
    int OBSTACLE = 1 << 6;
    int WATER = 1 << 7;
    int LAVA = 1 << 8;
    /** Being inside it does damage or traps you: fire, berry bushes, cobwebs, powder snow. */
    int HURTS = 1 << 9;
    /** Standing on it does damage: magma, campfires, cactus. */
    int HOT = 1 << 10;
    int CLIMB = 1 << 11;
    /** Walking on it is slow: soul sand, honey. */
    int SLOW = 1 << 12;
    /** A block can be placed straight into it. */
    int REPLACEABLE = 1 << 13;
    /** Drops when what holds it up is removed. */
    int FALLS = 1 << 14;
    /** Not loaded, or outside the world. */
    int UNKNOWN = 1 << 15;
    /** Must never be broken: it holds something, belongs to a building, or cannot be broken. */
    int KEEP = 1 << 16;
    /** A door or gate in its present position stops movement along this axis. */
    int SHUT_X = 1 << 17;
    int SHUT_Z = 1 << 18;
    /** That door or gate opens by hand. */
    int OPENS = 1 << 19;

    /**
     * Water that pushes along whoever is in it. Which way is in the three bits from {@link #COURSE} on, in
     * eighths of a turn from +x towards +z. Bits 20 to 22 belong to {@link BlockTraits}.
     */
    int FLOWS = 1 << 23;
    int COURSE = 24;

    /** Of what is {@link #HOT}, that which only burns whoever stands on it upright: magma. */
    int SEARS = 1 << 27;
    /**
     * What it is like to land on, in the two bits from here on. Stone is neither. A fall onto a bed counts as half as
     * far, one onto hay or honey does a fifth of the damage, and slime takes all of it.
     */
    int CUSHION = 28;
    int HALVES_FALLS = 1 << CUSHION, SOFT = 2 << CUSHION, BOUNCY = 3 << CUSHION;
    /** Leaves water behind when it is dug, unless there is nothing under it: plain ice. */
    int MELTS = 1 << 30;

    /** Set on everything a body cannot simply be inside of. */
    int UNSAFE = LAVA | HURTS | UNKNOWN;

    int at(int x, int y, int z);

    /** Ticks to dig the block with the best tool carried, the pause after it included. Infinite when it cannot be dug. */
    double digTicks(int x, int y, int z);

    /** Extra cost of standing in a cell, for keeping away from things that move. */
    default double danger(int x, int y, int z) { return 0; }

    /** Extra cost of so much as a corner of the foot in a cell: a pressure plate, a tripwire. Part of {@link #danger} as well. */
    default double caution(int x, int y, int z) { return 0; }

    /** Extra cost of getting into a cell by whatever move, because that has failed on this journey before. */
    default double blame(int x, int y, int z) { return 0; }

    /** Extra cost of getting there from just this cell, because that step has failed before. */
    default double blame(int fromX, int fromY, int fromZ, int x, int y, int z) { return 0; }

    static int top(int cell) { return cell & TOP; }

    /** Nothing solid and nothing harmful: a body fits here. Doors count as open; see {@link #SHUT_X}. */
    static boolean open(int cell) { return (cell & (TOP | OBSTACLE | UNSAFE)) == 0; }

    /** A full, safe floor for the cell above. */
    static boolean floor(int cell) { return (cell & TOP) == FULL && (cell & (OBSTACLE | UNSAFE | HOT)) == 0; }

    /** Which of {@link #HALVES_FALLS}, {@link #SOFT} and {@link #BOUNCY} a block is, or 0. */
    static int cushion(int cell) { return cell & BOUNCY; }

    /** A full floor that burns the feet, unless they tread carefully. */
    static boolean searing(int cell) { return (cell & TOP) == FULL && (cell & SEARS) != 0 && (cell & (OBSTACLE | UNSAFE)) == 0; }

    /** The flags for water running this way. None when it hardly runs at all, or straight down. */
    static int flowing(double x, double z) {
        return Math.hypot(x, z) < 0.5 ? 0 : FLOWS | Math.floorMod(Math.round(Math.atan2(z, x) * 4 / Math.PI), 8) << COURSE;
    }

    /** How squarely the water in a cell pushes along a direction of length one: 1 is with it, -1 against it, 0 still water or none. */
    static double push(int cell, double x, double z) {
        if ((cell & FLOWS) == 0) return 0;
        double course = (cell >> COURSE & 7) * Math.PI / 4;
        return Math.cos(course) * x + Math.sin(course) * z;
    }
}
