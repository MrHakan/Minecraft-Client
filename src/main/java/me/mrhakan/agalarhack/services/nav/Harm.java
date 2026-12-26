package me.mrhakan.agalarhack.services.nav;

/**
 * How much things hurt this player, in health points, before they have happened. The figures are the
 * game's own, and {@code HarmAuditTest} compares them with its code on every build.
 *
 * @param health     what there is to lose, hearts of absorption included
 * @param safeFall   the furthest fall that never hurts, in blocks. Jump boost makes it longer
 * @param fallFactor what the player's own nature makes of the damage from a fall
 * @param shielded   the share of a fall that boots, armour and potions take away, 0 to 1
 * @param fireproof  neither lava nor fire does anything
 * @param immortal   nothing does
 */
public record Harm(double health, double safeFall, double fallFactor, double shielded, boolean fireproof, boolean immortal) {
    /** Somebody in good health with nothing on. */
    public static final Harm BARE = new Harm(20, 3, 1, 0, false, false);
    /** Never to be spent on a short cut: enough to survive a creeper that was not seen coming, more or less. */
    static final double RESERVE = 8;
    /** How long it takes to heal a point on a full stomach, in ticks, and a little on top for the hunger. That is what a point is worth. */
    static final double PRICE = 90;
    /** Being in lava for the moment it takes to get out of it again, and burning afterwards. */
    static final double LAVA = 20, FIRE = 4, PRICK = 1, VOID = 1000;
    /** From the ground to the top of an ordinary jump. */
    static final double HOP = 1.2522;

    /**
     * What a fall does.
     *
     * @param distance from the highest point to where the feet come down
     * @param landing  the block they come down on
     */
    public double fall(double distance, int landing) {
        if (immortal || (landing & Terrain.WATER) != 0) return 0;
        // Rounded down, so the last fraction of a block is free. A fall of 3.9 blocks does not hurt.
        double raw = switch (Terrain.cushion(landing)) {
            case Terrain.HALVES_FALLS -> Math.floor((distance / 2 + 1e-6 - safeFall) * fallFactor);
            case Terrain.SOFT -> Math.floor((distance + 1e-6 - safeFall) * 0.2F * fallFactor);
            case Terrain.BOUNCY -> 0;
            default -> Math.floor((distance + 1e-6 - safeFall) * fallFactor);
        };
        return raw <= 0 ? 0 : raw * (1 - shielded);
    }

    /** Whether this much can be taken without it getting dangerous. */
    public boolean affords(double harm) { return harm <= 0 || health - harm >= RESERVE; }

    /** What it costs in ticks to be hurt this much; infinite when it is too much. */
    public double price(double harm) { return harm <= 0 ? 0 : affords(harm) ? harm * PRICE : Double.POSITIVE_INFINITY; }

    /** What the protection of enchantments leaves out, by the rule of the game: four in a hundred for each point, twenty points at the most. */
    static double absorbed(double points) { return Math.clamp(points, 0, 20) / 25; }
}
