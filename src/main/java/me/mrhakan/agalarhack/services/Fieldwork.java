package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.services.nav.Goal;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What is ripe, what is bare, and one step of doing something about either. */
public final class Fieldwork {
    private Fieldwork() { }

    /** Something to be taken now that will be there again later, and comes off at one blow. */
    public static boolean ripe(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if (state.is(Blocks.NETHER_WART)) return state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
        // The one at the bottom is what the rest grows from.
        return state.is(Blocks.SUGAR_CANE) && level.getBlockState(pos.below()).is(Blocks.SUGAR_CANE) && !level.getBlockState(pos.below(2)).is(Blocks.SUGAR_CANE);
    }

    /** Ground with nothing on it that something could be planted on. */
    public static boolean bare(BlockGetter level, BlockPos ground) {
        BlockState state = level.getBlockState(ground);
        return (state.is(Blocks.FARMLAND) || state.is(Blocks.SOUL_SAND)) && level.getBlockState(ground.above()).isAir();
    }

    /** One of the sides of a water block that are farmland, to stand on, or null when none of them is. */
    public static Goal beside(BlockGetter level, BlockPos water, int which) {
        List<Goal> sides = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos at = water.relative(side);
            if (level.getBlockState(at).is(Blocks.FARMLAND)) sides.add(Goal.at(at.getX(), at.getY(), at.getZ()));
        }
        return sides.isEmpty() ? null : sides.get(which % sides.size());
    }

    public static boolean seed(BlockState ground, ItemStack stack) {
        return ground.is(Blocks.SOUL_SAND) ? stack.is(Items.NETHER_WART) : stack.getItem() instanceof BlockItem item && item.getBlock() instanceof CropBlock;
    }

    public static void harvest(Minecraft mc, BlockPos pos) {
        mc.gameMode.startDestroyBlock(pos, WorldActions.faceTowards(pos, mc.player.getEyePosition()));
        MeleeSwing.swing(mc);
    }

    /** False when there is nothing in the hotbar to plant here. */
    public static boolean plant(Minecraft mc, InventoryService inventory, String owner, BlockPos ground) {
        BlockState state = mc.level.getBlockState(ground);
        int slot = inventory.findHotbar(stack -> seed(state, stack));
        if (slot < 0 || !inventory.select(owner, 15, slot, false, true)) return false;
        double top = state.is(Blocks.SOUL_SAND) ? 0.375 : 0.4375;
        return WorldActions.use(mc, new BlockHitResult(Vec3.atCenterOf(ground).add(0, top, 0), Direction.UP, ground, false));
    }
}
