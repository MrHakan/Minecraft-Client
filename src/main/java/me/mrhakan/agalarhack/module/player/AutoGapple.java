package me.mrhakan.agalarhack.module.player;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InventoryService;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Eats a golden apple when health runs low. AutoEat is about hunger; this one is about staying alive. */
public final class AutoGapple extends Module {
    private static final String OWNER = "autogapple";
    private static final int PRIORITY = 85;

    public AutoGapple() { super("AutoGapple", Category.PLAYER, "Eats golden apples from the hotbar or offhand when health runs low"); }

    @Override public void selfSettings() {
        addNumberSetting("health", 12, 1, 20, "Eat at or below this much health");
        addBooleanSetting("absorption", false, "Also eat whenever no golden hearts are left");
        addBooleanSetting("enchanted", true, "Enchanted golden apples too, and first");
    }

    @Override public void onDisable() { service(InventoryService.class).release(OWNER); }
    @Override public void onDisconnect() { onDisable(); }

    @Override public void onUpdate() {
        InventoryService inventory = service(InventoryService.class);
        if (mc.player == null || mc.gui.screen() != null || !needed()) { inventory.release(OWNER); return; }
        int slot = getBooleanSetting("enchanted", true) ? inventory.findHotbar(stack -> stack.is(Items.ENCHANTED_GOLDEN_APPLE)) : -1;
        if (slot < 0) slot = inventory.findHotbar(this::wanted);
        // From the offhand it is eaten with whatever is held, as long as that is nothing the key would use up.
        if (slot < 0 && wanted(mc.player.getOffhandItem())) slot = inventory.findHotbar(stack -> stack.has(net.minecraft.core.component.DataComponents.WEAPON) || stack.has(net.minecraft.core.component.DataComponents.TOOL));
        if (slot < 0 || !inventory.select(OWNER, PRIORITY, slot, true, true)) inventory.release(OWNER);
    }

    private boolean needed() {
        // Once begun it is finished, or the hearts it gives back would stop it halfway.
        if (service(InventoryService.class).owns(OWNER) && mc.player.isUsingItem() && wanted(mc.player.getUseItem())) return true;
        return mc.player.getHealth() <= getNumberSetting("health", 12) || getBooleanSetting("absorption", false) && mc.player.getAbsorptionAmount() <= 0;
    }

    private boolean wanted(ItemStack stack) {
        return stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE) && getBooleanSetting("enchanted", true);
    }
}
