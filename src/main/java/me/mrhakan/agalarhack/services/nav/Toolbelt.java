package me.mrhakan.agalarhack.services.nav;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.InventoryTransfers;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** The tools and spare blocks the player carries: how fast they dig, and getting them into the hand. */
final class Toolbelt {
    static final String OWNER = "navigator";
    static final int PRIORITY = 50;
    /** The pause vanilla leaves after every block that took more than an instant. */
    private static final int PAUSE = 6;
    /** Blocks nobody misses, the least useful first. */
    private static final List<Item> SPARE = List.of(Items.DIRT, Items.NETHERRACK, Items.COARSE_DIRT, Items.TUFF, Items.ANDESITE, Items.DIORITE,
            Items.GRANITE, Items.COBBLED_DEEPSLATE, Items.COBBLESTONE, Items.BLACKSTONE, Items.BASALT, Items.END_STONE, Items.STONE, Items.DEEPSLATE);

    private final Minecraft mc;
    private final InventoryService inventory;
    private final Map<BlockState, Double> ticks = new HashMap<>();
    private int seen = -1;
    /** How many of a block are spoken for and not to be left lying in the landscape. */
    private ToIntFunction<Item> promised = item -> 0;

    Toolbelt(Minecraft mc, InventoryService inventory) {
        this.mc = mc;
        this.inventory = inventory;
    }

    /** Ticks to dig this with the best tool carried, pause included. */
    double ticks(BlockState state) {
        int changes = mc.player.getInventory().getTimesChanged();
        if (changes != seen) { ticks.clear(); seen = changes; }
        return ticks.computeIfAbsent(state, this::work);
    }

    private double work(BlockState state) {
        if (mc.player.getAbilities().instabuild) return PAUSE;
        float hardness = state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (hardness < 0) return Costs.INFINITE;
        if (hardness == 0) return 1;
        int slot = best(state);
        ItemStack stack = slot < 0 ? ItemStack.EMPTY : mc.player.getInventory().getItem(slot);
        double perTick = speed(stack, state) * haste() / hardness / (drops(stack, state) ? 30 : 100);
        return perTick >= 1 ? 1 : Math.ceil(1 / perTick) + PAUSE;
    }

    /** Things that make every tool faster or slower. */
    private double haste() {
        double factor = mc.player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED);
        if (MobEffectUtil.hasDigSpeed(mc.player)) factor *= 1 + (MobEffectUtil.getDigSpeedAmplification(mc.player) + 1) * 0.2;
        var fatigue = mc.player.getEffect(MobEffects.MINING_FATIGUE);
        if (fatigue != null) factor *= Math.pow(0.3, fatigue.getAmplifier() + 1);
        return factor;
    }

    private static boolean drops(ItemStack stack, BlockState state) {
        return !state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state);
    }

    private static double speed(ItemStack stack, BlockState state) {
        double speed = stack.getDestroySpeed(state);
        if (speed > 1) {
            int efficiency = level(stack, Enchantments.EFFICIENCY);
            if (efficiency > 0) speed += efficiency * efficiency + 1;
        }
        return speed;
    }

    static int level(ItemStack stack, net.minecraft.resources.ResourceKey<Enchantment> which) {
        var enchantments = stack.get(DataComponents.ENCHANTMENTS);
        if (enchantments == null) return 0;
        for (Holder<Enchantment> holder : enchantments.keySet()) if (holder.is(which)) return enchantments.getLevel(holder);
        return 0;
    }

    /** The slot that digs this fastest, the hotbar preferred, or -1 when a bare hand is as good. */
    private int best(BlockState state) {
        int best = -1;
        double most = speed(ItemStack.EMPTY, state) / (drops(ItemStack.EMPTY, state) ? 30 : 100) * 1.001;
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            // A tool on its last use is worth more than the block.
            if (stack.isEmpty() || stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= 1) continue;
            double speed = speed(stack, state) / (drops(stack, state) ? 30 : 100);
            // Fetching one out of the pack has to be worth the trouble.
            if (slot >= InventoryTransfers.HOTBAR_SIZE) speed /= 1.5;
            if (speed > most) { most = speed; best = slot; }
        }
        return best;
    }

    /** Whether something carried makes this block drop what it should. */
    boolean canHarvest(BlockState state) {
        if (!state.requiresCorrectToolForDrops()) return true;
        int slot = best(state);
        return slot >= 0 && mc.player.getInventory().getItem(slot).isCorrectToolForDrops(state);
    }

    /** Puts the best tool for this in the hand. False while that is still being done. */
    boolean readyToDig(BlockState state) {
        if (mc.player.getAbilities().instabuild) return true;
        int slot = best(state);
        return slot < 0 || hold(slot);
    }

    void promised(ToIntFunction<Item> promised) { this.promised = promised; }

    /** What to build with first when it does not matter what. Null when there is nothing to spare. */
    Item spare() {
        for (Item item : SPARE) if (spare(item) > 0) return item;
        return null;
    }

    /** How many blocks could be placed. */
    int spareBlocks() {
        int count = 0;
        for (Item item : SPARE) count += spare(item);
        return count;
    }

    private int spare(Item item) {
        int count = 0;
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.is(item)) count += stack.getCount();
        }
        return count == 0 ? 0 : Math.max(0, count - promised.applyAsInt(item));
    }

    /** Puts a spare block in the hand. False while that is still being done, or when there is none. */
    boolean readyToBuild() {
        int best = -1, rank = Integer.MAX_VALUE;
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) {
            int at = SPARE.indexOf(mc.player.getInventory().getItem(slot).getItem());
            if (at < 0 || spare(SPARE.get(at)) == 0) continue;
            if (slot >= InventoryTransfers.HOTBAR_SIZE) at += SPARE.size();
            if (at < rank) { rank = at; best = slot; }
        }
        return best >= 0 && hold(best);
    }

    private boolean hold(int slot) {
        if (slot < InventoryTransfers.HOTBAR_SIZE) return inventory.select(OWNER, PRIORITY, slot, false, true) && inventory.selectedSlot() == slot;
        if (inventory.transfers().busy()) return false;
        int into = -1;
        for (int i = 0; i < InventoryTransfers.HOTBAR_SIZE && into < 0; i++) if (mc.player.getInventory().getItem(i).isEmpty()) into = i;
        if (into < 0) into = Math.max(0, inventory.selectedSlot());
        inventory.transfers().begin(OWNER, PRIORITY, InventoryTransfers.equipPlan(slot, InventoryTransfers.menuSlot(into)), 0);
        return false;
    }

    void putAway() {
        inventory.release(OWNER);
        inventory.transfers().release(OWNER);
    }
}
