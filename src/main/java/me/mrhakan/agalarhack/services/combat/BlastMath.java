package me.mrhakan.agalarhack.services.combat;

/**
 * What an explosion does to somebody, by vanilla's own sums, so that it is known before it happens.
 *
 * <p>Free of Minecraft types. {@link Blasts} reads the world and hands the numbers in.
 */
public final class BlastMath {
    private BlastMath() { }

    /** How strong each explosion is, in the units vanilla uses. TNT is a 4. */
    public static final float CRYSTAL = 6, ANCHOR = 5, BED = 5;

    public enum Difficulty { PEACEFUL, EASY, NORMAL, HARD }

    /**
     * Whatever softens the blow.
     *
     * @param resistance levels of the Resistance effect, 0 for none
     * @param protection enchantment points: two for each level of Blast Protection, one for each of Protection
     * @param difficulty what the world does to damage dealt to players, or null for anything that is not one
     */
    public record Body(float armor, float toughness, int resistance, int protection, Difficulty difficulty) { }

    /** Damage before anything softens it. Even somebody wholly behind a wall takes one point within reach of it. */
    public static float raw(double distance, float power, float exposure) {
        float across = power * 2;
        double far = distance / across;
        if (far > 1) return 0;
        double impact = (1 - far) * exposure;
        return (float) ((impact * impact + impact) / 2 * 7 * across + 1);
    }

    /** What is left of that by the time it reaches the health bar, absorption not counted. */
    public static float taken(float raw, Body body) {
        if (raw <= 0) return 0;
        float damage = raw;
        if (body.difficulty() != null) damage = switch (body.difficulty()) {
            case PEACEFUL -> 0;
            case EASY -> Math.min(damage / 2 + 1, damage);
            case NORMAL -> damage;
            case HARD -> damage * 1.5f;
        };
        float real = Math.clamp(body.armor() - damage / (2 + body.toughness() / 4), body.armor() * 0.2f, 20);
        damage *= 1 - real / 25;
        damage *= Math.max(0, 25 - body.resistance() * 5) / 25f;
        return damage * (1 - Math.clamp(body.protection(), 0, 20) / 25f);
    }

    /** What an explosion would do to both sides. */
    public record Trade(float target, float self) {
        /**
         * Whether to go through with it.
         *
         * @param least      the least it has to do to the target
         * @param mostToSelf the most it may do to the player
         * @param health     what the player has left, absorption included
         * @param spare      how much of that has to be left over
         */
        public boolean worth(double least, double mostToSelf, double health, double spare) {
            return target >= least && self <= mostToSelf && health - self > spare;
        }

        /** For choosing between several. Overkill counts for nothing, so among those that kill the cheapest wins. */
        public double score(double targetHealth) { return Math.min(target, targetHealth) * 2 - self; }
    }
}
