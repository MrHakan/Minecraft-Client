package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.PotentSulfurBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The loaded world as a {@link Terrain}. Reads each cell once and keeps it, so one of these is good
 * for a single search or a single tick.
 *
 * <p>Never loads a chunk: what the client does not have is what it is {@link Remembered} as, for whoever plans a way, and otherwise
 * {@link Terrain#UNKNOWN}.
 */
final class LiveTerrain implements Terrain {
    private static final int READ = 1 << 31;
    /** How far up from its vent a geyser throws whoever is over it. */
    private static final int GEYSER = 14;

    private final ClientLevel level;
    private final Toolbelt tools;
    private final Predicate<BlockPos> keep;
    private final boolean breakBuilt;
    private final int bottom, top;
    private final double west, east, north, south;
    private final Map<Long, int[]> sections = new HashMap<>();
    private final Map<Long, LevelChunkSection[]> chunks = new HashMap<>();
    private final Remembered<LevelChunkSection[]> remembered;
    private final Faults blamed;
    private final List<Threats.Threat> threats;
    private final List<BlockPos> geysers = new ArrayList<>();
    private long lastKey = Long.MIN_VALUE;
    private int[] last;
    /** Those sections and chunks looked at lately, each at a place of its own: a search goes back and forth between a few dozen. */
    private final long[] nearKeys = new long[512], groundKeys = new long[256];
    private final int[][] near = new int[512][];
    private final LevelChunkSection[][] grounds = new LevelChunkSection[256][];

    /**
     * @param keep       blocks that must stay whatever they are made of
     * @param breakBuilt whether blocks that somebody placed may be broken
     * @param plans      whether a way is going to be planned over it, for which it matters what moves about there
     * @param avoidMobs  whether monsters are among what matters
     * @param blamed     cells that did not work out before, and how much to hold it against them
     * @param remembered what was seen of the ground that is not loaded any more, or null to go only by what is
     */
    LiveTerrain(Minecraft mc, Toolbelt tools, Predicate<BlockPos> keep, boolean breakBuilt, boolean plans, boolean avoidMobs, Faults blamed, Remembered<LevelChunkSection[]> remembered) {
        this.remembered = remembered;
        this.level = mc.level;
        this.tools = tools;
        this.keep = keep;
        this.breakBuilt = breakBuilt;
        this.blamed = blamed;
        var border = level.getWorldBorder();
        west = border.getMinX(); east = border.getMaxX(); north = border.getMinZ(); south = border.getMaxZ();
        bottom = level.getMinY();
        top = level.getMaxY();
        threats = plans ? Threats.around(mc, avoidMobs) : List.of();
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
        int place = (int) (key * 0x9E3779B97F4A7C15L >>> 55);
        if (nearKeys[place] != key || near[place] == null) {
            near[place] = sections.computeIfAbsent(key, missing -> new int[4096]);
            nearKeys[place] = key;
        }
        lastKey = key;
        return last = near[place];
    }

    /** One block out of its frame and the whole portal is gone, and with it the way home. */
    private boolean framesPortal(int x, int y, int z) {
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            BlockState beside = state(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ());
            if (beside != null && beside.is(Blocks.NETHER_PORTAL)) return true;
        }
        return false;
    }

    /** Whether this is farmland, which whoever comes down on it from above turns back into dirt. */
    boolean field(int x, int y, int z) {
        BlockState state = y < bottom || y > top ? null : state(x, y, z);
        return state != null && state.is(Blocks.FARMLAND);
    }

    private boolean besideField(int x, int y, int z) {
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockState beside = state(x + side.getStepX(), y, z + side.getStepZ());
            if (beside != null && beside.is(Blocks.FARMLAND)) return true;
        }
        return false;
    }

    private int read(int x, int y, int z) {
        if (y < bottom) return HURTS;
        if (y > top) return 0;
        // The border of the world is a wall that nobody has built.
        if (x < west || x >= east || z < north || z >= south) return FULL | OBSTACLE | KEEP;
        BlockState state = state(x, y, z);
        if (state == null) return UNKNOWN | KEEP;
        int traits = BlockTraits.of(state);
        if ((traits & BlockTraits.BUILT) != 0 && !breakBuilt) traits |= KEEP;
        if (state.is(Blocks.OBSIDIAN) && framesPortal(x, y, z)) traits |= KEEP;
        if ((traits & WATER) != 0) {
            if (besideField(x, y, z)) traits |= BlockTraits.WATERS_FIELD;
            // Which way it runs takes the blocks beside it, and the game has those only of what is loaded.
            if (level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                var flow = state.getFluidState().getFlow(level, new BlockPos(x, y, z));
                traits |= Terrain.flowing(flow.x, flow.z);
            }
        }
        if ((traits & KEEP) == 0 && Terrain.top(traits) > 0 && keep.test(new BlockPos(x, y, z))) traits |= KEEP;
        return traits;
    }

    private BlockState state(int x, int y, int z) {
        long key = (long) (x >> 4) << 32 ^ z >> 4 & 0xffffffffL;
        int place = z >> 4 & 15 | (x >> 4 & 15) << 4;
        LevelChunkSection[] ground = groundKeys[place] == key ? grounds[place] : null;
        if (ground == null) ground = chunks.get(key);
        if (ground == null) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk != null) {
                ground = chunk.getSections();
                chunk.getBlockEntities().forEach((pos, entity) -> { if (entity instanceof PotentSulfurBlockEntity) geysers.add(pos.immutable()); });
            } else if (remembered != null) ground = remembered.at(x >> 4, z >> 4);
            if (ground == null) return null;
            chunks.put(key, ground);
        }
        grounds[place] = ground;
        groundKeys[place] = key;
        return ground[level.getSectionIndex(y)].getBlockState(x & 15, y & 15, z & 15);
    }

    @Override public double digTicks(int x, int y, int z) {
        BlockState state = state(x, y, z);
        return state == null ? Costs.INFINITE : tools.ticks(state);
    }

    /** The same world for a {@link Body} to move in, with every shape as it is. */
    Body.Space space(net.minecraft.world.entity.Entity whose) {
        CollisionContext context = CollisionContext.of(whose);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        return new Body.Space() {
            @Override public int at(int x, int y, int z) { return LiveTerrain.this.at(x, y, z); }
            @Override public void solids(int x, int y, int z, List<Body.Box> into) {
                if (y < bottom || y > top) return;
                BlockState state = state(x, y, z);
                // Whatever is there has not been sent yet. The game holds everybody still at its edge, and so does this.
                if (state == null) { into.add(new Body.Box(x, y, z, x + 1, y + 1, z + 1)); return; }
                if (state.isAir()) return;
                state.getCollisionShape(level, pos.set(x, y, z), context).forAllBoxes((ax, ay, az, bx, by, bz) -> into.add(new Body.Box(x + ax, y + ay, z + az, x + bx, y + by, z + bz)));
            }
            private net.minecraft.world.level.block.Block block(int x, int y, int z) {
                BlockState state = y < bottom || y > top ? null : state(x, y, z);
                return (state == null ? Blocks.AIR.defaultBlockState() : state).getBlock();
            }
            @Override public double slip(int x, int y, int z) { return block(x, y, z).getFriction(); }
            @Override public double drag(int x, int y, int z) { return block(x, y, z).getSpeedFactor(); }
            @Override public double spring(int x, int y, int z) { return block(x, y, z).getJumpFactor(); }
        };
    }

    @Override public double blame(int x, int y, int z) { return blamed.cell(x, y, z); }
    @Override public double blame(int fromX, int fromY, int fromZ, int x, int y, int z) { return blamed.way(fromX, fromY, fromZ, x, y, z); }

    /** What gives way, sets something off or wakes somebody, at the feet or under them. */
    @Override public double caution(int x, int y, int z) {
        BlockState feet = y < bottom || y > top ? null : state(x, y, z), floor = y - 1 < bottom || y - 1 > top ? null : state(x, y - 1, z);
        return (feet == null ? 0 : BlockTraits.caution(feet)) + (floor == null ? 0 : BlockTraits.caution(floor));
    }

    @Override public double danger(int x, int y, int z) {
        double cost = 0;
        // Straight through a portal is never on the way to anywhere in this dimension.
        int cell = at(x, y, z);
        if ((cell & BlockTraits.PORTAL) != 0) cost += 400;
        // Climbing out of there ends in a hop, and a hop tramples the farmland it ends on. Round it, then.
        if ((cell & BlockTraits.WATERS_FIELD) != 0) cost += 60;
        cost += caution(x, y, z);
        for (BlockPos vent : geysers) if (vent.getX() == x && vent.getZ() == z && y > vent.getY() && y <= vent.getY() + GEYSER) cost += 400;
        for (Threats.Threat threat : threats) cost += threat.cost(x + 0.5, y, z + 0.5);
        return cost;
    }
}
