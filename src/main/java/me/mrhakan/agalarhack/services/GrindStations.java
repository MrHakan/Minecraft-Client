package me.mrhakan.agalarhack.services;

import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * The crafting table and furnace a plan uses, and the station menu AutoGrind opened and must close.
 * Moved out of {@link GrindExecutor} in 2.0.05; it reaches the executor's shared state through
 * {@code g}.
 */
final class GrindStations {
    private final GrindExecutor g;
    BlockPos craftingTablePos;
    BlockPos furnacePos;
    int ownedStationMenuId = -1;

    GrindStations(GrindExecutor g) {
        this.g = g;
    }

    /** Stations there turned out to be no way to, and furnaces with somebody's things in them. */
    final java.util.Set<BlockPos> outOfReach = new java.util.HashSet<>();
    boolean ownsMenu() { return ownedStationMenuId >= 0; }
    void ownMenu() { ownedStationMenuId = g.client.player.containerMenu.containerId; }

    /** So many steps away a station is as good as here, and so many are still worth going back for one. */
    static final int AT_HAND = 8, FAR = 24;

    /** The one there is right here, or null: the one used last before any other. */
    BlockPos atHand(GrindExecutor.Station station) {
        BlockPos last = last(station);
        return last != null && steps(last) <= AT_HAND ? last : g.reach.findNearbyBlock(station.block);
    }

    /** The one right here, or else the one used last, wherever that is. */
    BlockPos known(GrindExecutor.Station station) {
        BlockPos here = atHand(station);
        return here != null ? here : last(station);
    }

    /** The one used last, as long as it stands and there is a way to it. */
    private BlockPos last(GrindExecutor.Station station) {
        BlockPos pos = stationPosition(station);
        return pos != null && g.client.level.getBlockState(pos).is(station.block) && !outOfReach.contains(pos) ? pos : null;
    }

    int steps(BlockPos pos) { return g.client.player.blockPosition().distManhattan(pos); }

    /** What a plan may count on. */
    GrindExecutionPlan.Near near(GrindExecutor.Station station) {
        if (atHand(station) != null) return GrindExecutionPlan.Near.HERE;
        BlockPos pos = known(station);
        return pos != null && (g.autoTravel || g.survival) && steps(pos) <= FAR ? GrindExecutionPlan.Near.BACK : GrindExecutionPlan.Near.NONE;
    }

    BlockPos stationPosition(GrindExecutor.Station station) {
        return station == GrindExecutor.Station.TABLE ? craftingTablePos : furnacePos;
    }

    void stationPosition(GrindExecutor.Station station, BlockPos pos) {
        if (station == GrindExecutor.Station.TABLE) craftingTablePos = pos == null ? null : pos.immutable();
        else furnacePos = pos == null ? null : pos.immutable();
    }

    boolean stationMenuOpen(GrindExecutor.Station station) {
        if (g.client.player == null) return false;
        return station == GrindExecutor.Station.TABLE
                ? g.client.player.containerMenu instanceof CraftingMenu
                : g.client.player.containerMenu instanceof FurnaceMenu;
    }

    boolean closeOwnedStationMenu() {
        if (ownedStationMenuId < 0 || g.client == null || g.client.player == null) return false;
        if (g.client.player.containerMenu != null && g.client.player.containerMenu.containerId == ownedStationMenuId) {
            // Hiding the screen alone leaves LocalPlayer.containerMenu bound to the station. A
            // later recipe then sees a ghost CraftingMenu while the transfer service correctly
            // refuses clicks because no container screen is visible. Use vanilla's close path so
            // the close packet, local menu reset and screen lifecycle stay in sync.
            g.client.player.closeContainer();
            ownedStationMenuId = -1;
            g.rotations.release(GrindExecutor.OWNER);
            g.inventory.release(GrindExecutor.OWNER);
            return true;
        }
        if (g.client.player.containerMenu == null || g.client.player.containerMenu.containerId != ownedStationMenuId) {
            ownedStationMenuId = -1;
        }
        return false;
    }
}
