package me.mrhakan.agalarhack.services;

import java.util.SplittableRandom;

/**
 * Turns a view the way a hand on a mouse does.
 *
 * <p>Taken from recordings of people playing (see docs/HUMAN_PLAY.md): a turn is one smooth stroke
 * that gathers speed, is fastest in the middle and slows down again. A longer turn is a faster one more
 * than it is a longer one: 9 degrees take 4 ticks, 70 take 8, half the way round about 11. A big stroke lands a
 * little beside what it was meant for, and a short second one puts that right. Between strokes the hand
 * rests, and small errors are left as they are.
 *
 * <p>Free of Minecraft types. Everything left to chance comes from the seed.
 */
public final class Gaze {
    /** How much of a hurry the hand is in, as a share of the time it would usually take. */
    public enum Pace {
        CALM(1, 50), BRISK(0.75, 50), URGENT(0.5, 70);
        final double share;
        /** The furthest the hand gets in a tick, in degrees. */
        final double most;
        Pace(double share, double most) { this.share = share; this.most = most; }
    }

    /**
     * Where to look.
     *
     * @param slack how far off, in degrees, is near enough to leave the hand at rest
     */
    public record Want(float yaw, float pitch, float slack, Pace pace) {
        public Want {
            if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || !Float.isFinite(slack) || slack < 0 || pace == null) throw new IllegalArgumentException("Nowhere to look");
            pitch = Math.clamp(pitch, -90, 90);
        }
    }

    public record View(float yaw, float pitch) { }

    /** From the recordings: ticks for a turn of so many degrees are this many, and this many more for each doubling. */
    private static final double SHORTEST = -1.2, DOUBLING = 1.67;
    /** How far beside the mark a stroke lands, as a share of its length, and at the most in degrees. */
    private static final double MISS = 0.035, FURTHEST_MISS = 2.5;
    /** How much faster the middle of a smooth stroke is than all of it on average. */
    private static final double PEAK = 1.875;

    private final SplittableRandom chance;
    /** Speed and its change, in degrees a tick, for yaw and pitch. */
    private double yawSpeed, pitchSpeed, yawPush, pitchPush;
    /** Ticks left of the stroke, 0 while at rest, and how far from the mark it is going to land. */
    private int left;
    private double missYaw, missPitch;
    /** Where the hand left the view. Somewhere else now means that somebody else has moved it. */
    private float lastYaw = Float.NaN, lastPitch = Float.NaN;

    public Gaze(long seed) { chance = new SplittableRandom(seed); }

    private Gaze(Gaze other) {
        chance = null;
        yawSpeed = other.yawSpeed; pitchSpeed = other.pitchSpeed; yawPush = other.yawPush; pitchPush = other.pitchPush;
        left = other.left; missYaw = other.missYaw; missPitch = other.missPitch;
        lastYaw = other.lastYaw; lastPitch = other.lastPitch;
    }

    /** Whether the hand is still. */
    public boolean resting() { return left == 0; }

    /** Lets go: the next turn starts from standing still. */
    public void rest() {
        left = 0;
        yawSpeed = pitchSpeed = yawPush = pitchPush = 0;
        lastYaw = lastPitch = Float.NaN;
    }

    /** How long a turn usually takes, in ticks. */
    public static double ticks(double degrees) { return Math.max(2, SHORTEST + DOUBLING * Math.log(Math.max(degrees, 1)) / Math.log(2)); }

    /** Where the next {@link #step} would leave the view, near enough. Changes nothing. */
    public View peek(float yaw, float pitch, Want want) { return new Gaze(this).step(yaw, pitch, want); }

    /** One tick. */
    public View step(float yaw, float pitch, Want want) {
        if (lastYaw != yaw || lastPitch != pitch) rest();
        double toYaw = TargetSelection.wrapDegrees(want.yaw() - yaw), toPitch = want.pitch() - pitch;
        // Whether it is there goes by what the eye sees, as it does for whoever waits for it. By two measures, both could wait for the other.
        double off = RotationMath.apart(yaw, pitch, want.yaw(), want.pitch());
        // How long it takes goes by the way of the hand. Looking up at the sky it has as far to go for half a turn as ever.
        double hand = Math.hypot(toYaw, toPitch);
        if (left == 0) {
            if (off <= Math.max(want.slack(), 0.05)) { lastYaw = yaw; lastPitch = pitch; return new View(yaw, pitch); }
            begin(hand, want);
        } else if (want.pace() == Pace.URGENT) left = Math.min(left, Math.max(2, (int) Math.round(ticks(hand) * Pace.URGENT.share)));
        else {
            // A mark that keeps running away takes longer to catch than was thought when setting out. What counts is the way
            // to where the stroke lands: measured to the mark itself, one that lands beside it would never come to an end.
            double ahead = ticks(Math.hypot(toYaw + missYaw, toPitch + missPitch)) * want.pace().share;
            if (ahead > left * 2 + 2) left = (int) Math.round(ahead);
        }

        double nextYaw, nextPitch, way = Math.hypot(toYaw + missYaw, toPitch + missPitch);
        // The end of a stroke is no time to do all of another one in, when the mark has jumped somewhere else meanwhile.
        if (left <= 1 && way > want.pace().most / PEAK) left = (int) Math.ceil(way * PEAK / want.pace().most);
        if (left <= 1) {
            nextYaw = toYaw + missYaw;
            nextPitch = toPitch + missPitch;
            left = 0;
            yawSpeed = pitchSpeed = yawPush = pitchPush = 0;
        } else {
            double[] sideways = stroke(toYaw + missYaw, yawSpeed, yawPush, left), upright = stroke(toPitch + missPitch, pitchSpeed, pitchPush, left);
            nextYaw = sideways[0]; yawSpeed = sideways[1]; yawPush = sideways[2];
            nextPitch = upright[0]; pitchSpeed = upright[1]; pitchPush = upright[2];
            left--;
            double turned = Math.hypot(nextYaw, nextPitch);
            if (turned > want.pace().most) {
                // As fast as it goes, and for as long as it takes.
                double less = want.pace().most / turned;
                nextYaw *= less; nextPitch *= less;
                yawSpeed = nextYaw; pitchSpeed = nextPitch;
                yawPush = pitchPush = 0;
                left = Math.max(left, (int) Math.ceil((way - want.pace().most) * PEAK / want.pace().most));
            }
        }
        lastYaw = yaw + (float) nextYaw;
        lastPitch = Math.clamp(pitch + (float) nextPitch, -90, 90);
        return new View(lastYaw, lastPitch);
    }

    private void begin(double hand, Want want) {
        // The middle half of the people measured took between four fifths and one and a third of the usual time.
        double mood = chance == null ? 1 : Math.exp(gauss() * 0.2);
        left = Math.max((int) Math.ceil(hand * PEAK / want.pace().most), Math.max(2, (int) Math.round(ticks(hand) * want.pace().share * Math.clamp(mood, 0.7, 1.5))));
        double miss = Math.min(hand * MISS, FURTHEST_MISS);
        // Not so far that a small correction needs correcting.
        boolean aims = chance != null && hand > Math.max(4, want.slack() * 4);
        missYaw = aims ? gauss() * miss : 0;
        missPitch = aims ? gauss() * miss * 0.6 : 0;
    }

    private double gauss() { return Math.clamp(chance.nextGaussian(), -2.5, 2.5); }

    /**
     * The next tick of the smoothest way to be at rest a distance away after so many ticks, given the speed there
     * is and how it is changing. Asked again every tick, it follows a mark that moves without ever jerking.
     */
    private static double[] stroke(double way, double speed, double push, int ticks) {
        double t = ticks, a = push / 2;
        double rest = way - speed * t - a * t * t, slow = -speed - push * t, still = -push;
        double c3 = (10 * rest - 4 * slow * t + still * t * t / 2) / (t * t * t);
        double c4 = (-15 * rest + 7 * slow * t - still * t * t) / (t * t * t * t);
        double c5 = (6 * rest - 3 * slow * t + still * t * t / 2) / (t * t * t * t * t);
        return new double[] { speed + a + c3 + c4 + c5, speed + push + 3 * c3 + 4 * c4 + 5 * c5, push + 6 * c3 + 12 * c4 + 20 * c5 };
    }
}
