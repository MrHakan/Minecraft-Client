package me.mrhakan.agalarhack.module.combat;

import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.BlockPlacer;
import me.mrhakan.agalarhack.services.combat.Fighter;
import me.mrhakan.agalarhack.services.combat.Walls;
import net.minecraft.world.entity.LivingEntity;

/** Boxes the nearest target in with obsidian. */
public final class AutoTrap extends Module {
    private final Fighter fighter = new Fighter(this, "autotrap", 62);
    private final BlockPlacer placer = new BlockPlacer(this, "autotrap", 62);

    public AutoTrap() { super("AutoTrap", Category.COMBAT, "Boxes a target in with obsidian"); }

    @Override public void selfSettings() {
        fighter.settings(5, true);
        placer.settings();
        addChoiceSetting("shape", "head", "Around and above the head, the feet as well, or only a lid", "head", "full", "lid");
        addBooleanSetting("offWhenDone", false, "Switch off once the target is boxed in");
    }

    @Override public void onDisable() { placer.release(); setDisplayName(null); }
    @Override public void onDisconnect() { onDisable(); }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) { placer.release(); return; }
        List<LivingEntity> targets = fighter.targets(1);
        if (targets.isEmpty()) { placer.release(); setDisplayName(null); return; }
        LivingEntity target = targets.getFirst();
        AgalarHackClient.TARGET_TRACKER.set(target);
        setDisplayName("AutoTrap [" + target.getName().getString() + "]");
        int missing = placer.fill(Walls.box(target.blockPosition(), Math.max(1, (int) Math.ceil(target.getBbHeight() - 0.2)), getStringSetting("shape", "head")), BlockPlacer::blastProof);
        if (missing == 0 && getBooleanSetting("offWhenDone", false)) setToggled(false);
    }
}
