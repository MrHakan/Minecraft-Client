package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What modules that build, dig and farm have in common: which blocks are near, and how to use one. */
public final class WorldActions {
    private WorldActions() { }

    /** Every block position whose middle is within reach of a point, nearest first. */
    public static List<BlockPos> nearest(Vec3 from, double reach) {
        BlockPos middle = BlockPos.containing(from);
        int span = (int) Math.ceil(Math.clamp(reach, 0, 8));
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-span, -span, -span), middle.offset(span, span, span))) {
            if (Vec3.atCenterOf(pos).distanceToSqr(from) <= reach * reach) found.add(pos.immutable());
        }
        found.sort(Comparator.comparingDouble(pos -> Vec3.atCenterOf(pos).distanceToSqr(from)));
        return found;
    }

    /** The side of a block that faces a point, which is the side a player there would hit. */
    public static Direction faceTowards(BlockPos pos, Vec3 from) {
        Vec3 toward = from.subtract(Vec3.atCenterOf(pos));
        return Direction.getApproximateNearest(toward.x, toward.y, toward.z);
    }

    /** The click that would put a block here: on the side of a solid neighbour. Below first, then around. */
    public static BlockHitResult against(BlockGetter level, BlockPos place) {
        for (Direction side : new Direction[] { Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP }) {
            BlockPos neighbour = place.relative(side);
            var state = level.getBlockState(neighbour);
            if (state.canBeReplaced() || state.hasBlockEntity()) continue;
            Direction face = side.getOpposite();
            return new BlockHitResult(Vec3.atCenterOf(neighbour).relative(face, 0.5), face, neighbour, false);
        }
        return null;
    }

    /** A plain full cube: nothing that falls, opens, or would be missed if it were left behind. */
    public static boolean isBuildingBlock(Block block, BlockGetter level, BlockPos pos) {
        return !(block instanceof FallingBlock) && !(block instanceof EntityBlock)
                && block.defaultBlockState().isCollisionShapeFullBlock(level, pos);
    }

    /** Uses the held item on a block, and swings when vanilla would. */
    public static boolean use(Minecraft mc, BlockHitResult hit) { return use(mc, hit, InteractionHand.MAIN_HAND); }

    public static boolean use(Minecraft mc, BlockHitResult hit, InteractionHand hand) {
        if (mc.player == null || mc.gameMode == null) return false;
        InteractionResult result = mc.gameMode.useItemOn(mc.player, hand, hit);
        if (!result.consumesAction()) return false;
        mc.player.swing(hand, mc.player.getItemInHand(hand).getInteractAnimation(), false);
        return true;
    }
}
