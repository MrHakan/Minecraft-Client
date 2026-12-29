package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.ItemStack;

/** Smelts or cooks one item in an open furnace and collects the result. Moved out of {@link GrindExecutor} in 2.0.04; it reaches the executor's shared state through {@code g}. */
final class GrindSmeltTask implements TaskRunner.Task {
    private static final int COLD_TICKS = 20;
    private final GrindExecutor g;

    private final String output;
    private final String inputItem;
    private final int goal;
    private final int rawIron;
    private final int coal;
    private boolean initialized;
    private boolean outputClickQueued;
    private int initialIngotCount;
    private int initialCoalCount;
    private int outputCountBeforeClick;
    private int resultWaitTicks;
    private int coldTicks;
    private GrindOpenStationTask reopen;
    private String movementReason;
    private String failureReason;

    GrindSmeltTask(GrindExecutor g, String output, int goal, int rawIron, int coal) {
        this.g = g;
        this.output = output; this.inputItem = GrindBook.smeltInput(output); this.goal = goal; this.rawIron = rawIron; this.coal = coal;
    }
    @Override public String name() { return "smelt " + output + " (" + g.items.count(output) + "/" + goal + ")"; }
    @Override public boolean satisfied() {
        // Keep the station task alive until its final output/recovery click is acknowledged by
        // the shared transfer controller, for the same reason as GrindCraftTask above.
        return g.items.count(output) >= goal && !g.inventory.transfers().owns(GrindExecutor.OWNER);
    }
    @Override public int budgetTicks() { return Math.min(140_000, Math.max(TaskRunner.DEFAULT_BUDGET_TICKS, rawIron * 220 + 4_000)); }

    @Override public boolean tick() {
        movementReason = null;
        if (failureReason != null) return false;
        if (satisfied()) return true;
        if (!(g.client.player.containerMenu instanceof FurnaceMenu menu)) {
            // While another furnace is being got, whatever is open belongs to that, such as the table it is made at.
            if (reopen == null && g.stations.closeOwnedStationMenu()) return true;
            // It closed with the work half done: a fight, or a knock away from it. Back to it, then.
            if (g.autoTravel) {
                if (reopen == null) reopen = new GrindOpenStationTask(g, GrindExecutor.Station.FURNACE);
                if (reopen.satisfied()) { reopen = null; return true; }
                boolean going = reopen.tick();
                movementReason = reopen.blockedReason();
                failureReason = reopen.failureReason();
                return going;
            }
            movementReason = "Open the nearby furnace and run .grind resume.";
            return true;
        }
        reopen = null;
        g.stations.ownMenu();
        if (g.inventory.transfers().busy()) {
            if (g.inventory.transfers().recoveryBlocked()) movementReason = g.items.inventoryRecoveryReason();
            return true;
        }
        int menuId = menu.containerId;
        if (!initialized) {
            String[] mine = { inputItem, GrindBook.COAL, output };
            for (int slot = 0; slot < mine.length; slot++) {
                ItemStack left = menu.getSlot(slot).getItem();
                // The same things from an earlier try go into this one.
                if (left.isEmpty() || GrindItems.countStack(left, mine[slot]) > 0) continue;
                if (g.stations.furnacePos == null || !g.protectedBlock(g.stations.furnacePos)) {
                    if (g.autoTravel && g.stations.furnacePos != null) {
                        // Somebody's dinner. That stays where it is, and this goes into another furnace, or a new one.
                        GrindExecutor.LOGGER.info("AutoGrind leaves the furnace at {} alone: there is {} in it", GrindExecutor.coordinates(g.stations.furnacePos), left);
                        g.stations.outOfReach.add(g.stations.furnacePos);
                        g.stations.stationPosition(GrindExecutor.Station.FURNACE, null);
                        g.stations.closeOwnedStationMenu();
                        return true;
                    }
                    failureReason = "the nearby furnace already contains items; AutoGrind left them untouched";
                    return false;
                }
                g.inventory.transfers().beginClicks(GrindExecutor.OWNER, GrindExecutor.PRIORITY, menuId,
                        new ContainerTransferController.Click[]{new ContainerTransferController.Click(slot, 0)}, 0);
                return true;
            }
            initialIngotCount = g.items.count(output);
            initialCoalCount = g.items.count(GrindBook.COAL);
            initialized = true;
        }
        if (outputClickQueued) {
            if (satisfied()) return true;
            if (g.items.count(output) <= outputCountBeforeClick) {
                resultWaitTicks++;
                if (resultWaitTicks > 10 && !menu.getSlot(2).getItem().isEmpty()) {
                    outputClickQueued = false;
                    resultWaitTicks = 0;
                    return true;
                }
                if (resultWaitTicks > 40) {
                    failureReason = "the furnace output did not reach the inventory";
                    return false;
                }
                return true;
            }
            outputClickQueued = false;
        }
        ItemStack result = menu.getSlot(2).getItem();
        if (!result.isEmpty()) {
            if (!output.equals(
                    GrindBook.generic(BuiltInRegistries.ITEM.getKey(result.getItem()).toString()))) {
                failureReason = "the furnace contains an unrelated output; AutoGrind left it untouched";
                return false;
            }
            outputCountBeforeClick = g.items.count(output);
            if (!g.inventory.transfers().beginClicks(GrindExecutor.OWNER, GrindExecutor.PRIORITY, menuId,
                    new ContainerTransferController.Click[]{new ContainerTransferController.Click(2, 0)}, 0)) return true;
            outputClickQueued = true;
            resultWaitTicks = 0;
            return true;
        }

        ItemStack input = menu.getSlot(0).getItem();
        if (!input.isEmpty() && !inputItem.equals(
                GrindBook.generic(BuiltInRegistries.ITEM.getKey(input.getItem()).toString()))) {
            failureReason = "the furnace input is not raw iron; AutoGrind left it untouched";
            return false;
        }
        ItemStack fuel = menu.getSlot(1).getItem();
        if (!fuel.isEmpty() && !GrindBook.COAL.equals(
                GrindBook.generic(BuiltInRegistries.ITEM.getKey(fuel.getItem()).toString()))) {
            failureReason = "the furnace fuel slot contains an unrelated item; AutoGrind left it untouched";
            return false;
        }

        // Raw iron already cooking, output waiting in the result slot, and ingots already
        // collected all count toward the same task. This lets a resumed task continue after
        // the click queue was safely cancelled when a station screen closed.
        int produced = Math.max(0, g.items.count(output) - initialIngotCount);
        int availableOutput = 0;
        ItemStack pendingOutput = menu.getSlot(2).getItem();
        if (!pendingOutput.isEmpty()) availableOutput = pendingOutput.getCount();
        int inputInFurnace = input.isEmpty() ? 0 : input.getCount();
        int remainingRaw = Math.max(0, rawIron - produced - availableOutput - inputInFurnace);
        int fuelMoved = Math.max(0, initialCoalCount - g.items.count(GrindBook.COAL));
        int remainingFuel = Math.max(0, coal - fuelMoved);
        // Coal that went into a furnace that is gone burns no more. What counts is whether this one is lit; how
        // that stands arrives a little after the items do, so it has to stay cold for a while.
        coldTicks = inputInFurnace > 0 && remainingFuel == 0 && fuel.isEmpty() && !menu.isLit() ? coldTicks + 1 : 0;
        if (coldTicks > COLD_TICKS) remainingFuel = Math.ceilDiv(inputInFurnace, 8);
        int rawSlotRoom = Math.max(0, 64 - inputInFurnace);
        int loadRaw = Math.min(remainingRaw, rawSlotRoom);
        if (loadRaw > 0 || remainingFuel > 0) {
            if (g.items.count(inputItem) < loadRaw || g.items.count(GrindBook.COAL) < remainingFuel) {
                failureReason = "missing raw iron or coal in the inventory for the remaining smelting batch";
                return false;
            }
            List<ContainerTransferController.Click> clicks = new ArrayList<>();
            if (loadRaw > 0 && !appendFurnaceInput(clicks, inputItem, loadRaw, 0)
                    || remainingFuel > 0 && !appendFurnaceInput(clicks, GrindBook.COAL, remainingFuel, 1)) {
                failureReason = "could not prepare the remaining raw iron or coal for smelting";
                return false;
            }
            if (!g.inventory.transfers().beginClicks(GrindExecutor.OWNER, GrindExecutor.PRIORITY, menuId,
                    clicks.toArray(ContainerTransferController.Click[]::new), 0)) return true;
            return true;
        }
        return true;
    }

    private boolean appendFurnaceInput(List<ContainerTransferController.Click> clicks,
            String ingredient, int amount, int furnaceSlot) {
        return g.items.appendIngredientClicks(clicks, ingredient, java.util.Collections.nCopies(amount, furnaceSlot),
                InventoryTransfers.PlayerMenuLayout.FURNACE, true);
    }

    @Override public String blockedReason() { return movementReason; }
    @Override public String failureReason() { return failureReason; }
    @Override public void cancel() { g.inventory.transfers().release(GrindExecutor.OWNER); }
}
