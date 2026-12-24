package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Looks through loaded chunks for the nearest blocks of a kind, ring by ring outwards, a slice at a time.
 *
 * <p>A chunk section lists the kinds of block in it, so a section without any is passed over without
 * looking at its 4096 cells. That is nearly all of them for an ore.
 */
final class BlockFinder {
    static final int MOST = 160;
    private static final int MAX_RADIUS = 10;

    private final Minecraft mc;
    private final Predicate<BlockState> wanted;
    private final Predicate<BlockPos> allowed;
    private final BlockPos centre;
    private final int radius;
    private final List<ChunkPos> order = new ArrayList<>();
    private final PriorityQueue<BlockPos> nearest;
    private final Set<Long> seen = new HashSet<>();
    private int next;
    private boolean done;

    BlockFinder(Minecraft mc, Predicate<BlockState> wanted, Predicate<BlockPos> allowed) {
        this.mc = mc;
        this.wanted = wanted;
        this.allowed = allowed;
        centre = mc.player.blockPosition();
        radius = Math.min(MAX_RADIUS, mc.options.getEffectiveRenderDistance());
        nearest = new PriorityQueue<>(Comparator.comparingDouble(this::far).reversed());
        ChunkPos middle = ChunkPos.containing(centre);
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) order.add(new ChunkPos(middle.x() + dx, middle.z() + dz));
        order.sort(Comparator.comparingInt(chunk -> ring(middle, chunk)));
    }

    private static int ring(ChunkPos a, ChunkPos b) { return Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z())); }

    /** Roughly how long it takes to get there. Up and down cost more than across. */
    private double far(BlockPos pos) {
        return Math.hypot(pos.getX() - centre.getX(), pos.getZ() - centre.getZ()) + 1.7 * Math.abs(pos.getY() - centre.getY());
    }

    /** Looks for about this long. Returns whether everything worth looking at has been. */
    boolean advance(long nanos) {
        long until = System.nanoTime() + nanos;
        ChunkPos middle = ChunkPos.containing(centre);
        while (!done && System.nanoTime() - until < 0) {
            if (next == order.size()) { done = true; break; }
            ChunkPos chunk = order.get(next);
            // Everything in this ring is at least this far off, so nothing in it can be nearer than what is held.
            if (nearest.size() == MOST && (ring(middle, chunk) - 1) * 16 > far(nearest.peek())) { done = true; break; }
            LevelChunk loaded = mc.level.getChunkSource().getChunkNow(chunk.x(), chunk.z());
            if (loaded != null) { look(loaded); seen.add(chunk.pack()); }
            next++;
        }
        return done;
    }

    private void look(LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].hasOnlyAir() || !sections[i].maybeHas(wanted)) continue;
            int bottom = mc.level.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                if (!wanted.test(sections[i].getBlockState(x, y, z))) continue;
                BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, bottom + y, chunk.getPos().getMinBlockZ() + z);
                if (nearest.size() == MOST && far(pos) >= far(nearest.peek()) || !allowed.test(pos)) continue;
                nearest.add(pos);
                if (nearest.size() > MOST) nearest.poll();
            }
        }
    }

    BlockPos centre() { return centre; }
    /** The chunks that were loaded and looked at. */
    Set<Long> seen() { return seen; }

    /** Nearest first. */
    List<BlockPos> found() {
        List<BlockPos> found = new ArrayList<>(nearest);
        found.sort(Comparator.comparingDouble(this::far));
        return found;
    }
}
