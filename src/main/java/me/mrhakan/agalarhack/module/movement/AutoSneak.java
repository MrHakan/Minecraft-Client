package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;

/** Holds the sneak key, or only while standing still. */
public final class AutoSneak extends Module {
    public AutoSneak() { super("AutoSneak", Category.MOVEMENT, "Holds sneak for you"); }

    @Override public void selfSettings() {
        addBooleanSetting("onlyStanding", false, "Let go while you are walking");
        addBooleanSetting("whileFlying", false, "Also hold it while flying, which descends");
    }

    @Override public void onUpdate() {
        if (mc.player == null || mc.player.getAbilities().flying && !getBooleanSetting("whileFlying", false)) return;
        var move = mc.player.input.getMoveVector();
        if (getBooleanSetting("onlyStanding", false) && (move.x != 0 || move.y != 0)) return;
        PlayerInputOverrides.hold(PlayerInputOverrides.Key.SNEAK);
    }
}
