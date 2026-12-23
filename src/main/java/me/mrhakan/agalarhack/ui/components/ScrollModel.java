package me.mrhakan.agalarhack.ui.components;

import me.mrhakan.agalarhack.services.ScreenTransition;

/**
 * Which rows of a list are in view, and where the list is drawn while it glides there.
 *
 * <p>The list always comes to rest on a whole row. A row cut in half at the edge of a view is a
 * control that is half reachable, and at Minecraft's larger GUI scales a view may only hold three.
 *
 * <p>Free of Minecraft types so the clamping is tested directly.
 */
public final class ScrollModel {
    private int rows, visibleRows = 1, top;
    private double from;
    private long movedAt = Long.MIN_VALUE, duration;

    /** Called on every layout; keeps the position when it is still valid. */
    public void layout(int rows, int visibleRows) {
        this.rows = Math.max(0, rows);
        this.visibleRows = Math.max(1, visibleRows);
        top = Math.clamp(top, 0, maximum());
    }

    public int maximum() { return Math.max(0, rows - visibleRows); }
    public int top() { return top; }
    public int visibleRows() { return visibleRows; }
    public boolean scrollable() { return maximum() > 0; }

    /** @return true when the position changed */
    public boolean scrollTo(int row, long now, long duration) {
        int target = Math.clamp(row, 0, maximum());
        if (target == top) return false;
        from = position(now);
        top = target;
        movedAt = now;
        this.duration = duration;
        return true;
    }

    public boolean scrollBy(int amount, long now, long duration) { return scrollTo(top + amount, now, duration); }

    /** Scrolls the least that brings a row into view. */
    public boolean reveal(int row, long now, long duration) {
        if (row < top) return scrollTo(row, now, duration);
        if (row >= top + visibleRows) return scrollTo(row - visibleRows + 1, now, duration);
        return false;
    }

    /** Back to the top without gliding, for a list whose contents just changed. */
    public void reset() {
        top = 0;
        movedAt = Long.MIN_VALUE;
    }

    /** The first visible row, in fractions of a row while moving. */
    public double position(long now) {
        if (movedAt == Long.MIN_VALUE) return top;
        double progress = ScreenTransition.progress(now - movedAt, duration);
        return progress >= 1 ? top : ScreenTransition.between(from, top, progress);
    }

    /** @return the scrollbar thumb's offset and length within a track, or null when nothing scrolls */
    public int[] thumb(int track, int minimum, long now) {
        if (!scrollable() || track <= 0) return null;
        int length = Math.clamp((long) track * visibleRows / rows, Math.min(minimum, track), track);
        return new int[] { (int) Math.round((track - length) * position(now) / maximum()), length };
    }

    /** The row whose thumb would sit under a point in the track. */
    public int rowAt(double offset, int track, int minimum) {
        int[] thumb = thumb(track, minimum, Long.MAX_VALUE);
        if (thumb == null || track <= thumb[1]) return 0;
        return (int) Math.round((offset - thumb[1] / 2.0) / (track - thumb[1]) * maximum());
    }
}
