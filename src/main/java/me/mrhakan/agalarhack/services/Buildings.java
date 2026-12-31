package me.mrhakan.agalarhack.services;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import me.mrhakan.agalarhack.services.HouseRules.Cell;
import me.mrhakan.agalarhack.services.HouseRules.Look;
import me.mrhakan.agalarhack.services.HouseRules.What;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Asks {@link HouseRules} about the world the player is in: whether a log, a stone or a piece of ground is somebody's. */
public final class Buildings {
    private static final Set<Block> ALSO_LAID = Set.of(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLED_DEEPSLATE, Blocks.DIRT_PATH, Blocks.SANDSTONE, Blocks.RED_SANDSTONE,
            Blocks.REDSTONE_WIRE, Blocks.TRIPWIRE, Blocks.TRIPWIRE_HOOK, Blocks.REPEATER, Blocks.COMPARATOR);
    /** Of those, what hardly ever lies about by itself. The stone it is broken out of does. */
    private static final Set<Block> COBBLED = Set.of(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLED_DEEPSLATE, Blocks.DIRT_PATH);
    /** Grow or lie about in the wild, though the pathfinder is asked to walk around them. */
    private static final Set<Block> ALSO_WILD = Set.of(Blocks.BEE_NEST, Blocks.COCOA, Blocks.CREAKING_HEART, Blocks.BAMBOO, Blocks.PUMPKIN, Blocks.MELON, Blocks.CACTUS, Blocks.BIG_DRIPLEAF, Blocks.BIG_DRIPLEAF_STEM,
            Blocks.AZALEA, Blocks.FLOWERING_AZALEA, Blocks.CHORUS_PLANT, Blocks.CHORUS_FLOWER, Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER, Blocks.LARGE_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.SMALL_AMETHYST_BUD,
            Blocks.RAW_IRON_BLOCK, Blocks.RAW_COPPER_BLOCK, Blocks.BEDROCK, Blocks.TURTLE_EGG, Blocks.MOSS_CARPET, Blocks.PALE_MOSS_CARPET, Blocks.SMALL_DRIPLEAF, Blocks.MANGROVE_PROPAGULE,
            Blocks.SCULK_SENSOR, Blocks.SCULK_SHRIEKER, Blocks.SCULK_CATALYST, Blocks.INFESTED_STONE, Blocks.INFESTED_DEEPSLATE, Blocks.ANCIENT_DEBRIS, Blocks.BONE_BLOCK, Blocks.ICE_CRYSTAL, Blocks.POTENT_SULFUR);
    /** Taken for wild by the pathfinder, because they come off at a touch or are made of ice. */
    private static final Set<Block> ALSO_BUILT = Set.of(Blocks.TNT, Blocks.END_ROD, Blocks.SCAFFOLDING, Blocks.SLIME_BLOCK, Blocks.HONEY_BLOCK, Blocks.PACKED_ICE_BRICKS, Blocks.CHISELED_PACKED_ICE);

    static What what(BlockState state) {
        if (state.is(BlockTags.OVERWORLD_NATURAL_LOGS) || state.is(Blocks.CRIMSON_STEM) || state.is(Blocks.WARPED_STEM)) return What.LOG;
        if (state.getBlock() instanceof LeavesBlock) return state.getValue(LeavesBlock.PERSISTENT) ? What.BUILT : What.LEAVES;
        // What a stem in the Nether carries in place of leaves.
        if (state.is(BlockTags.WART_BLOCKS) || state.is(Blocks.SHROOMLIGHT)) return What.LEAVES;
        Block block = state.getBlock();
        if (ALSO_LAID.contains(block) || state.is(BlockTags.TERRACOTTA) || block instanceof BaseTorchBlock || block instanceof BaseRailBlock || block instanceof LadderBlock || block instanceof LeverBlock
                || state.is(BlockTags.BUTTONS) || state.is(BlockTags.PRESSURE_PLATES) || state.is(BlockTags.ALL_SIGNS) || state.is(BlockTags.BANNERS)) return What.LAID;
        if (ALSO_WILD.contains(block)) return What.GROUND;
        if (ALSO_BUILT.contains(block) || block instanceof FlowerPotBlock || !Navigator.isNatural(state)) return What.BUILT;
        return state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() ? What.OPEN : What.GROUND;
    }

    /** Cobblestone, and the path trodden by people. Where nothing lies on top of it, it is a wall, a yard or a road. */
    static boolean cobbled(BlockState state) { return COBBLED.contains(state.getBlock()); }

    /**
     * Whether something in the way of a building may be dug away: the hill and the trees on it, and not what may be somebody's.
     * In the depths water makes cobblestone out of lava, so there it says nothing.
     */
    boolean mayGo(BlockPos pos) {
        freshen();
        BlockState state = level.getBlockState(pos);
        if (!Navigator.isNatural(state) || kind(state) == What.LOG && holds(pos)) return false;
        if (!cobbled(state) || steps.test(pos)) return true;
        for (BlockPos above = pos.above(); above.getY() < pos.getY() + 32; above = above.above()) {
            BlockState there = level.getBlockState(above);
            if (!cobbled(there) && kind(there) != What.OPEN && kind(there) != What.LEAVES) return kind(there) != What.BUILT;
        }
        return false;
    }

    /** For how many ticks what was found out about a place is taken to be so still. */
    private static final int KEEPS = 100;

    private final Minecraft mc = Minecraft.getInstance();
    private final Predicate<BlockPos> ours, steps;
    private ClientLevel level;
    private long since;
    private What[] kinds = new What[0];
    /** Logs that have been judged, and where in each section something built stands. */
    private final Map<Cell, Boolean> judged = new HashMap<>();
    /** Logs that were a tree's once. They stay that when its leaves have been cut or have withered away. */
    private final Set<Cell> grown = new HashSet<>();
    private final Map<Long, long[]> built = new HashMap<>();

    /** @param ours what the asker has put up themselves, which says nothing about who else is here */
    public Buildings(Predicate<BlockPos> ours) { this(ours, pos -> false); }

    /** @param steps what the asker has put down only to get somewhere, and has no more use for */
    public Buildings(Predicate<BlockPos> ours, Predicate<BlockPos> steps) { this.ours = ours; this.steps = steps; }

    /** Whether this block is somebody's, or may be. Only asked about logs, stone and other ground. */
    public boolean holds(BlockPos pos) {
        freshen();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        BlockState state = level.getBlockState(pos);
        return switch (kind(state)) {
            case LOG -> !judge(x, y, z);
            case GROUND, LAID -> cobbled(state) || (ALSO_WILD.contains(state.getBlock()) ? look.builtWithin(x, y, z, HouseRules.BESIDE) : !HouseRules.ground(look, x, y, z));
            default -> true;
        };
    }

    private boolean judge(int x, int y, int z) {
        if (grown.contains(new Cell(x, y, z))) return true;
        Boolean known = judged.get(new Cell(x, y, z));
        if (known != null) return known;
        Set<Cell> logs = HouseRules.logs(look, x, y, z);
        boolean tree = HouseRules.tree(look, logs);
        // What holds for one log holds for the ones beside it. Those at the far end may hang together with something else.
        for (Cell log : logs) if (Math.abs(log.x() - x) <= 2 && Math.abs(log.z() - z) <= 2) {
            judged.put(log, tree);
            if (tree) grown.add(log);
        }
        return tree;
    }

    private void freshen() {
        long now = mc.level.getGameTime();
        if (level == mc.level && Math.abs(now - since) < KEEPS) return;
        // Tags come from the server, and with them what is natural.
        if (level != mc.level) kinds = new What[0];
        if (level != mc.level || grown.size() > 50_000) grown.clear();
        level = mc.level;
        since = now;
        judged.clear();
        built.clear();
    }

    private What kind(BlockState state) {
        int id = Block.getId(state);
        if (id >= kinds.length) kinds = Arrays.copyOf(kinds, Math.max(id + 1, Block.BLOCK_STATE_REGISTRY.size()));
        What kind = kinds[id];
        return kind != null ? kind : (kinds[id] = what(state));
    }

    private final Look look = new Look() {
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        @Override public What at(int x, int y, int z) {
            What there = kind(level.getBlockState(cursor.set(x, y, z)));
            return (there == What.BUILT || there == What.LAID) && ours.test(cursor) ? What.GROUND : there;
        }

        /** Asked about every stone of a chunk, one after the other, so what is built there is only looked up once. */
        @Override public boolean builtWithin(int x, int y, int z, int range) {
            for (int sx = x - range >> 4; sx <= x + range >> 4; sx++) for (int sy = y - range >> 4; sy <= y + range >> 4; sy++) for (int sz = z - range >> 4; sz <= z + range >> 4; sz++)
                for (long there : in(sx, sy, sz)) if (Math.abs(BlockPos.getX(there) - x) <= range && Math.abs(BlockPos.getY(there) - y) <= range && Math.abs(BlockPos.getZ(there) - z) <= range) return true;
            return false;
        }

        private long[] in(int sx, int sy, int sz) {
            return built.computeIfAbsent(SectionPos.asLong(sx, sy, sz), key -> {
                var chunk = level.getChunkSource().getChunkNow(sx, sz);
                int index = chunk == null ? -1 : chunk.getSectionIndexFromSectionY(sy);
                if (index < 0 || index >= chunk.getSectionsCount()) return new long[0];
                var section = chunk.getSection(index);
                // The kinds listed are those there are or once were, and in most sections nobody has ever built.
                if (section.hasOnlyAir() || !section.maybeHas(state -> kind(state) == What.BUILT)) return new long[0];
                List<Long> found = new java.util.ArrayList<>();
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                    if (kind(section.getBlockState(x, y, z)) != What.BUILT) continue;
                    BlockPos pos = new BlockPos((sx << 4) + x, (sy << 4) + y, (sz << 4) + z);
                    if (!ours.test(pos)) found.add(pos.asLong());
                }
                return found.stream().mapToLong(Long::longValue).toArray();
            });
        }
    };
}
