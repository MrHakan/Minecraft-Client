package me.mrhakan.agalarhack.module.world;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.BlockDigging;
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
    public Nuker() { super("Nuker", Category.WORLD, "Mines the blocks around you, nearest first"); }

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
        if (current == null) return;
        BlockDigging.dig(mc, current, WorldActions.faceTowards(current, mc.player.getEyePosition()));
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
    }
}
