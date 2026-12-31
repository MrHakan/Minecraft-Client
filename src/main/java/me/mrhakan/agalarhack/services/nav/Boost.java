package me.mrhakan.agalarhack.services.nav;

/**
 * What the Speed module adds to somebody who runs, once a tick while the feet are on the ground. In one place, so that whoever thinks ahead goes by the
 * same as what then happens.
 *
 * @param times    by how much it multiplies the speed there is
 * @param most     how fast it makes anybody, in blocks a tick. It never slows anybody down to that
 * @param sneaking whether it does so for whoever crouches as well
 */
public record Boost(double times, double most, boolean sneaking) {
    public static final Boost NONE = new Boost(1, 0, false);

    /** What to multiply this speed by. */
    public double at(double speed) { return speed <= 0 ? 1 : Math.max(1, Math.min(times, most / speed)); }
}
