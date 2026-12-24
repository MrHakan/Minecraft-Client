package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.world.phys.Vec3;

/** Adds to the take-off speed of a jump. The fall from it is as long as it looks. */
public final class HighJump extends Module {
    public HighJump() { super("HighJump", Category.MOVEMENT, "Jumps higher"); }

    private boolean grounded;

    @Override public void selfSettings() {
        addNumberSetting("boost", 0.2, 0.05, 1.5, "Added to the take-off speed; a normal jump is 0.42");
    }

    @Override public void onEnable() { grounded = false; }

    @Override public void onUpdate() {
        if (mc.player == null) return;
        // The tick a jump leaves the ground: it was on the ground before, and is on its way up now.
        boolean took = grounded && !mc.player.onGround() && mc.player.getDeltaMovement().y > 0.2 && mc.player.input.keyPresses.jump();
        grounded = mc.player.onGround();
        if (!took || mc.player.isInWater() || mc.player.isInLava()) return;
        Vec3 motion = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(motion.x, motion.y + getNumberSetting("boost", 0.2), motion.z);
    }
}
