package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;

/** Holds jump while the player is in a fluid. Sneaking is still how to dive. */
public final class AutoSwim extends Module {
    public AutoSwim() { super("AutoSwim", Category.MOVEMENT, "Keeps you afloat in water and lava"); }

    @Override public void selfSettings() {
        addBooleanSetting("water", true, "Stay up in water");
        addBooleanSetting("lava", true, "Stay up in lava");
    }

    @Override public void onUpdate() {
        if (mc.player == null || mc.player.input.keyPresses.shift() || mc.player.isSwimming()) return;
        if (mc.player.isInWater() && getBooleanSetting("water", true) || mc.player.isInLava() && getBooleanSetting("lava", true)) {
            PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP);
        }
    }
}
