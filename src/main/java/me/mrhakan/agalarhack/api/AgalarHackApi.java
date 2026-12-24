package me.mrhakan.agalarhack.api;

/**
 * What an addon is allowed to assume about this client.
 *
 * <p>It is deliberately small: publishing an interface other people build against is the hardest
 * decision in this project to walk back, so what is published is the least that is useful rather than
 * everything that exists. Nothing internal is exposed through it — not the event bus, not the service
 * registry, not the scanner — because every one of those would be frozen the day an addon touched it.
 *
 * <p>Addons should ask {@link #supports(int)} with the version they were written for, and register
 * nothing when the answer is no.
 */
public final class AgalarHackApi {
    /**
     * Raised whenever something is added that an addon has to be able to ask for, or changed.
     *
     * <p>1 had modules and commands. 2 added events, HUD widgets and notifications, and took nothing
     * away.
     *
     * <p>Kept private on purpose. A {@code public static final int} is a compile-time constant, so
     * javac bakes its value into every addon that reads it — an addon built against version 1 would
     * compare the literal {@code 1} against the literal {@code 1} and pass its own version check no
     * matter which version of this client it was later dropped into. A method call cannot be
     * inlined that way, so {@link #version()} is the only way to ask.
     */
    private static final int VERSION = 2;
    /** The oldest version whose addons still run unchanged. */
    private static final int OLDEST = 1;

    /** The version of this surface, read at runtime. */
    public static int version() {
        return VERSION;
    }

    /** Whether an addon written for this version of the surface will find all it needs here. */
    public static boolean supports(int version) {
        return version >= OLDEST && version <= VERSION;
    }

    /**
     * The {@code fabric.mod.json} entrypoint key an addon declares itself under.
     *
     * <p>Safe to inline: an addon writes this into its own JSON as a literal anyway, and the key
     * cannot change without every existing addon's JSON needing an edit regardless.
     */
    public static final String ENTRYPOINT = "agalarhack";

    private AgalarHackApi() { }
}
