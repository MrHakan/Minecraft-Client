package me.mrhakan.agalarhack.skin;

/** What the strips of the HUD say, and in what colour. Numbers in and words out, for tests. */
final class HudFigures {
    static final int GREEN = 0xFF5CD63E, RED = 0xFFE0424A, YELLOW = 0xFFF8D31A, CYAN = 0xFF34BEDE, ORANGE = 0xFFE79A45, PALE = 0xFFF4F3EC, GREY = 0xFF9A9A98,
            SICK = 0xFFBECE30;

    /** What the player's health is like, worst first: only one of them shows. */
    enum Condition { WITHERED, POISONED, FROZEN, WELL }

    private HudFigures() { }

    /** "13/20", with what absorbs damage behind it. A number nobody could fit is left out rather than cut off. */
    static String of(int now, int most, int extra) {
        String more = extra > 0 ? "+" + extra : "";
        return (extra > 0 || most >= 1000 ? Integer.toString(now) : now + "/" + most) + more;
    }

    static int health(int now, int most, Condition condition) {
        return switch (condition) {
            case WITHERED -> GREY;
            case POISONED -> SICK;
            case FROZEN -> CYAN;
            case WELL -> low(now, most) ? RED : GREEN;
        };
    }

    /** Three hearts of ten, and six halves of any more or fewer than that. */
    static boolean low(int now, int most) { return now * 10 <= most * 3; }

    static int food(int now, boolean hungry) { return hungry ? SICK : now <= 6 ? RED : ORANGE; }

    /** Air as the ten bubbles the game shows it in. */
    static int air(int ticks, int most) { return most <= 0 ? 0 : Math.clamp((int) Math.ceil(ticks * 10.0 / most), 0, 10); }
}
