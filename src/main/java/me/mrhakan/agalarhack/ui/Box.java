package me.mrhakan.agalarhack.ui;

/** A rectangle in GUI pixels. */
public record Box(int x, int y, int width, int height) {
    public int right() { return x + width; }
    public int bottom() { return y + height; }

    public boolean contains(double px, double py) {
        return px >= x && px < right() && py >= y && py < bottom();
    }

    /** Centres a window of at most the wanted size, keeping a margin that gives way on small screens. */
    public static Box centred(int screenWidth, int screenHeight, int wantedWidth, int wantedHeight) {
        int margin = Math.min(screenWidth, screenHeight) < 260 ? 4 : 12;
        int width = Math.max(1, Math.min(wantedWidth, screenWidth - margin * 2));
        int height = Math.max(1, Math.min(wantedHeight, screenHeight - margin * 2));
        return new Box((screenWidth - width) / 2, (screenHeight - height) / 2, width, height);
    }
}
