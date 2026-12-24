package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import me.mrhakan.agalarhack.services.nav.SearchPattern;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Gets one of an item that is only found in the chests of a bastion: goes looking for one, and then
 * through its chests one after the other.
 *
 * <p>A bastion is told by its bricks, which grow nowhere. Chests that stand among other blocks, such as
 * those of a fortress or of another player, are left alone.
 */
final class GrindLootTask implements TaskRunner.Task {
    private static final Set<Block> BRICKS = Set.of(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.GILDED_BLACKSTONE);
    /** How far from where it began to look, and how far apart two passes are. */
    private static final int RADIUS = 800, SPACING = 160;

    private final GrindExecutor g;
    final String item;
    private final Set<BlockPos> done = new HashSet<>();
    private final Set<Long> seen = new HashSet<>();
    private BlockPos chest, bastion;
    private SurvivalTasks.OpenTask open;
    private List<SearchPattern.Corner> way;
    private int corner, look, refused;
    private String blocked;

    GrindLootTask(GrindExecutor g, String item) { this.g = g; this.item = item; }

    @Override public String name() {
        return chest != null ? "look through a bastion chest at " + GrindExecutor.coordinates(chest) + ", " + done.size() + " done"
                : bastion != null ? "go to the bastion at " + GrindExecutor.coordinates(bastion) : "look for a bastion, " + seen.size() + " chunks seen";
    }
    @Override public boolean satisfied() { return g.items.count(item) > 0 && !g.inventory.transfers().owns(GrindExecutor.OWNER); }
    @Override public int budgetTicks() { return 180_000; }
    @Override public String blockedReason() { return blocked; }
    @Override public void cancel() {
        g.inventory.transfers().release(GrindExecutor.OWNER);
        g.stations.closeOwnedStationMenu();
        g.travel.cancelMovement();
        open = null;
    }

    @Override public boolean tick() {
        blocked = null;
        if (g.client.level.dimension() != Level.NETHER) { blocked = "Enter the Nether to look for a bastion, then .grind resume."; return true; }
        if (g.inventory.transfers().busy()) return true;
        if (chest == null) chest = nextChest();
        if (chest != null) { rummage(); return true; }
        if (g.stations.closeOwnedStationMenu()) return true;
        if (bastion == null && --look <= 0) { look = 20; survey(); }
        if (bastion != null) {
            // Its chests are only known once the parts of it they are in are loaded.
            if (!g.client.player.blockPosition().closerThan(bastion, 24) && g.travel.moveBeside(bastion, 12)) return true;
            bastion = null;
            g.travel.cancelMovement();
            return true;
        }
        explore();
        return true;
    }

    private void rummage() {
        if (open == null) open = new SurvivalTasks.OpenTask(g, chest, ChestMenu.class);
        if (!open.satisfied()) {
            open.tick();
            if (open.blockedReason() != null) {
                GrindExecutor.LOGGER.info("AutoGrind left the chest at {}: {}", GrindExecutor.coordinates(chest), open.blockedReason());
                next();
            }
            return;
        }
        ChestMenu menu = (ChestMenu) g.client.player.containerMenu;
        // The contents come a moment after the window does.
        if (++refused < 8) return;
        for (int slot = 0; slot < menu.getRowCount() * 9; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (GrindItems.countStack(stack, item) == 0) continue;
            int free = g.client.player.getInventory().getFreeSlot();
            if (free < 0) { blocked = "Free a slot for the " + item + " in the chest at " + GrindExecutor.coordinates(chest) + "."; return; }
            // The pack begins after the chest, which may be a double one.
            int into = InventoryTransfers.chestMenuSlot(free, menu.getRowCount());
            g.inventory.transfers().beginClicks(GrindExecutor.OWNER, GrindExecutor.PRIORITY, menu.containerId, new ContainerTransferController.Click[] {
                    new ContainerTransferController.Click(slot, 0), new ContainerTransferController.Click(into, 0) }, 0);
            if (refused > 400) { GrindExecutor.LOGGER.info("AutoGrind could not take the {} out of the chest at {}", item, GrindExecutor.coordinates(chest)); next(); }
            return;
        }
        next();
    }

    private void next() {
        g.stations.closeOwnedStationMenu();
        done.add(chest);
        chest = null;
        open = null;
        refused = 0;
    }

    private BlockPos nextChest() {
        BlockPos here = g.client.player.blockPosition(), best = null;
        int cx = here.getX() >> 4, cz = here.getZ() >> 4;
        for (int x = cx - 6; x <= cx + 6; x++) for (int z = cz - 6; z <= cz + 6; z++) {
            var chunk = g.client.level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (var entry : chunk.getBlockEntities().entrySet()) {
                BlockPos pos = entry.getKey();
                if (!(entry.getValue() instanceof ChestBlockEntity) || done.contains(pos) || best != null && best.distSqr(here) <= pos.distSqr(here) || !amongBricks(pos)) continue;
                best = pos.immutable();
            }
        }
        return best;
    }

    private boolean amongBricks(BlockPos pos) {
        int bricks = 0;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-4, -3, -4), pos.offset(4, 3, 4))) if (BRICKS.contains(g.client.level.getBlockState(near).getBlock()) && ++bricks >= 4) return true;
        return false;
    }

    /** Looks at every chunk once, by what kinds of block are in it at all, which is quick. */
    private void survey() {
        BlockPos here = g.client.player.blockPosition();
        int cx = here.getX() >> 4, cz = here.getZ() >> 4, range = g.client.options.getEffectiveRenderDistance();
        for (int x = cx - range; x <= cx + range; x++) for (int z = cz - range; z <= cz + range; z++) {
            var chunk = g.client.level.getChunkSource().getChunkNow(x, z);
            if (chunk == null || !seen.add(net.minecraft.world.level.ChunkPos.pack(x, z))) continue;
            for (int index = 0; index < chunk.getSectionsCount() && bastion == null; index++) {
                var section = chunk.getSection(index);
                if (section.hasOnlyAir() || !section.maybeHas(state -> BRICKS.contains(state.getBlock()))) continue;
                BlockPos corner = new BlockPos(x << 4, chunk.getSectionYFromSectionIndex(index) << 4, z << 4);
                // The kinds listed are those there once were. One has to be there still.
                for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(15, 15, 15))) if (BRICKS.contains(chunk.getBlockState(pos).getBlock())) { bastion = pos.immutable(); break; }
            }
            if (bastion != null) { GrindExecutor.LOGGER.info("AutoGrind saw a bastion at {}", GrindExecutor.coordinates(bastion)); return; }
        }
    }

    private void explore() {
        if (way == null) {
            BlockPos here = g.client.player.blockPosition();
            way = new ArrayList<>(SearchPattern.spiral(here.getX(), here.getZ(), RADIUS, SPACING));
        }
        if (corner >= way.size()) { blocked = "Found no bastion within " + RADIUS + " blocks. Go somewhere else in the Nether, then .grind resume."; way = null; corner = 0; return; }
        var to = way.get(corner);
        int x = (int) to.x(), z = (int) to.z();
        if (Math.hypot(g.client.player.getX() - x, g.client.player.getZ() - z) < 12 || !g.travel.moveToColumn(x, z)) { g.travel.cancelMovement(); corner++; }
    }
}
