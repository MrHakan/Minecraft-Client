package me.mrhakan.agalarhack.module.player;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Moves a storage container into the inventory one stack at a time, as shift-clicking each would. */
public final class ChestStealer extends Module {
    public ChestStealer() { super("ChestStealer", Category.PLAYER, "Takes everything out of the chest you open, and leaves the menus of servers alone"); }

    private int wait;
    /** The menu that was looked at last, and whether it is the inside of something. */
    private AbstractContainerMenu open;
    private boolean storage;

    @Override public void selfSettings() {
        addNumberSetting("delay", 2, 0, 20, "Ticks between stacks");
        addBooleanSetting("close", true, "Close the container once it is empty");
        addBooleanSetting("keepNamed", false, "Leave renamed items where they are");
    }

    @Override public void onEnable() { wait = 0; }

    @Override public void onUpdate() {
        if (mc.player == null || mc.gameMode == null || !(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)
                || !(mc.player.containerMenu instanceof ChestMenu || mc.player.containerMenu instanceof ShulkerBoxMenu)) {
            wait = 0;
            open = null;
            return;
        }
        if (open != mc.player.containerMenu) {
            open = mc.player.containerMenu;
            storage = open instanceof ShulkerBoxMenu || namedByTheGame(screen.getTitle()) || looksInto(open.slots.size() - 36);
        }
        if (!storage) return;
        if (wait-- > 0 || !AgalarHackClient.UTILITY_ACTIONS.claimContainer("cheststealer", 20)) return;
        var menu = mc.player.containerMenu;
        boolean full = false;
        for (int slot = 0; slot < menu.slots.size() - 36; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.isEmpty() || getBooleanSetting("keepNamed", false) && stack.has(DataComponents.CUSTOM_NAME)) continue;
            if (!fits(stack)) { full = true; continue; }
            mc.gameMode.handleContainerInput(menu.containerId, slot, 0, ContainerInput.QUICK_MOVE, mc.player);
            wait = (int) getNumberSetting("delay", 2);
            return;
        }
        // With a full pack the rest is for the player to sort out, who can hardly do that with the chest shut in front of them.
        if (!full && getBooleanSetting("close", true)) mc.player.closeContainer();
    }

    private boolean fits(ItemStack stack) {
        var inventory = mc.player.getInventory();
        return inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(stack) >= 0;
    }

    /**
     * Servers make their menus out of chests and call them what they like. What the game itself opens has a name out of
     * its own language file, unless somebody has given the chest one on an anvil.
     */
    private static boolean namedByTheGame(Component title) {
        return title.getContents() instanceof TranslatableContents name
                && (name.getKey().startsWith("container.") || name.getKey().startsWith("entity.minecraft.") || name.getKey().startsWith("item.minecraft."));
    }

    /** Whether a chest, a barrel or a cart with as much room as this is under the crosshair: then a name of its own is only a name. */
    private boolean looksInto(int slots) {
        if (mc.hitResult instanceof EntityHitResult hit) return hit.getEntity() instanceof ContainerEntity cart && cart.getContainerSize() == slots;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        var state = mc.level.getBlockState(hit.getBlockPos());
        return state.getBlock() instanceof ChestBlock ? slots == (state.getValue(ChestBlock.TYPE) == ChestType.SINGLE ? 27 : 54)
                : state.getBlock() instanceof BarrelBlock && slots == 27;
    }
}
