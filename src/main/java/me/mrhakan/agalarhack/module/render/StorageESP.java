package me.mrhakan.agalarhack.module.render;

import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import me.mrhakan.agalarhack.events.ClientEvents;
import me.mrhakan.agalarhack.events.EventBus;
import me.mrhakan.agalarhack.services.ScannerService;
import me.mrhakan.agalarhack.services.scanning.ChunkScanOrder;
import me.mrhakan.agalarhack.services.scanning.ScanScheduler;
import me.mrhakan.agalarhack.services.scanning.StorageKind;
import java.util.List;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/** Incremental loaded-chunk storage scans, scheduled alongside other scanners with shared budgets. */
public class StorageESP extends Module {
    private List<BlockPos> cachedPositions = List.of();
    private final Set<BlockPos> passMatches = new LinkedHashSet<>();
    private List<ChunkScanOrder.Chunk> scanChunks = List.of();
    private int ticksUntilScan, chunkIndex, visitedInChunk, anchorX, anchorZ;
    private int range, maximumResults;
    private String signature = "";
    private LevelChunk activeChunk;
    private Iterator<BlockEntity> iterator;
    private boolean scanning;
    private EventBus.Subscription chunkUnload;
    private EventBus.Subscription blockEntityLoad;
    private EventBus.Subscription blockEntityUnload;
    /** Published set; kept live between passes so a newly loaded chest shows up without a rescan. */
    private final Set<BlockPos> live = new LinkedHashSet<>();
    private boolean snapshotDirty;

    public StorageESP() {
        super("StorageESP", Category.RENDER, "Highlights loaded storage and utility block entities with bounded scans");
    }

    @Override
    public void selfSettings() {
        addNumberSetting("range", 64.0, 16.0, 160.0, "Maximum storage scan/render distance in blocks");
        addNumberSetting("scanInterval", 10.0, 1.0, 40.0, "Ticks between completed incremental scan passes");
        addNumberSetting("maxResults", 512.0, 16.0, 2048.0, "Maximum cached storage markers");
        addBooleanSetting("chests", true, "Highlight normal and trapped chests");
        addBooleanSetting("enderChests", true, "Highlight ender chests");
        addBooleanSetting("barrels", true, "Highlight barrels");
        addBooleanSetting("shulkers", true, "Highlight shulker boxes");
        addBooleanSetting("utilities", true, "Highlight hoppers, furnaces, dispensers, droppers, brewing stands and crafters");
        addBooleanSetting("labels", false, "Show a short storage type label above highlighted blocks");
        addBooleanSetting("tracers", false, "Draw a line from your view to each highlighted container");
        addBooleanSetting("throughWalls", true, "Draw boxes and tracers through walls as well, and not only what is in sight");
        addNumberSetting("tracerAlpha", 150.0, 32.0, 255.0, "Storage tracer alpha channel");
        addBooleanSetting("distanceFade", true, "Fade storage markers toward the configured range limit");
        addNumberSetting("alpha", 220.0, 32.0, 255.0, "Storage overlay alpha channel");
    }

    @Override
    public void onEnable() {
        reset();
        closeSubscriptions();
        EventBus events = service(EventBus.class);
        chunkUnload = events.subscribe(ClientEvents.ChunkUnloaded.class, "storage-esp-cache", 0, event -> {
            if (event.level() != mc.level) return;
            var chunk = event.chunk().getPos();
            passMatches.removeIf(pos -> inChunk(pos, chunk.x(), chunk.z()));
            if (live.removeIf(pos -> inChunk(pos, chunk.x(), chunk.z()))) snapshotDirty = true;
            if (activeChunk == event.chunk()) finishChunk();
        });
        // Fabric reports block entities directly, so storage that appears or disappears between
        // passes is tracked as it happens instead of waiting for the next full sweep.
        blockEntityLoad = events.subscribe(ClientEvents.BlockEntityLoaded.class, "storage-esp-load", 0, event -> {
            if (event.level() != mc.level || mc.player == null || signature.isEmpty()) return;
            BlockPos pos = event.entity().getBlockPos();
            if (!withinRange(pos) || live.size() >= maximumResults) return;
            if (!matches(me.mrhakan.agalarhack.services.StableIds.block(event.entity().getBlockState().getBlock()))) return;
            if (live.add(pos.immutable())) snapshotDirty = true;
        });
        blockEntityUnload = events.subscribe(ClientEvents.BlockEntityUnloaded.class, "storage-esp-unload", 0, event -> {
            if (event.level() != mc.level) return;
            if (live.remove(event.entity().getBlockPos())) snapshotDirty = true;
        });
    }

    private boolean withinRange(BlockPos pos) {
        double dx = pos.getX() + 0.5 - mc.player.getX();
        double dy = pos.getY() + 0.5 - mc.player.getY();
        double dz = pos.getZ() + 0.5 - mc.player.getZ();
        return dx * dx + dy * dy + dz * dz <= range * (double) range;
    }

    private void closeSubscriptions() {
        if (chunkUnload != null) { chunkUnload.close(); chunkUnload = null; }
        if (blockEntityLoad != null) { blockEntityLoad.close(); blockEntityLoad = null; }
        if (blockEntityUnload != null) { blockEntityUnload.close(); blockEntityUnload = null; }
    }

    @Override
    public void onUpdate() {
        if (mc.player == null || mc.level == null) return;
        int nextRange = (int)Math.round(getNumberSetting("range", 64.0));
        int nextMaximum = (int)Math.round(getNumberSetting("maxResults", 512.0));
        String nextSignature = nextRange + ":" + nextMaximum + ":" + getBooleanSetting("chests", true)
                + ":" + getBooleanSetting("enderChests", true) + ":" + getBooleanSetting("barrels", true)
                + ":" + getBooleanSetting("shulkers", true) + ":" + getBooleanSetting("utilities", true);
        if (!signature.equals(nextSignature) || Math.abs(mc.player.getBlockX() - anchorX) > 16
                || Math.abs(mc.player.getBlockZ() - anchorZ) > 16) {
            reset();
            signature = nextSignature;
        }
        if (!scanning) {
            if (ticksUntilScan-- > 0) return;
            range = nextRange;
            maximumResults = nextMaximum;
            anchorX = mc.player.getBlockX(); anchorZ = mc.player.getBlockZ();
            scanChunks = ChunkScanOrder.around(anchorX, anchorZ, range);
            chunkIndex = 0; visitedInChunk = 0;
            passMatches.clear();
            scanning = true;
        }
        service(ScannerService.class).offer(this, ScanScheduler.Priority.BACKGROUND, 8192, this::scanStep);
    }

    private ScanScheduler.Result scanStep(ScanScheduler.Budget budget) {
        if (chunkIndex >= scanChunks.size() || passMatches.size() >= maximumResults) {
            // A completed pass is authoritative and replaces whatever the live updates accumulated.
            live.clear(); live.addAll(passMatches); snapshotDirty = true;
            passMatches.clear(); scanChunks = List.of();
            iterator = null; activeChunk = null; scanning = false;
            ticksUntilScan = Math.max(1, (int)Math.round(getNumberSetting("scanInterval", 10.0))) - 1;
            return ScanScheduler.Result.DONE;
        }
        var position = scanChunks.get(chunkIndex);
        ScannerService scanner = service(ScannerService.class);
        if (!scanner.reserveChunk(budget, position.x(), position.z())) return ScanScheduler.Result.BLOCKED;
        LevelChunk chunk = scanner.loadedChunk(position.x(), position.z());
        if (chunk == null || visitedInChunk >= 4096) {
            finishChunk();
            return ScanScheduler.Result.MORE;
        }
        if (chunk != activeChunk || iterator == null) {
            // A chunk replacement or map mutation invalidates the borrowed iterator and partial results.
            if (activeChunk != null || visitedInChunk > 0) passMatches.removeIf(pos -> inChunk(pos, position.x(), position.z()));
            activeChunk = chunk;
            iterator = chunk.getBlockEntities().values().iterator();
        }
        try {
            if (!iterator.hasNext()) { finishChunk(); return ScanScheduler.Result.MORE; }
            if (!budget.take(0, 0, 1)) return ScanScheduler.Result.BLOCKED;
            visitedInChunk++;
            BlockEntity entity = iterator.next();
            if (entity == null || entity.isRemoved()) return ScanScheduler.Result.MORE;
            BlockPos pos = entity.getBlockPos();
            double dx = pos.getX() + 0.5 - mc.player.getX(), dy = pos.getY() + 0.5 - mc.player.getY();
            double dz = pos.getZ() + 0.5 - mc.player.getZ();
            if (dx * dx + dy * dy + dz * dz <= range * (double)range
                    && matches(me.mrhakan.agalarhack.services.StableIds.block(entity.getBlockState().getBlock()))) {
                // immutable() over a defensive copy: a block entity's position is already immutable,
                // so this is the same object rather than an allocation per match (ported from main's dfe6e95).
                passMatches.add(pos.immutable());
            }
        } catch (ConcurrentModificationException changed) {
            iterator = null;
            // The visit cap is retained across restarts, so a constantly changing chunk cannot monopolize scanning.
        }
        return ScanScheduler.Result.MORE;
    }

    private static boolean inChunk(BlockPos pos, int x, int z) {
        return (pos.getX() >> 4) == x && (pos.getZ() >> 4) == z;
    }
    private void finishChunk() { chunkIndex++; visitedInChunk = 0; iterator = null; activeChunk = null; }
    private void reset() {
        cachedPositions = List.of(); passMatches.clear(); scanChunks = List.of();
        live.clear(); snapshotDirty = false;
        iterator = null; activeChunk = null; scanning = false;
        ticksUntilScan = 0; chunkIndex = 0; visitedInChunk = 0; signature = "";
    }
    @Override
    public void onDisable() {
        service(ScannerService.class).cancel(this);
        closeSubscriptions();
        reset();
    }
    public List<BlockPos> getCachedPositions() {
        if (snapshotDirty) { cachedPositions = List.copyOf(live); snapshotDirty = false; }
        return cachedPositions;
    }
    public boolean matches(String id) {
        return switch (StorageKind.of(id)) {
            case CHEST -> getBooleanSetting("chests", true);
            case ENDER_CHEST -> getBooleanSetting("enderChests", true);
            case BARREL -> getBooleanSetting("barrels", true);
            case SHULKER -> getBooleanSetting("shulkers", true);
            case UTILITY -> getBooleanSetting("utilities", true);
            case OTHER -> false;
        };
    }
    public static boolean isUtilityStorage(String id) { return StorageKind.of(id) == StorageKind.UTILITY; }
}
