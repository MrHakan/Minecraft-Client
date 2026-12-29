package me.mrhakan.agalarhack.module.player;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InventoryService;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Eats a golden apple when health runs low. AutoEat is about hunger; this one is about staying alive. */
public final class AutoGapple extends Module {
    private static final String OWNER = "autogapple";
    private static final int PRIORITY = 85;
    /** How long the regeneration of an ordinary apple goes on. What heals later than that is no help now. */
    private static final int SOON = 100;

    /** How much of the apple in the mouth was left to eat a tick ago. */
    private int left = Integer.MAX_VALUE;

    public AutoGapple() { super("AutoGapple", Category.PLAYER, "Eats golden apples from the hotbar or offhand when health runs low"); }

    @Override public void selfSettings() {
        addNumberSetting("health", 12, 1, 20, "Eat at or below this much health, counting what regeneration is about to give back");
        addBooleanSetting("absorption", false, "Also eat whenever no golden hearts are left");
        addBooleanSetting("enchanted", true, "Enchanted golden apples too, once there are no others");
    }

    @Override public void onDisable() { service(InventoryService.class).release(OWNER); }
    @Override public void onDisconnect() { onDisable(); }

    @Override public void onUpdate() {
        InventoryService inventory = service(InventoryService.class);
        if (mc.player == null || mc.gui.screen() != null || !needed()) { inventory.release(OWNER); return; }
        int slot = find(inventory, Items.GOLDEN_APPLE);
        if (slot < 0 && getBooleanSetting("enchanted", true)) slot = find(inventory, Items.ENCHANTED_GOLDEN_APPLE);
        if (slot < 0 || !inventory.select(OWNER, PRIORITY, slot, true, true)) inventory.release(OWNER);
    }

    private int find(InventoryService inventory, Item apple) {
        int slot = inventory.findHotbar(stack -> stack.is(apple));
        // From the offhand it is eaten with whatever is held, as long as that is nothing the key would use up.
        return slot >= 0 || !mc.player.getOffhandItem().is(apple) ? slot
                : inventory.findHotbar(stack -> stack.has(net.minecraft.core.component.DataComponents.WEAPON) || stack.has(net.minecraft.core.component.DataComponents.TOOL));
    }

    private boolean needed() {
        // Once begun it is finished, or the hearts it gives back would stop it halfway. The key is still down when it is,
        // and begins the next one before anybody has asked: that one is not the same, for it has all of itself left.
        boolean eating = service(InventoryService.class).owns(OWNER) && mc.player.isUsingItem() && wanted(mc.player.getUseItem());
        int before = left;
        left = eating ? mc.player.getUseItemRemainingTicks() : Integer.MAX_VALUE;
        if (eating && left < before && before != Integer.MAX_VALUE) return true;
        if (getBooleanSetting("absorption", false) && mc.player.getAbsorptionAmount() <= 0) return true;
        MobEffectInstance healing = mc.player.getEffect(MobEffects.REGENERATION);
        return helps(mc.player.getHealth(), mc.player.getAbsorptionAmount(), healing == null ? -1 : healing.getAmplifier(),
                healing == null ? 0 : healing.isInfiniteDuration() ? SOON : healing.getDuration(), getNumberSetting("health", 12));
    }

    /**
     * Whether another apple does any good. Its regeneration does not add to one that is running, and its golden hearts
     * only fill up what is gone, so while the last one works there is nothing to be had from the next but those hearts.
     *
     * @param amplifier of the regeneration, or -1 without any; an apple gives 1
     */
    static boolean helps(float health, float golden, int amplifier, int ticks, double threshold) {
        int every = amplifier < 0 ? 0 : Math.max(1, 50 >> Math.min(amplifier, 5));
        double coming = every == 0 ? 0 : (double) (Math.min(ticks, SOON) / every);
        return health + coming <= threshold && (amplifier < 1 || golden <= 0);
    }

    private boolean wanted(ItemStack stack) {
        return stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE) && getBooleanSetting("enchanted", true);
    }
}
