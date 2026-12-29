package me.mrhakan.agalarhack.module.player;

import me.mrhakan.agalarhack.mixin.FramerateLimitTrackerAccessor;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.MeleeSwing;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;

/** Any key you press and any move of the mouse resets the timer: it only ever acts while you are away. */
public final class AntiAfk extends Module {
    public AntiAfk() { super("AntiAfk", Category.PLAYER, "Does something small now and then so the server does not kick you for being idle"); }

    private int idle, side = 1;
    private double x, z;
    private long input;

    @Override public void selfSettings() {
        addNumberSetting("interval", 45, 5, 600, "Seconds without a key, a button or the mouse before doing something");
        addBooleanSetting("turn", true, "Look a little to the side");
        addBooleanSetting("jump", true, "Jump once");
        addBooleanSetting("swing", false, "Swing your hand");
    }

    @Override public void onEnable() { idle = 0; }

    @Override public void onUpdate() {
        if (mc.player == null) return;
        long touched = ((FramerateLimitTrackerAccessor) mc.getFramerateLimitTracker()).agalarhack$getLatestInputTime();
        // A button that is held says nothing more after the first moment, and whoever digs on the spot is not away.
        boolean there = touched != input || mc.options.keyAttack.isDown() || mc.options.keyUse.isDown()
                || mc.player.distanceToSqr(x, mc.player.getY(), z) > 0.0004;
        input = touched;
        x = mc.player.getX();
        z = mc.player.getZ();
        if (there) idle = 0;
        else if (++idle >= getNumberSetting("interval", 45) * 20) {
            idle = 0;
            if (getBooleanSetting("turn", true)) mc.player.setYRot(mc.player.getYRot() + 12 * (side = -side));
            if (getBooleanSetting("jump", true)) PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP);
            if (getBooleanSetting("swing", false)) MeleeSwing.swing(mc);
        }
    }

    /** Ticks since the player was last there, for the game test. */
    public int idleTicks() { return idle; }
}
