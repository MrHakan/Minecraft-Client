package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * The loaded world as a {@link Terrain}. Reads each cell once and keeps it, so one of these is good
 * for a single search or a single tick.
 *
 * <p>Never loads a chunk: what the client does not have is {@link Terrain#UNKNOWN}.
 */
final class LiveTerrain implements Terrain {
    private static final int READ = 1 << 31;
    private static final int MAX_MOBS = 32;
    private static final double MOB_RANGE = 40;

    private record Threat(double x, double y, double z, double keepAway) { }

    private final ClientLevel level;
    private final Toolbelt tools;
    private final Predicate<BlockPos> keep;
    private final boolean breakBuilt;
    private final int bottom, top;
    private final Map<Long, int[]> sections = new HashMap<>();
    private final Map<Long, LevelChunk> chunks = new HashMap<>();
    private final Map<Long, Double> blamed;
    private final List<Threat> threats = new ArrayList<>();
    private long lastKey = Long.MIN_VALUE;
    private int[] last;

    /**
     * @param keep       blocks that must stay whatever they are made of
     * @param breakBuilt whether blocks that somebody placed may be broken
     * @param blamed     cells that did not work out before, and how much to hold it against them
     */
    LiveTerrain(Minecraft mc, Toolbelt tools, Predicate<BlockPos> keep, boolean breakBuilt, boolean avoidMobs, Map<Long, Double> blamed) {
        this.level = mc.level;
        this.tools = tools;
        this.keep = keep;
        this.breakBuilt = breakBuilt;
        this.blamed = blamed;
        bottom = level.getMinY();
        top = level.getMaxY();
        if (!avoidMobs) return;
        for (var entity : level.entitiesForRendering()) {
            if (threats.size() == MAX_MOBS) break;
            if (entity instanceof Enemy && entity instanceof LivingEntity mob && mob.isAlive() && mob.distanceToSqr(mc.player) < MOB_RANGE * MOB_RANGE)
                threats.add(new Threat(mob.getX(), mob.getY(), mob.getZ(), mob instanceof Creeper ? 7 : 4));
        }
    }

    @Override public int at(int x, int y, int z) {
        if (y < bottom) return HURTS;
        if (y > top) return 0;
        long key = BlockPos.asLong(x >> 4, y >> 4, z >> 4);
        int[] cells = key == lastKey ? last : section(key);
        int index = (y & 15) << 8 | (z & 15) << 4 | x & 15;
        int cell = cells[index];
        if (cell == 0) cells[index] = cell = read(x, y, z) | READ;
        return cell & ~READ;
    }

    private int[] section(long key) {
        last = sections.computeIfAbsent(key, missing -> new int[4096]);
        lastKey = key;
        return last;
    }

    /** One block out of its frame and the whole portal is gone, and with it the way home. */
    private boolean framesPortal(int x, int y, int z) {
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            BlockState beside = state(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ());
            if (beside != null && beside.is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL)) return true;
        }
        return false;
    }

    private boolean besideField(int x, int y, int z) {
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockState beside = state(x + side.getStepX(), y, z + side.getStepZ());
            if (beside != null && beside.is(net.minecraft.world.level.block.Blocks.FARMLAND)) return true;
        }
        return false;
    }

    private int read(int x, int y, int z) {
        if (y < bottom) return HURTS;
        if (y > top) return 0;
        BlockState state = state(x, y, z);
        if (state == null) return UNKNOWN | KEEP;
        int traits = BlockTraits.of(state);
        if ((traits & BlockTraits.BUILT) != 0 && !breakBuilt) traits |= KEEP;
        if (state.is(net.minecraft.world.level.block.Blocks.OBSIDIAN) && framesPortal(x, y, z)) traits |= KEEP;
        if ((traits & WATER) != 0) {
            if (besideField(x, y, z)) traits |= BlockTraits.WATERS_FIELD;
            BlockPos pos = new BlockPos(x, y, z);
            var flow = state.getFluidState().getFlow(level, pos);
            traits |= Terrain.flowing(flow.x, flow.z);
        }
        if ((traits & KEEP) == 0 && Terrain.top(traits) > 0 && keep.test(new BlockPos(x, y, z))) traits |= KEEP;
        return traits;
    }

    private BlockState state(int x, int y, int z) {
        long key = (long) (x >> 4) << 32 ^ z >> 4 & 0xffffffffL;
        LevelChunk chunk = chunks.get(key);
        if (chunk == null) {
            chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null) return null;
            chunks.put(key, chunk);
        }
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        return section.getBlockState(x & 15, y & 15, z & 15);
    }

    @Override public double digTicks(int x, int y, int z) {
        BlockState state = state(x, y, z);
        return state == null ? Costs.INFINITE : tools.ticks(state);
    }

    @Override public double blame(int x, int y, int z) { return blamed.isEmpty() ? 0 : blamed.getOrDefault(BlockPos.asLong(x, y, z), 0.0); }

    @Override public double danger(int x, int y, int z) {
        double cost = 0;
        // Straight through a portal is never on the way to anywhere in this dimension.
        int cell = at(x, y, z);
        if ((cell & BlockTraits.PORTAL) != 0) cost += 400;
        // Climbing out of there ends in a hop, and a hop tramples the farmland it ends on. Round it, then.
        if ((cell & BlockTraits.WATERS_FIELD) != 0) cost += 60;
        for (Threat threat : threats) {
            double dx = x + 0.5 - threat.x, dy = y - threat.y, dz = z + 0.5 - threat.z;
            double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (far < threat.keepAway) cost += 6 * (threat.keepAway - far);
        }
        return cost;
    }
}
