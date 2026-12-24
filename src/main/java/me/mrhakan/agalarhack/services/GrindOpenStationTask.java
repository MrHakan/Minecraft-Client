package me.mrhakan.agalarhack.services;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.BlockHitResult;

/** Opens a placed crafting table or furnace, placing a portable one first when none is in reach. Moved out of {@link GrindExecutor} in 2.0.04; it reaches the executor's shared state through {@code g}. */
final class GrindOpenStationTask implements TaskRunner.Task {
    private final GrindExecutor g;

    private final GrindExecutor.Station station;
    private boolean interactionIssued;
    private SurvivalTasks.ItemGoalTask portableSupply;
    private GrindPlaceStationTask portablePlacement;
    private int waitTicks;
    private String movementReason;
    private String failureReason;

    GrindOpenStationTask(GrindExecutor g, GrindExecutor.Station station) {
        this.g = g;
        this.station = station;
    }
    @Override public String name() { return "open " + station.item; }

    @Override public boolean satisfied() {
        if (!g.stations.stationMenuOpen(station)) return false;
        if (interactionIssued) g.stations.ownedStationMenuId = g.client.player.containerMenu.containerId;
        return true;
    }

    @Override public boolean tick() {
        movementReason = null;
        if (failureReason != null) return false;
        if (satisfied()) return true;
        // Making the station first may need another one's screen, which is that task's to open and close.
        if (portableSupply != null && portablePlacement == null && !portableSupply.satisfied()) return supply();
        if (portablePlacement != null && !portablePlacement.satisfied()) return place();
        if (g.client.gui.screen() != null) {
            if (g.stations.closeOwnedStationMenu()) return true;
            movementReason = "Close the open screen before AutoGrind can open " + station.item + ".";
            return true;
        }
        if (g.client.player.containerMenu != g.client.player.inventoryMenu) return true;
        if (interactionIssued) {
            if (++waitTicks > 40) {
                failureReason = "vanilla did not open the " + station.item + " menu";
                return false;
            }
            return true;
        }
        BlockPos pos = g.stations.stationPosition(station);
        if (pos == null || !g.client.level.getBlockState(pos).is(station.block) || g.stations.outOfReach.contains(pos)) {
            pos = g.reach.findNearbyBlock(station.block);
            g.stations.stationPosition(station, pos);
        }
        // One left behind further than this is not worth walking back to with the makings of another in the pack.
        if (pos != null && g.autoTravel && portablePlacement == null && g.client.player.blockPosition().distManhattan(pos) > FAR && canMakeAnother()) {
            pos = null;
            // Forgotten altogether, or the old one would pass for the new one having been put down.
            g.stations.stationPosition(station, null);
        }
        if (pos == null) {
            if (g.autoTravel || g.survival) {
                if (portableSupply == null) portableSupply = new SurvivalTasks.ItemGoalTask(g, station.item, 1, false);
                if (!portableSupply.satisfied()) return supply();
                if (portablePlacement == null) portablePlacement = new GrindPlaceStationTask(g, station);
                if (!portablePlacement.satisfied()) return place();
                pos = g.stations.stationPosition(station);
            } else {
                failureReason = "no placed " + station.item + " was found in loaded chunks nearby"; return false;
            }
        }
        if (!g.reach.withinReach(pos) || g.reach.hitTarget(pos) == null) {
            if (g.travel.moveNear(pos)) return true;
            if (g.autoTravel && !g.navigator.active()) {
                // No way to this one. Another, or a new one right here.
                g.stations.outOfReach.add(pos.immutable());
                g.stations.stationPosition(station, null);
                portableSupply = null;
                portablePlacement = null;
                return true;
            }
            movementReason = g.travel.movementProblem("Target " + station.item + " at " + GrindExecutor.coordinates(pos)
                    + " is out of reach or out of sight; switch on .grind travel or move closer.");
            return true;
        }
        g.travel.cancelMovement();
        g.reach.aimAt(pos);
        if (!g.reach.aimedAt(pos)) return true;
        BlockHitResult hit = g.reach.hitTarget(pos);
        if (hit == null) {
            movementReason = "Target " + station.item + " at " + GrindExecutor.coordinates(pos)
                    + " is blocked from direct interaction.";
            return true;
        }
        int handSlot = safeInteractionSlot();
        if (handSlot < 0) {
            movementReason = "Free a hotbar slot or keep a non-block item there before opening " + station.item + ".";
            return true;
        }
        if (!g.inventory.select(GrindExecutor.OWNER, GrindExecutor.PRIORITY, handSlot, false, true)) return true;
        if (g.client.gameMode == null) return true;
        g.client.gameMode.useItemOn(g.client.player, InteractionHand.MAIN_HAND, hit);
        g.inventory.release(GrindExecutor.OWNER);
        g.rotations.release(GrindExecutor.OWNER);
        interactionIssued = true;
        return true;
    }

    private boolean supply() {
        boolean going = portableSupply.tick();
        movementReason = portableSupply.blockedReason();
        failureReason = portableSupply.failureReason();
        return going;
    }

    private boolean place() {
        boolean going = portablePlacement.tick();
        movementReason = portablePlacement.blockedReason();
        failureReason = portablePlacement.failureReason();
        return going;
    }

    private static final int FAR = 24;

    private boolean canMakeAnother() {
        return g.items.count(station.item) > 0 || (station == GrindExecutor.Station.TABLE
                ? g.items.count(GrindBook.PLANKS) + 4 * g.items.count(GrindBook.LOG) >= 8 : g.items.count(GrindBook.COBBLESTONE) >= 16);
    }

    private int safeInteractionSlot() {
        for (int slot = 0; slot < InventoryTransfers.HOTBAR_SIZE; slot++) {
            if (g.inventory.stackAt(slot).isEmpty()) return slot;
        }
        for (int slot = 0; slot < InventoryTransfers.HOTBAR_SIZE; slot++) {
            if (!(g.inventory.stackAt(slot).getItem() instanceof BlockItem)) return slot;
        }
        return -1;
    }

    @Override public String blockedReason() { return movementReason; }
    @Override public String failureReason() { return failureReason; }
    @Override public void cancel() {
        if (portableSupply != null) portableSupply.cancel();
        if (portablePlacement != null) portablePlacement.cancel();
        g.travel.cancelMovement(); g.rotations.release(GrindExecutor.OWNER); g.inventory.release(GrindExecutor.OWNER); g.stations.closeOwnedStationMenu();
    }
}
