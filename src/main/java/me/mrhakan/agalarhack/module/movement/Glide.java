package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.world.phys.Vec3;

/** Caps the falling speed. Sneak to drop normally. */
public final class Glide extends Module {
    public Glide() { super("Glide", Category.MOVEMENT, "Falls slowly instead of dropping"); }

    @Override public void selfSettings() {
        addNumberSetting("fallSpeed", 0.12, 0.01, 0.6, "Blocks a tick; a normal fall passes 1 within two seconds");
        addNumberSetting("minimumDrop", 0, 0, 20, "Only start after falling this many blocks");
    }

    @Override public void onUpdate() {
        if (mc.player == null || mc.player.onGround() || mc.player.isInWater() || mc.player.isInLava() || mc.player.onClimbable()
                || mc.player.isFallFlying() || mc.player.getAbilities().flying || mc.player.isShiftKeyDown()
                || mc.player.fallDistance < getNumberSetting("minimumDrop", 0)) return;
        Vec3 motion = mc.player.getDeltaMovement();
        double limit = -getNumberSetting("fallSpeed", 0.12);
        if (motion.y < limit) mc.player.setDeltaMovement(motion.x, limit, motion.z);
    }
}
