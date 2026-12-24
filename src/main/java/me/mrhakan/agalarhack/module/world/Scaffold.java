package me.mrhakan.agalarhack.module.world;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.WorldActions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Places blocks from the hotbar beneath the player.
 *
 * <p>Placed as if you had clicked the side of the block you came from, without turning the camera to
 * it. A server that checks where you are looking will refuse.
 */
public final class Scaffold extends Module {
    public Scaffold() { super("Scaffold", Category.WORLD, "Builds a floor under you as you walk"); }

    private static final String OWNER = "scaffold";

    @Override public void selfSettings() {
        addNumberSetting("ahead", 1, 0, 4, "Blocks to lay ahead of you");
        addBooleanSetting("tower", true, "Hold jump to build straight up");
        addBooleanSetting("safeWalk", true, "Do not walk off the edge while a block is still missing");
    }

    @Override public void onDisable() { service(InventoryService.class).release(OWNER); }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null || mc.player.getAbilities().flying) return;
        Vec3 motion = mc.player.getDeltaMovement();
        double speed = Math.hypot(motion.x, motion.z);
        BlockPos below = BlockPos.containing(mc.player.getX(), mc.player.getY() - 0.6, mc.player.getZ());
        if (!fill(below)) return;
        if (getBooleanSetting("tower", true) && mc.player.input.keyPresses.jump() && speed < 0.05 && motion.y < 0.1 && !mc.player.onGround()) {
            mc.player.setDeltaMovement(motion.x, 0.42, motion.z);
        }
        for (int step = 1; step <= getNumberSetting("ahead", 1) && speed > 0.03; step++) {
            if (!fill(BlockPos.containing(mc.player.getX() + motion.x / speed * step, below.getY() + 0.5, mc.player.getZ() + motion.z / speed * step))) return;
        }
    }

    /** @return true when there is a block there, now or already */
    private boolean fill(BlockPos pos) {
        if (!mc.level.getBlockState(pos).canBeReplaced()) return true;
        BlockHitResult hit = WorldActions.against(mc.level, pos);
        if (hit == null) return false;
        InventoryService inventory = service(InventoryService.class);
        int slot = inventory.findHotbar(stack -> stack.getItem() instanceof BlockItem item && WorldActions.isBuildingBlock(item.getBlock(), mc.level, pos));
        return slot >= 0 && inventory.select(OWNER, 25, slot, false, true) && WorldActions.use(mc, hit);
    }

    /** Asked by the edge mixin, the same way SafeWalk is. */
    public static boolean holdsEdge() {
        return AgalarHackClient.moduleManager != null && AgalarHackClient.moduleManager.getModule("Scaffold") instanceof Scaffold module
                && module.isToggled() && module.getBooleanSetting("safeWalk", true);
    }
}
