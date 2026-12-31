package me.mrhakan.agalarhack.module.render;

import java.util.Iterator;
import me.mrhakan.agalarhack.events.ClientEvents;
import me.mrhakan.agalarhack.events.EventBus;
import me.mrhakan.agalarhack.services.ScannerService;
import me.mrhakan.agalarhack.services.scanning.BlockScanCursor;
import me.mrhakan.agalarhack.services.scanning.ChunkScanCache;
import me.mrhakan.agalarhack.services.scanning.KeptResults;
import me.mrhakan.agalarhack.services.scanning.ScanScheduler;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Incremental, bounded block scanner for valuable/interesting blocks already loaded client-side. */
public class BlockESP extends Module {
    private final Set<BlockPos> matches = new LinkedHashSet<>();
    private int anchorX;
    private int anchorY;
    private int anchorZ;
    private final BlockScanCursor cursor = new BlockScanCursor();
    private final KeptResults<BlockPos> kept = new KeptResults<>();
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
    private List<BlockPos> snapshot = List.of();
    private boolean snapshotDirty;
    private long scanCycle;
    private EventBus.Subscription chunkUnload;
    private EventBus.Subscription blockUpdate;
    private EventBus.Subscription chunkInvalidated;
    private final ChunkScanCache scanned = new ChunkScanCache();
    private String parsedCustom;
    private java.util.Set<String> customIds = java.util.Set.of();
    private String parsedColors;
    private java.util.Map<String, Integer> blockColors = java.util.Map.of();
    private boolean anchorSet;
    private String targetSignature = "";

    public BlockESP() {
        super("BlockESP", Category.RENDER, "Incrementally highlights selected loaded block categories without frame-time brute force");
    }

    @Override
    public void selfSettings() {
        addNumberSetting("horizontalRange", 24.0, 4.0, 64.0, "Horizontal scan radius in blocks");
        addNumberSetting("verticalRange", 16.0, 4.0, 48.0, "Vertical scan radius in blocks");
        addNumberSetting("scanBudget", 2500.0, 100.0, 12000.0, "Maximum block positions requested per tick; shared scanner limits also apply");
        addNumberSetting("maxResults", 1024.0, 16.0, 4096.0, "Maximum cached highlighted blocks");
        addBooleanSetting("valuableOres", true, "Highlight diamond, emerald and ancient debris");
        addBooleanSetting("commonOres", false, "Highlight all other vanilla ore blocks");
        addBooleanSetting("spawners", true, "Highlight normal and trial spawners");
        addBooleanSetting("portals", false, "Highlight loaded portal and gateway blocks");
        addBooleanSetting("beacons", false, "Highlight beacon blocks");
        settings.addStringSetting("customBlocks", "", "More blocks to mark, by their ids and separated by commas, such as chest, anvil");
        addChoiceSetting("preset", "none", "Load a starting block set into customBlocks on the next toggle",
                "none", "ores", "ancient_debris", "spawners", "portals", "beacons", "containers", "redstone", "valuables");
        addBooleanSetting("throughWalls", true, "Draw the markers through walls as well, and not only what is in sight");
        addBooleanSetting("distanceFade", true, "Fade highlighted blocks toward the horizontal range limit");
        addBooleanSetting("perBlockColors", true, "Colour ores, spawners, portals and containers by what they are instead of one flat colour");
        settings.addStringSetting("blockColors", "", "Colours of your own for single blocks, such as diamond_ore=00FFFF, separated by commas");
        addNumberSetting("red", 255.0, 0.0, 255.0, "Block overlay red channel");
        addNumberSetting("green", 100.0, 0.0, 255.0, "Block overlay green channel");
        addNumberSetting("blue", 220.0, 0.0, 255.0, "Block overlay blue channel");
        me.mrhakan.agalarhack.services.RainbowColors.registerSettings(this);
        addNumberSetting("alpha", 220.0, 32.0, 255.0, "Block overlay alpha channel");
    }

    @Override
    public void onEnable() {
        applyPreset();
        resetScanner();
        closeSubscriptions();
        EventBus events = service(EventBus.class);
        chunkUnload = events.subscribe(ClientEvents.ChunkUnloaded.class, "block-esp-cache", 0, event -> {
            if (event.level() != mc.level) return;
            var chunk = event.chunk().getPos();
            forgetChunk(chunk.x(), chunk.z());
        });
        // A server block change updates the affected marker directly. That keeps the chunk clean,
        // so a single placed block no longer forces a full rescan of everything around it.
        blockUpdate = events.subscribe(ClientEvents.BlockUpdated.class, "block-esp-update", 0, event -> {
            if (event.level() != mc.level || !anchorSet) return;
            BlockPos pos = event.pos();
            if (!withinScanBox(pos)) return;
            String id = me.mrhakan.agalarhack.services.StableIds.block(event.state().getBlock());
            if (matches(id)) {
                recordMatch(pos);
            } else if (matches.remove(pos)) {
                snapshotDirty = true;
            }
        });
        // Too many changes to track individually: the chunk has to be walked again.
        chunkInvalidated = events.subscribe(ClientEvents.ChunkBlocksInvalidated.class, "block-esp-invalidate", 0, event -> {
            if (event.level() != mc.level) return;
            forgetChunk(event.chunkX(), event.chunkZ());
        });
    }

    /** A chosen preset is merged into the editable list once, then cleared so it does not reapply. */
    private void applyPreset() {
        String preset = getStringSetting("preset", "none");
        String blocks = presetBlocks(preset);
        if (blocks.isEmpty()) return;
        String existing = getStringSetting("customBlocks", "");
        var merged = new java.util.LinkedHashSet<>(me.mrhakan.agalarhack.services.ItemIdList.parse(existing));
        merged.addAll(me.mrhakan.agalarhack.services.ItemIdList.parse(blocks));
        settings.setSetting("customBlocks", String.join(", ", merged));
        settings.setSetting("preset", "none");
        parsedCustom = null;
    }

    private void forgetChunk(int chunkX, int chunkZ) {
        scanned.invalidate(chunkX, chunkZ);
        if (anchorSet && cursor.chunkX() == chunkX && cursor.chunkZ() == chunkZ) cursor.restartChunk();
        if (matches.removeIf(pos -> (pos.getX() >> 4) == chunkX && (pos.getZ() >> 4) == chunkZ)) snapshotDirty = true;
    }

    /** The scan box is anchored to the player and only refreshed when they move far enough. */
    private boolean withinScanBox(BlockPos pos) {
        int horizontal = (int) Math.round(getNumberSetting("horizontalRange", 24.0));
        int vertical = (int) Math.round(getNumberSetting("verticalRange", 16.0));
        return Math.abs(pos.getX() - anchorX) <= horizontal
                && Math.abs(pos.getY() - anchorY) <= vertical
                && Math.abs(pos.getZ() - anchorZ) <= horizontal;
    }

    private void closeSubscriptions() {
        if (chunkUnload != null) { chunkUnload.close(); chunkUnload = null; }
        if (blockUpdate != null) { blockUpdate.close(); blockUpdate = null; }
        if (chunkInvalidated != null) { chunkInvalidated.close(); chunkInvalidated = null; }
    }

    @Override
    public void onUpdate() {
        if (mc.player == null || mc.level == null) {
            return;
        }

        int horizontal = (int) Math.round(getNumberSetting("horizontalRange", 24.0));
        int vertical = (int) Math.round(getNumberSetting("verticalRange", 16.0));
        String signature = signature();
        if (!anchorSet
                || Math.abs(mc.player.getBlockX() - anchorX) > 4
                || Math.abs(mc.player.getBlockY() - anchorY) > 4
                || Math.abs(mc.player.getBlockZ() - anchorZ) > 4
                || !signature.equals(targetSignature)) {
            anchorX = mc.player.getBlockX();
            anchorY = mc.player.getBlockY();
            anchorZ = mc.player.getBlockZ();
            anchorSet = true;
            cursor.reset(anchorX, anchorY, anchorZ, horizontal, vertical);
            // Whatever was looked at in full was that only as far as the old box went.
            scanned.clear();
            if (!signature.equals(targetSignature)) {
                matches.clear();
                kept.clear();
                snapshotDirty = true;
            } else if (kept.follow(matches, this::withinScanBox, pos -> pos.distToCenterSqr(anchorX, anchorY, anchorZ))) snapshotDirty = true;
            targetSignature = signature;
        }

        trimResults();
        if (matches.size() < resultLimit() && scanned.resumeOmitted() != 0) cursor.restartChunk();
        int budget = Math.max(100, Math.min(12000, (int) Math.round(getNumberSetting("scanBudget", 2500.0))));
        scanCycle = cursor.cycle();
        service(ScannerService.class).offer(this, ScanScheduler.Priority.BACKGROUND, budget, this::scanStep);
    }

    private ScanScheduler.Result scanStep(ScanScheduler.Budget budget) {
        if (cursor.cycle() != scanCycle) return ScanScheduler.Result.DONE;
        // Already walked in full and untouched since: skip without probing a single block.
        if (scanned.isClean(cursor.chunkX(), cursor.chunkZ())) {
            if (!budget.take(1, 0, 0)) return ScanScheduler.Result.BLOCKED;
            cursor.skipChunk();
            return ScanScheduler.Result.MORE;
        }
        int x = cursor.x(), y = cursor.y(), z = cursor.z();
        if (!mc.level.isInsideBuildHeight(y)) {
            if (!budget.take(1, 0, 0)) return ScanScheduler.Result.BLOCKED;
            completeStep();
            return ScanScheduler.Result.MORE;
        }
        ScannerService scanner = service(ScannerService.class);
        if (!scanner.reserveBlock(budget, x >> 4, z >> 4)) return ScanScheduler.Result.BLOCKED;
        var chunk = scanner.loadedChunk(x >> 4, z >> 4);
        if (chunk == null) {
            cursor.skipChunk();
            return ScanScheduler.Result.MORE;
        }
        probe.set(x, y, z);
        BlockState state = chunk.getBlockState(probe);
        String id = me.mrhakan.agalarhack.services.StableIds.block(state.getBlock());
        if (matches(id)) {
            recordMatch(probe);
        } else if (matches.remove(probe)) snapshotDirty = true;
        completeStep();
        return ScanScheduler.Result.MORE;
    }

    /** Completing a pass lets it sleep, including chunks waiting for result capacity. */
    private void completeStep() {
        int chunkX = cursor.chunkX(), chunkZ = cursor.chunkZ();
        if (cursor.advance()) scanned.markClean(chunkX, chunkZ);
    }

    /** Keep stable, near-first results. Remember rejected findings without allocating positions. */
    private void recordMatch(BlockPos pos) {
        if (matches.contains(pos)) return;
        if (matches.size() >= resultLimit()) {
            BlockPos farther = kept.makeRoom(matches, pos), out = farther == null ? pos : farther;
            scanned.recordOmittedMatch(out.getX() >> 4, out.getZ() >> 4);
            if (farther == null) return;
        }
        matches.add(pos.immutable());
        snapshotDirty = true;
    }

    private int resultLimit() { return (int) Math.round(getNumberSetting("maxResults", 1024.0)); }

    @Override
    public void onDisable() {
        service(ScannerService.class).cancel(this);
        closeSubscriptions();
        resetScanner();
    }

    public List<BlockPos> getMatches() {
        if (snapshotDirty) { snapshot = List.copyOf(matches); snapshotDirty = false; }
        return snapshot;
    }

    public boolean matches(String id) {
        if (id == null) {
            return false;
        }
        if (getBooleanSetting("valuableOres", true)
                && (id.endsWith(":diamond_ore") || id.endsWith(":deepslate_diamond_ore")
                        || id.endsWith(":emerald_ore") || id.endsWith(":deepslate_emerald_ore")
                        || id.endsWith(":ancient_debris"))) {
            return true;
        }
        if (getBooleanSetting("commonOres", false)
                && (id.endsWith("_ore") || id.endsWith(":nether_quartz_ore") || id.endsWith(":nether_gold_ore"))) {
            return true;
        }
        if (getBooleanSetting("spawners", true)
                && (id.endsWith(":spawner") || id.endsWith(":trial_spawner"))) {
            return true;
        }
        if (getBooleanSetting("portals", false)
                && (id.endsWith(":nether_portal") || id.endsWith(":end_portal") || id.endsWith(":end_gateway"))) {
            return true;
        }
        if (getBooleanSetting("beacons", false) && id.endsWith(":beacon")) return true;
        return customIds().contains(id);
    }

    /** User-listed block ids, re-parsed only when the setting text changes. */
    private java.util.Set<String> customIds() {
        String raw = getStringSetting("customBlocks", "");
        if (!raw.equals(parsedCustom)) {
            customIds = me.mrhakan.agalarhack.services.ItemIdList.parse(raw);
            parsedCustom = raw;
        }
        return customIds;
    }

    /**
     * Resolves the overlay colour for one matched block.
     *
     * <p>Lives here rather than in the renderer so the parsed override map is cached alongside the
     * other settings-derived state and re-parsed only when the text changes, instead of once per
     * block per frame.
     */
    public int colorFor(String id, int fallback) {
        String raw = getStringSetting("blockColors", "");
        if (!raw.equals(parsedColors)) {
            blockColors = me.mrhakan.agalarhack.services.BlockColorRules.parse(raw);
            parsedColors = raw;
        }
        return me.mrhakan.agalarhack.services.BlockColorRules.resolve(
                blockColors, id, getBooleanSetting("perBlockColors", true), fallback);
    }

    /**
     * Built-in starting points for the custom list. Applying a preset fills the editable setting
     * rather than acting as a hidden filter, so the player can see and adjust exactly what it added.
     */
    public static String presetBlocks(String preset) {
        return switch (preset == null ? "none" : preset.toLowerCase(java.util.Locale.ROOT)) {
            case "ores" -> "coal_ore, deepslate_coal_ore, iron_ore, deepslate_iron_ore, copper_ore, "
                    + "deepslate_copper_ore, gold_ore, deepslate_gold_ore, redstone_ore, deepslate_redstone_ore, "
                    + "lapis_ore, deepslate_lapis_ore, diamond_ore, deepslate_diamond_ore, emerald_ore, "
                    + "deepslate_emerald_ore, nether_quartz_ore, nether_gold_ore, ancient_debris";
            case "ancient_debris" -> "ancient_debris";
            case "spawners" -> "spawner, trial_spawner, creaking_heart";
            case "portals" -> "nether_portal, end_portal, end_portal_frame, end_gateway";
            case "beacons" -> "beacon, conduit";
            case "containers" -> "chest, trapped_chest, barrel, ender_chest, hopper, dispenser, dropper, "
                    + "shulker_box, furnace, blast_furnace, smoker, brewing_stand, crafter";
            case "redstone" -> "redstone_block, repeater, comparator, observer, piston, sticky_piston, "
                    + "dispenser, dropper, hopper, tnt";
            case "valuables" -> "diamond_ore, deepslate_diamond_ore, emerald_ore, deepslate_emerald_ore, "
                    + "ancient_debris, spawner, trial_spawner, beacon, conduit, enchanting_table, anvil";
            default -> "";
        };
    }

    private String signature() {
        return customIds().size() + ":" + getStringSetting("customBlocks", "") + ":"
                + getBooleanSetting("valuableOres", true) + ":"
                + getBooleanSetting("commonOres", false) + ":"
                + getBooleanSetting("spawners", true) + ":"
                + getBooleanSetting("portals", false) + ":"
                + getBooleanSetting("beacons", false) + ":"
                + (int) Math.round(getNumberSetting("horizontalRange", 24.0)) + ":"
                + (int) Math.round(getNumberSetting("verticalRange", 16.0));
    }

    private void trimResults() {
        int max = resultLimit();
        while (matches.size() > max) {
            Iterator<BlockPos> iterator = matches.iterator();
            if (!iterator.hasNext()) {
                return;
            }
            BlockPos removed = iterator.next();
            iterator.remove();
            scanned.recordOmittedMatch(removed.getX() >> 4, removed.getZ() >> 4);
            snapshotDirty = true;
        }
    }

    private void resetScanner() {
        matches.clear();
        kept.clear();
        scanned.clear();
        anchorSet = false;
        snapshot = List.of();
        snapshotDirty = false;
        targetSignature = "";
        parsedColors = null;
        blockColors = java.util.Map.of();
    }
}
