package me.mrhakan.agalarhack.services.builder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import me.mrhakan.agalarhack.mixin.BlockItemAccessor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Finds the click, and the way to face while clicking, that puts down exactly the block that is wanted.
 *
 * <p>Not by knowing about stairs and logs and pistons, but by asking the item what each click would
 * put there until one gives the right answer.
 */
final class Placing {
    private Placing() { }

    /**
     * @param turned whether it matters which way the player faces
     * @param sneak  whether the block clicked on would open or switch otherwise
     */
    record Click(BlockHitResult hit, float yaw, float pitch, boolean turned, boolean sneak) { }

    /** What a player decides by how they place a block. The rest comes from the blocks around it, or later. */
    private static final Set<String> CHOSEN = Set.of("facing", "axis", "half", "type", "rotation", "face", "hinge", "attachment", "orientation", "hanging", "vertical_direction", "part");

    /** Whether a block is what the plan says, as far as anybody can choose. */
    static boolean matches(BlockState wanted, BlockState there) {
        if (wanted.getBlock() != there.getBlock()) return false;
        // Which half of a double chest one is follows from the chests beside it.
        for (Property<?> property : wanted.getProperties()) if (property != BlockStateProperties.CHEST_TYPE && CHOSEN.contains(property.getName()) && !wanted.getValue(property).equals(there.getValue(property))) return false;
        return true;
    }

    private static final class Facing extends BlockPlaceContext {
        private final float yaw, pitch;
        private final boolean sneak;
        Facing(LocalPlayer player, ItemStack stack, BlockHitResult hit, float yaw, float pitch, boolean sneak) { super(player, InteractionHand.MAIN_HAND, stack, hit); this.yaw = yaw; this.pitch = pitch; this.sneak = sneak; }
        /** As if there were something to click on where there is nothing yet. */
        void suppose() { replaceClicked = false; }
        @Override public Direction getHorizontalDirection() { return Direction.fromYRot(yaw); }
        @Override public float getRotation() { return yaw; }
        @Override public Direction getNearestLookingDirection() { return pitch > 45 ? Direction.DOWN : pitch < -45 ? Direction.UP : getHorizontalDirection(); }
        @Override public Direction getNearestLookingVerticalDirection() { return pitch < 0 ? Direction.UP : Direction.DOWN; }
        @Override public Direction[] getNearestLookingDirections() {
            Direction ahead = getHorizontalDirection(), up = getNearestLookingVerticalDirection(), aside = ahead.getClockWise();
            Direction[] all = Math.abs(pitch) > 45 ? new Direction[] { up, ahead, aside, aside.getOpposite(), ahead.getOpposite(), up.getOpposite() }
                    : new Direction[] { ahead, up, aside, aside.getOpposite(), up.getOpposite(), ahead.getOpposite() };
            if (replaceClicked) return all;
            // The block that was clicked comes first, as it does for anybody.
            Direction clicked = getClickedFace().getOpposite();
            List<Direction> ordered = new ArrayList<>(List.of(all));
            ordered.remove(clicked);
            ordered.addFirst(clicked);
            return ordered.toArray(Direction[]::new);
        }
        @Override public boolean isSecondaryUseActive() { return sneak; }
    }

    /** Null when no click from anywhere would do it, which is mostly because there is nothing to click on yet. */
    static Click find(LocalPlayer player, ClientLevel level, BlockPos cell, BlockState wanted, ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem item)) return null;
        // The second half of a double slab goes onto the first.
        BlockState there = level.getBlockState(cell);
        if (wanted.hasProperty(BlockStateProperties.SLAB_TYPE) && wanted.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE) {
            if (there.getBlock() == wanted.getBlock() && there.getValue(BlockStateProperties.SLAB_TYPE) != SlabType.DOUBLE) {
                Direction open = there.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.BOTTOM ? Direction.UP : Direction.DOWN;
                return new Click(new BlockHitResult(Vec3.atCenterOf(cell), open, cell, true), player.getYRot(), 0, false, false);
            }
            wanted = wanted.setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM);
        }
        if (!there.canBeReplaced()) return null;
        // A side that can be seen before one that cannot.
        for (boolean seen : new boolean[] { true, false }) for (Direction side : SIDES) {
            BlockPos support = cell.relative(side);
            BlockState against = level.getBlockState(support);
            if (against.canBeReplaced() || against.getShape(level, support).isEmpty()) continue;
            Vec3 middle = Vec3.atCenterOf(support).relative(side, -0.5), eye = player.getEyePosition();
            if (seen == eye.subtract(middle).dot(Vec3.atLowerCornerOf(side.getUnitVec3i())) > 0 || eye.distanceTo(middle) > player.blockInteractionRange() - 0.4) continue;
            Click click = against(player, item, cell, side, wanted, stack, interactive(against.getBlock()), false);
            if (click != null) return click;
        }
        return null;
    }

    private static final Direction[] SIDES = { Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP };

    /** The click on the block at this side of the cell that would put the right thing in it. */
    private static Click against(LocalPlayer player, BlockItem item, BlockPos cell, Direction side, BlockState wanted, ItemStack stack, boolean sneak, boolean supposed) {
        boolean turns = wanted.getProperties().stream().anyMatch(property -> CHOSEN.contains(property.getName()));
        boolean sixteen = wanted.hasProperty(BlockStateProperties.ROTATION_16);
        float now = Direction.fromYRot(player.getYRot()).toYRot();
        BlockPos support = cell.relative(side);
        Direction face = side.getOpposite();
        Vec3 middle = Vec3.atCenterOf(support).relative(face, 0.5);
        for (Vec3 off : !turns ? MIDDLE : face.getAxis() == Direction.Axis.Y ? AROUND : UP_AND_DOWN)
            for (int turn = 0; turn < (sixteen ? 16 : turns ? 4 : 1); turn++) for (float pitch : turns && !sixteen ? new float[] { 0, 80, -80 } : new float[] { 0 }) {
                float yaw = now + turn * (sixteen ? 22.5f : 90);
                BlockHitResult hit = new BlockHitResult(middle.add(off), face, support, false);
                Facing context = new Facing(player, stack, hit, yaw, pitch, sneak);
                if (supposed) context.suppose();
                BlockState would = ((BlockItemAccessor) item).agalarhack$placementState(context);
                if (would != null && matches(wanted, would)) return new Click(hit, yaw, pitch, turns, sneak);
            }
        return null;
    }

    /** The empty cells beside this one that would do to click on if there were a block in them, as with a log that is to lie on its side. */
    static List<BlockPos> props(LocalPlayer player, ClientLevel level, BlockPos cell, BlockState wanted, ItemStack stack) {
        List<BlockPos> props = new ArrayList<>();
        if (!(stack.getItem() instanceof BlockItem item) || !level.getBlockState(cell).canBeReplaced()) return props;
        for (Direction side : SIDES) if (level.getBlockState(cell.relative(side)).canBeReplaced() && against(player, item, cell, side, wanted, stack, false, true) != null) props.add(cell.relative(side));
        return props;
    }

    private static final Vec3[] MIDDLE = { Vec3.ZERO }, UP_AND_DOWN = { new Vec3(0, -0.25, 0), new Vec3(0, 0.25, 0) },
            AROUND = { Vec3.ZERO, new Vec3(0.3, 0, 0), new Vec3(-0.3, 0, 0), new Vec3(0, 0, 0.3), new Vec3(0, 0, -0.3) };

    private static final Map<Class<?>, Boolean> INTERACTIVE = new ConcurrentHashMap<>();

    /** Whether using this block does something of its own, so that one has to sneak to build against it. */
    static boolean interactive(Block block) {
        return INTERACTIVE.computeIfAbsent(block.getClass(), kind -> {
            for (Class<?> at = kind; at != null && at != BlockBehaviour.class; at = at.getSuperclass())
                for (var method : at.getDeclaredMethods()) if (method.getName().equals("useWithoutItem") || method.getName().equals("useItemOn")) return true;
            return false;
        });
    }
}
