package me.mrhakan.agalarhack.module.combat;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.BlockPlacer;
import me.mrhakan.agalarhack.services.WorldActions;
import me.mrhakan.agalarhack.services.combat.Fighter;
import me.mrhakan.agalarhack.services.combat.Holes;
import me.mrhakan.agalarhack.services.scanning.HoleDetector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Fills the safe holes near a target before it can get into one. */
public final class HoleFiller extends Module {
    private final Fighter fighter = new Fighter(this, "holefiller", 60);
    private final BlockPlacer placer = new BlockPlacer(this, "holefiller", 60);

    public HoleFiller() { super("HoleFiller", Category.COMBAT, "Fills safe holes near a target before it gets into them"); }

    @Override public void selfSettings() {
        fighter.settings(8, true);
        placer.settings();
        addNumberSetting("near", 3, 1, 8, "How close to the target a hole has to be");
        addBooleanSetting("unsafe", false, "Fill holes a crystal would open as well");
    }

    @Override public void onDisable() { placer.release(); }
    @Override public void onDisconnect() { onDisable(); }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) { placer.release(); return; }
        List<LivingEntity> targets = fighter.targets(3);
        if (targets.isEmpty()) { placer.release(); return; }
        double near = getNumberSetting("near", 3);
        List<BlockPos> holes = new ArrayList<>();
        for (BlockPos pos : WorldActions.nearest(mc.player.getEyePosition(), mc.player.blockInteractionRange())) {
            // The one the player is in, or about to step into, stays open.
            if (Vec3.atBottomCenterOf(pos).distanceTo(mc.player.position()) < 1.2) continue;
            if (targets.stream().noneMatch(target -> Vec3.atBottomCenterOf(pos).distanceTo(target.position()) <= near)) continue;
            HoleDetector.Hole hole = Holes.at(mc.level, pos.getX(), pos.getY(), pos.getZ());
            if (hole == HoleDetector.Hole.SAFE || hole == HoleDetector.Hole.UNSAFE && getBooleanSetting("unsafe", false)) holes.add(pos);
        }
        placer.fill(holes, BlockPlacer::blastProof);
    }
}
