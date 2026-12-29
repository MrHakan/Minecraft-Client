package me.mrhakan.agalarhack.module.world;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.BlockDigging;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.WorldActions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Digs one block at a time, at the speed your tool allows.
 *
 * <p>One, because that is what the server can do: starting a second block abandons the first.
 */
public final class Nuker extends Module {
    private static final String OWNER = "nuker";
    /** Below AutoTool: whoever digs by hand as well has the tool for that. */
    private static final int PRIORITY = 20;
    /** A tool with no more uses than this left is kept, as AutoTool does. */
    private static final int SPARE = 5;

    public Nuker() { super("Nuker", Category.WORLD, "Mines the blocks around you, nearest first, with the best tool in the hotbar"); }

    private BlockPos current;

    @Override public void selfSettings() {
        addNumberSetting("range", 4, 1, 5, "How far to reach, in blocks");
        addChoiceSetting("shape", "level", "Everything, nothing below your feet, or only blocks like the one you look at", "all", "level", "matching");
        addBooleanSetting("skipStorage", true, "Never touch chests, barrels and other blocks that hold something");
    }

    @Override public void onDisable() { stop(); }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gameMode == null || mc.gui.screen() != null) {
            stop();
            return;
        }
        double range = Math.min(getNumberSetting("range", 4), mc.player.blockInteractionRange());
        if (current == null || !wanted(current) || Vec3.atCenterOf(current).distanceTo(mc.player.getEyePosition()) > range) {
            current = null;
            for (BlockPos pos : WorldActions.nearest(mc.player.getEyePosition(), range)) {
                if (!wanted(pos)) continue;
                current = pos;
                break;
            }
        }
        if (current == null) { service(InventoryService.class).release(OWNER); return; }
        takeTool(mc.level.getBlockState(current));
        BlockDigging.dig(mc, current, WorldActions.faceTowards(current, mc.player.getEyePosition()));
    }

    /** The best tool in the hotbar, unless what is in the hand is as good or is being eaten. */
    private void takeTool(BlockState state) {
        if (mc.player.getAbilities().instabuild || mc.player.isUsingItem()) return;
        InventoryService inventory = service(InventoryService.class);
        int held = inventory.selectedSlot(), best = inventory.findBestTool(state, SPARE);
        if (best < 0 || inventory.toolScore(best, state, SPARE) <= inventory.toolScore(held, state, SPARE)) best = held;
        // Asked for in every tick, or somebody else would have it in between.
        if (best != held || inventory.owns(OWNER)) inventory.select(OWNER, PRIORITY, best, false, true);
    }

    private boolean wanted(BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        if (state.isAir() || state.liquid() || !mc.player.isCreative() && state.getDestroySpeed(mc.level, pos) < 0) return false;
        if (getBooleanSetting("skipStorage", true) && state.hasBlockEntity()) return false;
        return switch (getStringSetting("shape", "level")) {
            case "all" -> true;
            case "matching" -> mc.hitResult instanceof BlockHitResult hit && mc.level.getBlockState(hit.getBlockPos()).is(state.getBlock());
            default -> pos.getY() >= mc.player.blockPosition().getY();
        };
    }

    private void stop() {
        if (current != null) BlockDigging.stop(mc);
        current = null;
        service(InventoryService.class).release(OWNER);
    }
}
