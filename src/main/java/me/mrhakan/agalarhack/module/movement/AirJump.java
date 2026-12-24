package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;

/** Another jump for each press of the jump key while airborne. */
public final class AirJump extends Module {
    public AirJump() { super("AirJump", Category.MOVEMENT, "Jump again in mid-air"); }

    private boolean held, grounded;
    private int used;

    @Override public void selfSettings() {
        addNumberSetting("jumps", 1, 1, 10, "Extra jumps before you have to land");
        addBooleanSetting("unlimited", false, "Never run out");
    }

    @Override public void onEnable() { held = true; grounded = true; used = 0; }

    @Override public void onUpdate() {
        if (mc.player == null) return;
        boolean down = mc.gui.screen() == null && mc.options.keyJump.isDown();
        // The press that leaves the ground is seen here with the player already in the air. It is an ordinary jump.
        boolean fromGround = grounded;
        grounded = mc.player.onGround() || mc.player.onClimbable() || mc.player.isInWater();
        if (grounded) used = 0;
        else if (down && !held && !fromGround && !mc.player.getAbilities().flying && !mc.player.isFallFlying()
                && (getBooleanSetting("unlimited", false) || used < getNumberSetting("jumps", 1))) {
            used++;
            mc.player.jumpFromGround();
        }
        held = down;
    }
}
