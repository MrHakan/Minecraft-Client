package me.mrhakan.agalarhack.ui.components;

import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.ScreenTransition;
import me.mrhakan.agalarhack.services.ThemeService;

/** The one clock and one duration every transition in the interface uses. */
public final class UiMotion {
    /** Long enough that crossing a list to reach something does not flash a tooltip per row. */
    public static final java.time.Duration TOOLTIP_DELAY = java.time.Duration.ofMillis(500);

    private UiMotion() { }

    /** Monotonic, so a clock correction mid-transition cannot run it backwards. */
    public static long now() { return System.nanoTime() / 1_000_000L; }

    /** Zero when the theme or reduced motion says nothing should move. */
    public static long duration() {
        var theme = ClientServices.require(ThemeService.class).current();
        return ScreenTransition.duration(theme.motionEnabled(), theme.animationSpeed);
    }
}
