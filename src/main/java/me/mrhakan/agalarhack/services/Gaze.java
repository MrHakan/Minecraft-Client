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
 * <p>That smooth stroke is what the middle of many strokes looks like. Single ones are uneven: one is fastest at the start, the next near
 * its end, and some are much sharper than others. So every stroke gets a shape of its own when it begins, and is smooth in that.
 *
 * <p>Free of Minecraft types. Everything left to chance comes from the seed.
 */
public final class Gaze {
    /** How much of a hurry the hand is in, as a share of the time it would usually take. */
    public enum Pace {
        CALM(1, 40), BRISK(0.75, 40), URGENT(0.5, 70);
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

    /**
     * When a stroke is in the greatest hurry, how far that varies, how great it is on average and at the most, and for how much of the stroke.
     * Then how much longer strokes are than the law says, because it was measured on ticks fast enough to be seen and leaves out both ends, and
     * how far that varies. Fitted to the strokes of the people measured (STROKE_TIME, STROKE_PEAK and STROKE_MIDDLE in
     * {@code src/likeness}), both with marks that keep still and with
     * those of a walk of the navigator, played back. Fitted to one of the two alone, they are wrong for the other.
     */
    private static final double WHEN = 0.434, WHEN_SPREAD = 1.39, HURRY = 1.1, HURRY_MOST = 5, WIDE = 0.2035, LONGER = 1.3, MOOD = 0.158;
    /** That hurry is hardly ever nearer to either end than this, and the first tick does no more than this of the time: a hand is not at full speed at once. */
    private static final double SOONEST = 0.2275, MOST_AT_ONCE = 0.25;

    private final SplittableRandom chance;
    /** Speed and its change, in degrees a tick, for yaw and pitch. */
    private double yawSpeed, pitchSpeed, yawPush, pitchPush;
    /** Ticks left of the stroke, 0 while at rest, and how far from the mark it is going to land. */
    private int left;
    private double missYaw, missPitch;
    /** The shape of the stroke: for how many ticks it was meant, when the hand is in the greatest hurry, 0 to 1, and how great that is. */
    private int whole;
    private double when = 0.5, hurry;
    /** How far it was still to go after the last tick. More than that now means that the mark has moved away. */
    private double toGo;
    /** How far it turned in the last tick, and how much of that at the most the very last one does. */
    private double turned;
    /** How fast it was in the last tick, and how much faster it can get in one, in degrees. The shapes of strokes are left to chance, and one in a hundred did all but the whole turn at once. */
    private double speed;
    private static final double SUDDEN = 22;
    /** Whether this stroke has taken its moment longer already. It gets one. */
    private boolean eased;
    private static final double SLOWING = 0.396;
    /** Where the hand left the view. Somewhere else now means that somebody else has moved it. */
    private float lastYaw = Float.NaN, lastPitch = Float.NaN;

    public Gaze(long seed) { chance = new SplittableRandom(seed); }

    private Gaze(Gaze other) {
        chance = null;
        yawSpeed = other.yawSpeed; pitchSpeed = other.pitchSpeed; yawPush = other.yawPush; pitchPush = other.pitchPush;
        left = other.left; whole = other.whole; when = other.when; hurry = other.hurry; toGo = other.toGo; turned = other.turned; speed = other.speed; eased = other.eased; missYaw = other.missYaw; missPitch = other.missPitch;
        lastYaw = other.lastYaw; lastPitch = other.lastPitch;
    }

    /** Whether the hand is still. */
    public boolean resting() { return left == 0; }

    /** Lets go: the next turn starts from standing still. */
    public void rest() {
        left = 0;
        yawSpeed = pitchSpeed = yawPush = pitchPush = speed = 0;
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
            if (off <= Math.max(want.slack(), 0.05)) { lastYaw = yaw; lastPitch = pitch; speed = 0; return new View(yaw, pitch); }
            begin(hand, want);
        } else if (want.pace() == Pace.URGENT) left = Math.min(left, Math.max(2, (int) Math.round(ticks(hand) * Pace.URGENT.share)));
        else {
            // A mark that keeps running away takes longer to catch than was thought when setting out. What counts is the way
            // to where the stroke lands: measured to the mark itself, one that lands beside it would never come to an end.
            double away = Math.hypot(toYaw + missYaw, toPitch + missPitch), ahead = ticks(away) * want.pace().share;
            // One that begins slowly has as far to go late in its time, and is not late for that.
            if (away > toGo + 1 && ahead > left * 2 + 2) left = (int) Math.round(ahead);
        }

        double nextYaw, nextPitch, way = Math.hypot(toYaw + missYaw, toPitch + missPitch);
        // The end of a stroke is no time to do all of another one in, when the mark has jumped somewhere else meanwhile.
        if (left <= 1 && way > want.pace().most / PEAK) left = (int) Math.ceil(way * PEAK / want.pace().most);
        // Nor is it where a hand is fastest. When the mark has moved a little, it takes a moment longer to come to rest there.
        else if (left <= 1 && !eased && want.pace() != Pace.URGENT && way > 1 && way > turned * SLOWING) { left = way > turned ? 3 : 2; eased = true; }
        if (left <= 1) {
            nextYaw = toYaw + missYaw;
            nextPitch = toPitch + missPitch;
            left = 0;
            yawSpeed = pitchSpeed = yawPush = pitchPush = 0;
        } else {
            // The hand's own time goes faster where it hurries. In that the stroke is as smooth as ever.
            if (whole < left) whole = left;
            double now = haste(left), rest = 0;
            for (int i = left; i > 0; i--) rest += haste(i);
            // Nobody is under way at full speed in the first tick.
            if (left == whole) now = Math.min(now, rest * Math.max(MOST_AT_ONCE, 1.0 / left));
            double[] sideways = stroke(toYaw + missYaw, yawSpeed, yawPush, rest, now), upright = stroke(toPitch + missPitch, pitchSpeed, pitchPush, rest, now);
            nextYaw = sideways[0]; yawSpeed = sideways[1]; yawPush = sideways[2];
            nextPitch = upright[0]; pitchSpeed = upright[1]; pitchPush = upright[2];
            left--;
            double far = Math.hypot(nextYaw, nextPitch), top = want.pace() == Pace.URGENT ? want.pace().most : Math.min(want.pace().most, speed + SUDDEN);
            if (far > top) {
                // As fast as it goes, and for as long as it takes.
                double less = top / far;
                nextYaw *= less; nextPitch *= less;
                yawSpeed = nextYaw / now; pitchSpeed = nextPitch / now;
                yawPush = pitchPush = 0;
                left = Math.max(left, (int) Math.ceil((way - top) * PEAK / want.pace().most));
            }
        }
        turned = speed = Math.hypot(nextYaw, nextPitch);
        toGo = Math.hypot(toYaw + missYaw - nextYaw, toPitch + missPitch - nextPitch);
        lastYaw = yaw + (float) nextYaw;
        lastPitch = Math.clamp(pitch + (float) nextPitch, -90, 90);
        return new View(lastYaw, lastPitch);
    }

    private void begin(double hand, Want want) {
        double mood = chance == null ? 1 : LONGER * Math.exp(gauss() * MOOD);
        left = Math.max((int) Math.ceil(hand * PEAK / want.pace().most), Math.max(2, (int) Math.round(ticks(hand) * want.pace().share * Math.clamp(mood, 0.6, 1.9))));
        whole = left;
        turned = Double.MAX_VALUE;
        eased = false;
        when = chance == null ? 0.5 : Math.clamp(WHEN + chance.nextGaussian() * WHEN_SPREAD, SOONEST, 1 - SOONEST);
        hurry = chance == null ? 0 : HURRY * -Math.log(1 - chance.nextDouble());
        hurry = Math.min(hurry, HURRY_MOST);
        double miss = Math.min(hand * MISS, FURTHEST_MISS);
        // Not so far that a small correction needs correcting.
        boolean aims = chance != null && hand > Math.max(4, want.slack() * 4);
        missYaw = aims ? gauss() * miss : 0;
        missPitch = aims ? gauss() * miss * 0.6 : 0;
    }

    /** How much of its own time the hand gets through in the tick that has so many left after and with it. */
    private double haste(int left) {
        double off = ((whole - left + 0.5) / whole - when) / WIDE;
        return Math.exp(hurry * Math.exp(-off * off));
    }

    private double gauss() { return Math.clamp(chance.nextGaussian(), -2.5, 2.5); }

    /**
     * The next bit of the smoothest way to be at rest a distance away after so much time, given the speed there is and how it is
     * changing. Asked again every tick, it follows a mark that moves without ever jerking.
     */
    private static double[] stroke(double way, double speed, double push, double t, double now) {
        double a = push / 2, rest = way - speed * t - a * t * t, slow = -speed - push * t, still = -push;
        double c3 = (10 * rest - 4 * slow * t + still * t * t / 2) / (t * t * t);
        double c4 = (-15 * rest + 7 * slow * t - still * t * t) / (t * t * t * t);
        double c5 = (6 * rest - 3 * slow * t + still * t * t / 2) / (t * t * t * t * t);
        double n2 = now * now, n3 = n2 * now, n4 = n3 * now;
        return new double[] { speed * now + a * n2 + c3 * n3 + c4 * n4 + c5 * n4 * now, speed + push * now + 3 * c3 * n2 + 4 * c4 * n3 + 5 * c5 * n4, push + 6 * c3 * now + 12 * c4 * n2 + 20 * c5 * n3 };
    }
}
