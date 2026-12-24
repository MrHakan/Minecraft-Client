package me.mrhakan.agalarhack.module.combat;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.BlockPlacer;
import me.mrhakan.agalarhack.services.combat.Walls;
import net.minecraft.world.phys.AABB;

/**
 * Walls the player's feet in with obsidian, so that no crystal can stand next to them.
 *
 * <p>Somebody at the edge of a block stands in two at once, or in four. All of them are walled in
 * together, which saves moving the player to the middle of one.
 */
public final class Surround extends Module {
    private final BlockPlacer placer = new BlockPlacer(this, "surround", 80);
    private double startY = Double.NaN;

    public Surround() { super("Surround", Category.COMBAT, "Puts obsidian around your feet against crystals"); }

    @Override public void selfSettings() {
        placer.settings();
        addBooleanSetting("floor", true, "Fill in what is missing below you as well");
        addBooleanSetting("offWhenMoved", true, "Switch off once you jump, fall or are pushed up");
    }

    @Override public void onEnable() { startY = Double.NaN; }
    @Override public void onDisable() { placer.release(); setDisplayName(null); }
    @Override public void onDisconnect() { onDisable(); }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) { placer.release(); return; }
        if (Double.isNaN(startY)) {
            if (!mc.player.onGround()) return;
            startY = mc.player.getY();
        }
        if (getBooleanSetting("offWhenMoved", true) && Math.abs(mc.player.getY() - startY) > 0.6) { setToggled(false); return; }
        AABB feet = mc.player.getBoundingBox();
        int missing = placer.fill(Walls.aroundFeet(feet.minX, feet.maxX, feet.minY, feet.minZ, feet.maxZ, getBooleanSetting("floor", true)), BlockPlacer::blastProof);
        setDisplayName(missing == 0 ? "Surround" : "Surround [" + missing + "]");
    }
}
