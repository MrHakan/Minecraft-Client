package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;

/** Keeps a sprint hopping, which is faster than running it. */
public final class BunnyHop extends Module {
    public BunnyHop() { super("BunnyHop", Category.MOVEMENT, "Jumps the moment you land while you are moving"); }

    @Override public void selfSettings() {
        addBooleanSetting("sprint", true, "Hold sprint as well");
        addBooleanSetting("whileSneaking", false, "Keep hopping while sneaking");
    }

    @Override public void onUpdate() {
        if (mc.player == null || mc.player.isInWater() || mc.player.isInLava() || mc.player.onClimbable()
                || mc.player.isShiftKeyDown() && !getBooleanSetting("whileSneaking", false)) return;
        var move = mc.player.input.getMoveVector();
        if (move.x == 0 && move.y == 0) return;
        if (getBooleanSetting("sprint", true) && move.y > 0) PlayerInputOverrides.hold(PlayerInputOverrides.Key.SPRINT);
        if (mc.player.onGround()) PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP);
    }
}
