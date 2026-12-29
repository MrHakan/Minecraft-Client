package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.world.phys.Vec3;

/** Catches a fall below the lowest block, where the only thing left to land on is death. */
public final class AntiVoid extends Module {
    public AntiVoid() { super("AntiVoid", Category.MOVEMENT, "Stops you falling out of the world. With hover, a server that does not allow flying kicks you after about four seconds"); }

    @Override public void selfSettings() {
        addNumberSetting("depth", 4, 0, 60, "How far below the lowest block to catch the fall");
        addChoiceSetting("action", "hover", "Hang there, or drift back up again and again. A server that does not allow flying kicks you after about four seconds of hanging there", "hover", "rise");
    }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.player.getAbilities().flying || mc.player.isFallFlying()) return;
        Vec3 motion = mc.player.getDeltaMovement();
        if (mc.player.getY() > mc.level.getMinY() - getNumberSetting("depth", 4) || motion.y > 0.4) return;
        mc.player.setDeltaMovement(motion.x, getStringSetting("action", "hover").equals("rise") ? 0.4 : Math.max(0, motion.y), motion.z);
    }
}
