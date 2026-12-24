package me.mrhakan.agalarhack.services.nav;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import static me.mrhakan.agalarhack.services.nav.Terrain.*;

/** Turns a block state into the flags of {@link Terrain}. Worked out once per state and remembered. */
final class BlockTraits {
    /** Somebody put it there. Kept unless the player says otherwise. */
    static final int BUILT = 1 << 20;
    /** Stepping in takes you to another dimension. */
    static final int PORTAL = 1 << 21;
    /** Water beside farmland. Not a trait of the block but of where it is; see {@link LiveTerrain}. */
    static final int WATERS_FIELD = 1 << 22;
    private static final int KNOWN = 1 << 30;

    /** What the world is made of before anyone builds in it. Anything else is taken to be somebody's. */
    private static final List<TagKey<Block>> NATURAL = List.of(BlockTags.BASE_STONE_OVERWORLD, BlockTags.BASE_STONE_NETHER,
            BlockTags.STONE_ORE_REPLACEABLES, BlockTags.DEEPSLATE_ORE_REPLACEABLES, BlockTags.SUBSTRATE_OVERWORLD, BlockTags.DIRT,
            BlockTags.GRASS_BLOCKS, BlockTags.MUD, BlockTags.MOSS_BLOCKS, BlockTags.SAND, BlockTags.LEAVES, BlockTags.OVERWORLD_NATURAL_LOGS,
            BlockTags.ICE, BlockTags.SNOW, BlockTags.BADLANDS_TERRACOTTA, BlockTags.NYLIUM, BlockTags.WART_BLOCKS, BlockTags.ORES,
            BlockTags.CORAL_BLOCKS, BlockTags.CORALS, BlockTags.SPELEOTHEMS, BlockTags.SCULK_REPLACEABLE, BlockTags.REPLACEABLE);
    private static final Set<Block> ALSO_NATURAL = Set.of(Blocks.GRAVEL, Blocks.CLAY, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE,
            Blocks.COBBLED_DEEPSLATE, Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.OBSIDIAN, Blocks.MAGMA_BLOCK, Blocks.GLOWSTONE,
            Blocks.END_STONE, Blocks.SMOOTH_BASALT, Blocks.CALCITE, Blocks.AMETHYST_BLOCK, Blocks.DRIPSTONE_BLOCK, Blocks.SOUL_SAND,
            Blocks.SOUL_SOIL, Blocks.DIRT_PATH, Blocks.SCULK, Blocks.CRIMSON_STEM, Blocks.WARPED_STEM, Blocks.SHROOMLIGHT,
            Blocks.BROWN_MUSHROOM_BLOCK, Blocks.RED_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM, Blocks.SULFUR, Blocks.CINNABAR,
            Blocks.MANGROVE_ROOTS, Blocks.MUDDY_MANGROVE_ROOTS);

    private static int[] known = new int[0];

    private BlockTraits() { }

    static int of(BlockState state) {
        int id = Block.getId(state);
        if (id >= known.length) known = Arrays.copyOf(known, Math.max(id + 1, Block.BLOCK_STATE_REGISTRY.size()));
        int traits = known[id];
        if (traits == 0) known[id] = traits = read(state) | KNOWN;
        return traits & ~KNOWN;
    }

    /** Tags arrive from the server, so what was worked out under one server's is not kept for the next. */
    static void forget() { known = new int[0]; }

    private static int read(BlockState state) {
        Block block = state.getBlock();
        int traits = 0;
        var fluid = state.getFluidState();
        if (fluid.is(FluidTags.LAVA)) traits |= LAVA;
        else if (!fluid.isEmpty()) traits |= WATER;
        if (state.canBeReplaced()) traits |= REPLACEABLE;
        if (block instanceof Fallable) traits |= FALLS;
        if (state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) < 0 || state.hasBlockEntity()) traits |= KEEP;
        if (block instanceof BaseFireBlock || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.COBWEB)
                || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.BUBBLE_COLUMN) || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY)) traits |= HURTS;
        if (state.is(Blocks.NETHER_PORTAL)) traits |= PORTAL | KEEP;
        if (state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(Blocks.POINTED_DRIPSTONE) || block instanceof CampfireBlock) traits |= HOT;
        if (state.is(Blocks.SOUL_SAND) || state.is(Blocks.HONEY_BLOCK)) traits |= SLOW;

        if (block instanceof DoorBlock door) {
            // The leaf lies across the way it faces while shut, and across the other way once open.
            boolean alongX = state.getValue(DoorBlock.FACING).getAxis() == Direction.Axis.X;
            traits |= alongX != state.getValue(DoorBlock.OPEN) ? SHUT_X : SHUT_Z;
            if (door.type().canOpenByHand()) traits |= OPENS;
            return traits | BUILT;
        }
        if (block instanceof FenceGateBlock) return traits | BUILT | (state.getValue(FenceGateBlock.OPEN) ? 0 : SHUT_X | SHUT_Z | OPENS);
        if (state.is(BlockTags.CLIMBABLE) && !state.is(Blocks.SCAFFOLDING)) return traits | CLIMB;

        var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (shape.isEmpty()) return traits;
        if (!natural(state)) traits |= BUILT;
        AABB box = shape.bounds();
        // Something thinner than the player is neither a floor nor a way through.
        if (box.minX > 0.26 || box.minZ > 0.26 || box.maxX < 0.74 || box.maxZ < 0.74) return traits | OBSTACLE | FULL;
        int top = Math.clamp(Math.round(box.maxY * 16), 1, TOP);
        // Hanging in the upper half: no room to stand in, and as good as whole to stand on.
        return traits | (box.minY > 0.01 && top < FULL ? FULL | OBSTACLE : top);
    }

    private static boolean natural(BlockState state) {
        for (TagKey<Block> tag : NATURAL) if (state.is(tag)) return true;
        return ALSO_NATURAL.contains(state.getBlock()) || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_ore")
                || state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) == 0;
    }
}
