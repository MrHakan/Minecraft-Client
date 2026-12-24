package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.world.phys.Vec3;

/** The opposite of Step: no floating off an edge you meant to walk down. */
public final class ReverseStep extends Module {
    public ReverseStep() { super("ReverseStep", Category.MOVEMENT, "Drops straight down when you walk off a ledge"); }

    private boolean grounded;

    @Override public void selfSettings() {
        addNumberSetting("height", 3, 1, 10, "Only for drops up to this many blocks");
        addNumberSetting("speed", 1, 0.2, 3, "How fast to go down, in blocks a tick");
    }

    @Override public void onEnable() { grounded = false; }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null) return;
        boolean left = grounded && !mc.player.onGround() && mc.player.getDeltaMovement().y <= 0;
        grounded = mc.player.onGround();
        if (!left || mc.player.input.keyPresses.jump() || mc.player.isInWater() || mc.player.isInLava() || mc.player.onClimbable()
                || mc.player.getAbilities().flying || mc.player.isFallFlying()) return;
        var box = mc.player.getBoundingBox();
        double height = getNumberSetting("height", 3);
        if (mc.level.noCollision(mc.player, box.expandTowards(0, -height, 0))) return;
        Vec3 motion = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(motion.x, -getNumberSetting("speed", 1), motion.z);
    }
}
