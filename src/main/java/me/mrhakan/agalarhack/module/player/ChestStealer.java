package me.mrhakan.agalarhack.module.player;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;

/** Moves a storage container into the inventory one stack at a time, as shift-clicking each would. */
public final class ChestStealer extends Module {
    public ChestStealer() { super("ChestStealer", Category.PLAYER, "Takes everything out of the chest you open"); }

    private int wait;

    @Override public void selfSettings() {
        addNumberSetting("delay", 2, 0, 20, "Ticks between stacks");
        addBooleanSetting("close", true, "Close the container once it is empty");
        addBooleanSetting("keepNamed", false, "Leave renamed items where they are");
    }

    @Override public void onEnable() { wait = 0; }

    @Override public void onUpdate() {
        if (mc.player == null || mc.gameMode == null || !(mc.gui.screen() instanceof AbstractContainerScreen<?>)
                || !(mc.player.containerMenu instanceof ChestMenu || mc.player.containerMenu instanceof ShulkerBoxMenu)) {
            wait = 0;
            return;
        }
        if (wait-- > 0 || !AgalarHackClient.UTILITY_ACTIONS.claimContainer("cheststealer", 20)) return;
        var menu = mc.player.containerMenu;
        int storage = menu.slots.size() - 36;
        for (int slot = 0; slot < storage; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.isEmpty() || getBooleanSetting("keepNamed", false) && stack.has(DataComponents.CUSTOM_NAME) || !fits(stack)) continue;
            mc.gameMode.handleContainerInput(menu.containerId, slot, 0, ContainerInput.QUICK_MOVE, mc.player);
            wait = (int) getNumberSetting("delay", 2);
            return;
        }
        if (getBooleanSetting("close", true)) mc.player.closeContainer();
    }

    private boolean fits(ItemStack stack) {
        var inventory = mc.player.getInventory();
        return inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(stack) >= 0;
    }
}
