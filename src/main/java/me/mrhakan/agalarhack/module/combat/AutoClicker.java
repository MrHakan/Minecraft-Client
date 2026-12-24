package me.mrhakan.agalarhack.module.combat;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.MeleeSwing;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Repeats the click you are already making.
 *
 * <p>It never picks a target or turns the camera: with the button up, or nothing under the crosshair,
 * it does nothing at all.
 */
public final class AutoClicker extends Module {
    public AutoClicker() { super("AutoClicker", Category.COMBAT, "Keeps attacking what the crosshair is on while you hold the attack button"); }

    private double due;

    @Override public void selfSettings() {
        addChoiceSetting("timing", "charged", "Wait for the attack to recharge, or click at a fixed rate", "charged", "rate");
        addNumberSetting("charge", 0.95, 0.1, 1, "How recharged the attack must be, for charged timing");
        addNumberSetting("clicksPerSecond", 8, 1, 20, "Clicks a second, for rate timing");
    }

    @Override public void onEnable() { due = 0; }

    @Override public void onUpdate() {
        if (mc.player == null || mc.gui.screen() != null || !mc.options.keyAttack.isDown()
                || !(mc.hitResult instanceof EntityHitResult hit) || !hit.getEntity().isAlive()) {
            due = 0;
            return;
        }
        if (getStringSetting("timing", "charged").equals("charged")) {
            if (mc.player.getAttackStrengthScale(0) >= getNumberSetting("charge", 0.95)) MeleeSwing.attack(mc, hit.getEntity());
            return;
        }
        // Whole ticks only, so 8 a second is 2 or 3 ticks apart and still comes out at 8.
        due += getNumberSetting("clicksPerSecond", 8) / 20;
        if (due < 1) return;
        due -= 1;
        MeleeSwing.attack(mc, hit.getEntity());
    }
}
