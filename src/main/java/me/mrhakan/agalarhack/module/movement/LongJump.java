package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.world.phys.Vec3;

/** Multiplies the forward speed at the moment of take-off. */
public final class LongJump extends Module {
    public LongJump() { super("LongJump", Category.MOVEMENT, "Jumps further"); }

    private boolean grounded;

    @Override public void selfSettings() {
        addNumberSetting("boost", 2.2, 1.05, 4, "Multiplies your speed as you take off");
        addNumberSetting("maximumSpeed", 1.2, 0.3, 3, "Never faster than this many blocks a tick");
    }

    @Override public void onEnable() { grounded = false; }

    @Override public void onUpdate() {
        if (mc.player == null) return;
        // The tick a jump leaves the ground: it was on the ground before, and is on its way up now.
        boolean took = grounded && !mc.player.onGround() && mc.player.getDeltaMovement().y > 0.2 && mc.player.input.keyPresses.jump();
        grounded = mc.player.onGround();
        if (!took || mc.player.isInWater() || mc.player.isInLava()) return;
        Vec3 motion = mc.player.getDeltaMovement();
        double speed = Math.hypot(motion.x, motion.z);
        if (speed < 0.05) return;
        double wanted = Math.max(speed, Math.min(speed * getNumberSetting("boost", 2.2), getNumberSetting("maximumSpeed", 1.2)));
        mc.player.setDeltaMovement(motion.x * wanted / speed, motion.y, motion.z * wanted / speed);
    }
}
