package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.world.phys.Vec3;

/** Treats a wall being walked into as something to climb. */
public final class Spider extends Module {
    public Spider() { super("Spider", Category.MOVEMENT, "Climb any wall by walking into it"); }

    @Override public void selfSettings() {
        addNumberSetting("speed", 0.2, 0.05, 0.6, "Blocks a tick upwards; a ladder is about 0.12");
    }

    @Override public void onUpdate() {
        if (mc.player == null || !mc.player.horizontalCollision || mc.player.isInWater() || mc.player.isShiftKeyDown()
                || !mc.player.input.hasForwardImpulse()) return;
        Vec3 motion = mc.player.getDeltaMovement();
        double speed = getNumberSetting("speed", 0.2);
        if (motion.y < speed) mc.player.setDeltaMovement(motion.x, speed, motion.z);
    }
}
