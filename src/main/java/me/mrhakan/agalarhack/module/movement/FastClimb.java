package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.world.phys.Vec3;

/** Raises the climbing speed vanilla caps at 0.2 blocks a tick. */
public final class FastClimb extends Module {
    public FastClimb() { super("FastClimb", Category.MOVEMENT, "Climbs ladders, vines and scaffolding faster"); }

    @Override public void selfSettings() {
        addNumberSetting("speed", 0.29, 0.12, 0.6, "Blocks a tick on the way up; vanilla is about 0.12");
        addBooleanSetting("down", true, "Also slide down faster while looking down");
    }

    @Override public void onUpdate() {
        if (mc.player == null || !mc.player.onClimbable()) return;
        Vec3 motion = mc.player.getDeltaMovement();
        double speed = getNumberSetting("speed", 0.29);
        if (mc.player.horizontalCollision && mc.player.input.getMoveVector().y > 0 || mc.player.input.keyPresses.jump()) {
            mc.player.setDeltaMovement(motion.x, speed, motion.z);
        } else if (getBooleanSetting("down", true) && !mc.player.onGround() && !mc.player.isShiftKeyDown() && mc.player.getXRot() > 60) {
            mc.player.setDeltaMovement(motion.x, -speed, motion.z);
        }
    }
}
