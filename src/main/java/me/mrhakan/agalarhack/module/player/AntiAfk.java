package me.mrhakan.agalarhack.module.player;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.MeleeSwing;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;

/** Any key you press resets the timer: it only ever acts while you are away. */
public final class AntiAfk extends Module {
    public AntiAfk() { super("AntiAfk", Category.PLAYER, "Does something small now and then so the server does not kick you for being idle"); }

    private int idle;
    private double x, y, z;

    @Override public void selfSettings() {
        addNumberSetting("interval", 45, 5, 600, "Seconds of no movement before doing something");
        addBooleanSetting("turn", true, "Look a little to the side");
        addBooleanSetting("jump", true, "Jump once");
        addBooleanSetting("swing", false, "Swing your hand");
    }

    @Override public void onEnable() { idle = 0; }

    @Override public void onUpdate() {
        if (mc.player == null) return;
        boolean moved = mc.player.distanceToSqr(x, mc.player.getY(), z) > 0.0004;
        x = mc.player.getX();
        y = mc.player.getY();
        z = mc.player.getZ();
        if (moved) idle = 0;
        else if (++idle >= getNumberSetting("interval", 45) * 20) {
            idle = 0;
            if (getBooleanSetting("turn", true)) mc.player.setYRot(mc.player.getYRot() + (mc.player.tickCount % 2 == 0 ? 12 : -12));
            if (getBooleanSetting("jump", true)) PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP);
            if (getBooleanSetting("swing", false)) MeleeSwing.swing(mc);
        }
    }

    /** Ticks since the player last moved, for the game test. */
    public int idleTicks() { return idle; }
}
