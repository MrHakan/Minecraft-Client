package me.mrhakan.agalarhack.services;

import java.util.function.Predicate;
import me.mrhakan.agalarhack.managers.UtilityActionManager;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Bounded local inventory queries and persistent hotbar/use leases.
 * The original player owns the snapshot. Preemption restores before the next owner captures.
 * Manual slot changes cancel the lease and are never overwritten by swap-back.
 */
public final class InventoryService {
    private final Minecraft mc;
    private LocalPlayer observedPlayer;
    private static final EquipmentSlot[] EQUIPMENT = { EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND };
    private final SlotSnapshots<ItemStack> observed = new SlotSnapshots<>(36, ItemStack::matches, ItemStack::copy);
    private final SlotSnapshots<ItemStack> equipment = new SlotSnapshots<>(EQUIPMENT.length, ItemStack::matches, ItemStack::copy);
    private int observedSlot = -1;
    private final InventoryLeaseController<LocalPlayer> leases;
    private final ContainerTransferController transfers;
    public InventoryService(Minecraft mc, UtilityActionManager actions) {
        this.mc = mc;
        transfers = new ContainerTransferController(new ContainerTransferController.Controls() {
            public boolean lets(String owner) { return OpenScreens.lets(mc, owner) || OpenScreens.works(owner) && OpenScreens.containerOpen(mc); }
            /** A module waits with this until the screen closes, unless that would leave somebody waiting who works on behind it. */
            public boolean finishes(String owner) { return lets(owner) || OpenScreens.working(); }
            public boolean ready() {
                return mc.player != null && mc.level != null && mc.player.isAlive()
                        && !OpenScreens.packTaken(mc) && mc.gameMode != null && mc.player.inventoryMenu != null
                        && mc.player.containerMenu == mc.player.inventoryMenu;
            }
            public boolean cursorEmpty() {
                return mc.player == null || mc.player.inventoryMenu.getCarried().isEmpty();
            }
            public int emptyStorageMenuSlot() {
                if (mc.player == null) return -1;
                int free = mc.player.getInventory().getFreeSlot();
                return free < 0 || free >= InventoryTransfers.INVENTORY_SIZE ? -1 : InventoryTransfers.menuSlot(free);
            }
            public void pickup(int menuSlot) { click(menuSlot, 0, net.minecraft.world.inventory.ContainerInput.PICKUP); }
            public void swap(int menuSlot, int hotbarIndex) { click(menuSlot, hotbarIndex, net.minecraft.world.inventory.ContainerInput.SWAP); }
            public void drop(int menuSlot, boolean wholeStack) {
                // Button 1 throws the whole stack, button 0 a single item.
                click(menuSlot, wholeStack ? 1 : 0, net.minecraft.world.inventory.ContainerInput.THROW);
            }
            public boolean ready(int containerId) {
                if (containerId < 0) return ready();
                if (mc.player == null || mc.level == null || !mc.player.isAlive()
                        || mc.gameMode == null || mc.player.containerMenu == null
                        || mc.player.containerMenu.containerId != containerId) return false;
                return mc.player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu
                        || mc.player.containerMenu instanceof net.minecraft.world.inventory.FurnaceMenu
                        || mc.player.containerMenu instanceof net.minecraft.world.inventory.SmithingMenu
                        || mc.player.containerMenu instanceof net.minecraft.world.inventory.EnchantmentMenu
                        || mc.player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu;
            }
            public boolean validSlot(int containerId, int slot) {
                if (containerId < 0) return slot >= 0 && slot <= InventoryTransfers.MENU_OFFHAND;
                return mc.player != null && mc.player.containerMenu != null
                        && mc.player.containerMenu.containerId == containerId && slot >= 0 && slot < mc.player.containerMenu.slots.size();
            }
            public boolean cursorEmpty(int containerId) {
                if (mc.player == null) return true;
                if (containerId < 0) return mc.player.inventoryMenu.getCarried().isEmpty();
                return mc.player.containerMenu != null && mc.player.containerMenu.containerId == containerId
                        && mc.player.containerMenu.getCarried().isEmpty();
            }
            /** On top of more of the same, or four torches at a time would fill the pack with stacks of four. */
            private int withRoomFor(ItemStack carried) {
                for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE && !carried.isEmpty(); slot++) {
                    ItemStack there = mc.player.getInventory().getItem(slot);
                    if (there.getCount() < there.getMaxStackSize() && ItemStack.isSameItemSameComponents(there, carried)) return slot;
                }
                return -1;
            }
            public int returnStorageMenuSlot(int containerId) {
                if (mc.player == null || mc.player.containerMenu == null) return -1;
                var menu = containerId < 0 ? mc.player.inventoryMenu : mc.player.containerMenu;
                if (containerId >= 0 && menu.containerId != containerId) return -1;
                int free = withRoomFor(menu.getCarried());
                if (free < 0) free = mc.player.getInventory().getFreeSlot();
                if (free < 0 || free >= InventoryTransfers.INVENTORY_SIZE) return -1;
                if (menu instanceof net.minecraft.world.inventory.ChestMenu chest) return InventoryTransfers.chestMenuSlot(free, chest.getRowCount());
                InventoryTransfers.PlayerMenuLayout layout = menu instanceof net.minecraft.world.inventory.CraftingMenu
                        ? InventoryTransfers.PlayerMenuLayout.CRAFTING_TABLE
                        : menu instanceof net.minecraft.world.inventory.FurnaceMenu
                                ? InventoryTransfers.PlayerMenuLayout.FURNACE
                                : menu instanceof net.minecraft.world.inventory.SmithingMenu ? InventoryTransfers.PlayerMenuLayout.SMITHING
                                : menu instanceof net.minecraft.world.inventory.EnchantmentMenu ? InventoryTransfers.PlayerMenuLayout.ENCHANTING
                                : InventoryTransfers.PlayerMenuLayout.INVENTORY;
                return InventoryTransfers.menuSlot(free, layout);
            }
            public void pickup(int containerId, int menuSlot, int button) {
                if (mc.gameMode == null || mc.player == null) return;
                int id = containerId < 0 ? mc.player.inventoryMenu.containerId : containerId;
                click(id, menuSlot, button, net.minecraft.world.inventory.ContainerInput.PICKUP);
            }
            private void click(int menuSlot, int button, net.minecraft.world.inventory.ContainerInput input) {
                if (mc.gameMode == null || mc.player == null) return;
                click(mc.player.inventoryMenu.containerId, menuSlot, button, input);
            }
            private void click(int containerId, int menuSlot, int button, net.minecraft.world.inventory.ContainerInput input) {
                if (mc.gameMode == null || mc.player == null) return;
                mc.gameMode.handleContainerInput(containerId, menuSlot, button, input, mc.player);
            }
        }, actions);
        leases = new InventoryLeaseController<>(new InventoryLeaseController.Controls<LocalPlayer>() {
            public LocalPlayer currentPlayer() { return mc.player; }
            public int selected(LocalPlayer player) { return player.getInventory().getSelectedSlot(); }
            public void select(LocalPlayer player, int slot) { player.getInventory().setSelectedSlot(slot); }
            public void use(boolean down) {
                mc.options.keyUse.setDown(down);
                // With a screen open the game does not look at the key.
                if (!down && mc.gui.screen() != null && mc.gameMode != null && mc.player != null && mc.player.isUsingItem()) mc.gameMode.releaseUsingItem(mc.player);
            }
            public boolean physicalUseDown() { return mc.gui.screen() == null && InputStateService.physicallyDown(mc.options.keyUse); }
        }, actions);
    }
    public int selectedSlot() { return mc.player == null ? -1 : mc.player.getInventory().getSelectedSlot(); }
    public int findItem(Item item, boolean hotbar) { return find(stack -> stack.is(item), hotbar); }
    public int findBlock(boolean hotbar) { return find(stack -> stack.getItem() instanceof BlockItem, hotbar); }
    public int findPotion(boolean hotbar) { return find(stack -> stack.has(DataComponents.POTION_CONTENTS), hotbar); }
    public int find(Predicate<ItemStack> predicate, boolean hotbar) {
        if (mc.player == null) return -1;
        for (int slot = 0; slot < (hotbar ? 9 : 36); slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (!stack.isEmpty() && predicate.test(stack)) return slot;
        }
        return -1;
    }
    /** Defensive snapshots; inventory indices are 0..35, not container-menu slot IDs. */
    public ItemStack stackAt(int slot) {
        if (slot < 0 || slot >= 36) throw new IllegalArgumentException("Inventory slot must be 0..35");
        return mc.player == null ? ItemStack.EMPTY : mc.player.getInventory().getItem(slot).copy();
    }
    public ItemStack equipped(EquipmentSlot slot) {
        java.util.Objects.requireNonNull(slot);
        return mc.player == null ? ItemStack.EMPTY : mc.player.getItemBySlot(slot).copy();
    }
    public int findHotbar(Predicate<ItemStack> predicate) { return find(predicate, true); }
    public int findInventory(Predicate<ItemStack> predicate) { return find(predicate, false); }
    public int findFood(boolean allowGolden) { return findFood(allowGolden, true); }
    public int findFood(boolean allowGolden, boolean hotbar) {
        if (mc.player == null) return -1;
        return InventorySelection.best(hotbar ? 9 : 36, -1, slot -> foodScore(slot, allowGolden));
    }

    /** Waste-aware food selection used by AutoEat while keeping inventory ranking centralized. */
    public int findFood(boolean allowGolden, boolean hotbar, int missingHunger, boolean avoidWaste) {
        if (mc.player == null) return -1;
        int missing = Math.max(1, missingHunger);
        return InventorySelection.best(hotbar ? 9 : 36, -1, slot -> {
            double nutrition = foodScore(slot, allowGolden);
            if (nutrition < 0 || !avoidWaste) return nutrition;
            double useful = Math.min(nutrition, missing);
            double waste = Math.max(0, nutrition - missing);
            return useful * 1000.0 - waste;
        });
    }

    /**
     * Nutrition of the food in this slot, by the same rule {@link #findFood} selects on.
     *
     * <p>Public for the same reason {@link #toolScore} is: a caller weighing the slot it is already
     * on against the best one must rank them identically, and a second copy of the rule is how
     * {@code findBestArmor} and {@code ItemScoring} drifted apart.
     *
     * @return the nutrition, or -1 for an empty slot, a non-food, food that does harm, or a golden apple
     *     while those are disallowed - at the baseline {@code findFood} selects above, so a refusal never wins
     */
    public double foodScore(int slot, boolean allowGolden) {
        if (mc.player == null || slot < 0 || slot >= 36) return -1;
        ItemStack stack = mc.player.getInventory().getItem(slot);
        if (stack.isEmpty() || (!allowGolden && (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)))) return -1;
        var food = stack.get(DataComponents.FOOD);
        return food == null || harmful(stack) ? -1 : food.nutrition();
    }

    /** Food that makes hungry, poisons or carries off whoever eats it, and stews, of which nobody knows what they do. */
    private static boolean harmful(ItemStack stack) {
        if (stack.has(DataComponents.SUSPICIOUS_STEW_EFFECTS)) return true;
        var eaten = stack.get(DataComponents.CONSUMABLE);
        return eaten != null && eaten.onConsumeEffects().stream().anyMatch(effect -> effect instanceof TeleportRandomlyConsumeEffect
                || effect instanceof ApplyStatusEffectsConsumeEffect applied && applied.effects().stream().anyMatch(one -> one.getEffect().value().getCategory() == MobEffectCategory.HARMFUL));
    }
    public int findBestTool(BlockState state, int minimumDurability) {
        if (mc.player == null) return -1;
        return InventorySelection.best(9, 1, slot -> toolScore(slot, state, minimumDurability));
    }

    /**
     * How good the tool in this hotbar slot is against this block.
     *
     * <p>Public so a caller weighing the slot it is already on against the best one ranks them by
     * the same rule {@link #findBestTool} ranks by. Writing that rule out a second time is exactly
     * how {@code findBestArmor} and {@code ItemScoring} drifted apart.
     *
     * @return the score, or -1 when the slot is empty or the tool is too damaged to use - below the
     *     baseline {@code findBestTool} selects above, so a refusal can never win
     */
    public double toolScore(int slot, BlockState state, int minimumDurability) {
        if (mc.player == null || slot < 0 || slot >= 9) return -1;
        ItemStack stack = mc.player.getInventory().getItem(slot);
        if (stack.isEmpty() || (stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= minimumDurability)) return -1;
        double speed = stack.getDestroySpeed(state);
        // As the game has it, Efficiency only makes a tool faster at what it is for.
        int efficiency = speed > 1 ? enchantment(stack, Enchantments.EFFICIENCY) : 0;
        if (efficiency > 0) speed += efficiency * efficiency + 1;
        return speed + (stack.isCorrectToolForDrops(state) ? 1000 : 0);
    }
    public boolean owns(String owner) { return leases.owns(owner); }
    /** Inventory-menu click sequences for armour/offhand automation. */
    public ContainerTransferController transfers() { return transfers; }
    public void tick() {
        transfers.tick();
        leases.tick(mc.player != null && mc.level != null && mc.player.isAlive() && OpenScreens.lets(mc, leases.owner()));
        if (observedPlayer != mc.player) {
            observedPlayer = mc.player; observed.clear(); equipment.clear(); observedSlot = -1;
        }
        if (observedPlayer == null) return;
        var events = ClientServices.require(me.mrhakan.agalarhack.events.EventBus.class);
        LocalPlayer player = observedPlayer;
        for (int slot = 0; slot < 36; slot++) {
            var change = observed.update(slot, player.getInventory().getItem(slot));
            // A null previous means this slot has not been looked at yet for this player, which
            // happens on every respawn, dimension change and reconnect. Starting to watch is not a
            // change, so it is seeded rather than announced: reporting it invented a previous value
            // of EMPTY and posted thirty-six events, most of them EMPTY -> EMPTY, which is an event
            // whose own two fields say nothing happened.
            if (change != null && change.previous() != null) {
                events.post(new me.mrhakan.agalarhack.events.ClientEvents.InventoryUpdated(
                        player, slot, change.previous(), change.current()));
            }
            if (observedPlayer != player || mc.player != player) return;
        }
        for (int index = 0; index < EQUIPMENT.length; index++) {
            var slot = EQUIPMENT[index];
            var change = equipment.update(index, player.getItemBySlot(slot));
            if (change != null && change.previous() != null) {
                events.post(new me.mrhakan.agalarhack.events.ClientEvents.EquipmentUpdated(
                        player, slot, change.previous(), change.current()));
            }
            if (observedPlayer != player || mc.player != player) return;
        }
        int selected = selectedSlot();
        if (observedSlot != selected) {
            int previous = observedSlot; observedSlot = selected;
            events.post(new me.mrhakan.agalarhack.events.ClientEvents.SelectedSlotChanged(previous, selected));
        }
    }
    public boolean select(String owner, int priority, int slot, boolean use, boolean restore) {
        if (mc.player == null || mc.level == null || !mc.player.isAlive() || !OpenScreens.lets(mc, owner)) return false;
        boolean uses = use && !sneaksFirst();
        if (!leases.select(owner, priority, slot, uses, restore)) return false;
        // With a screen open the game does not look at the key that was just pressed.
        if (uses && mc.gui.screen() != null && mc.gameMode != null && !mc.player.isUsingItem()) mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
        return true;
    }
    /**
     * With a furnace or a door under the crosshair, using what is in the hand works the furnace or the
     * door instead, unless one is sneaking. Asks for that, and says whether it has yet to take effect.
     */
    private boolean sneaksFirst() {
        if (mc.player.isUsingItem() || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || Navigator.isNatural(mc.level.getBlockState(hit.getBlockPos()))) return false;
        PlayerInputOverrides.hold(PlayerInputOverrides.Key.SNEAK);
        return !mc.player.isShiftKeyDown();
    }
    public void release(String owner) { leases.release(owner); }
    public void reset() { transfers.clear(); leases.clear(); observedPlayer = null; observedSlot = -1; observed.clear(); equipment.clear(); }

    // --- Item scoring adapters -------------------------------------------------------------
    // These translate live 26.4 component data into the pure records in ItemScoring. Attribute
    // values come from the item's own modifiers for the slot it would occupy, so an item that
    // grants nothing in that slot correctly scores as worthless there.

    private static double addedValue(ItemStack stack, EquipmentSlot slot, Holder<Attribute> attribute) {
        double[] total = { 0 };
        stack.forEachModifier(slot, (holder, modifier) -> {
            if (holder == attribute || holder.value() == attribute.value()) {
                // Only flat additions are comparable between candidate items; the multiplied
                // operations depend on the wearer's other gear and are ignored deliberately.
                if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) total[0] += modifier.amount();
            }
        });
        return Double.isFinite(total[0]) ? total[0] : 0;
    }

    /** Single pass over the enchantment component; the level map is small but lookups are frequent. */
    private static int enchantment(ItemStack stack, ResourceKey<Enchantment> key) {
        var enchantments = stack.get(DataComponents.ENCHANTMENTS);
        if (enchantments == null || enchantments.isEmpty()) return 0;
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(key)) return enchantments.getLevel(holder);
        }
        return 0;
    }

    /** Enchantment points against explosions, as vanilla counts them. */
    public static int blastProtection(ItemStack stack) {
        return stack == null || stack.isEmpty() ? 0 : 2 * enchantment(stack, Enchantments.BLAST_PROTECTION) + enchantment(stack, Enchantments.PROTECTION);
    }

    public static double durabilityFraction(ItemStack stack) {
        if (!stack.isDamageableItem()) return 1;
        int max = stack.getMaxDamage();
        return max <= 0 ? 1 : (double) (max - stack.getDamageValue()) / max;
    }

    /** The slot this item is worn in, or null when it is not wearable. */
    public static EquipmentSlot equipmentSlotOf(ItemStack stack) {
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable == null ? null : equippable.slot();
    }

    public static ItemScoring.ArmorStats armorStats(ItemStack stack, EquipmentSlot slot) {
        if (stack == null || stack.isEmpty()) return null;
        return new ItemScoring.ArmorStats(
                addedValue(stack, slot, Attributes.ARMOR),
                addedValue(stack, slot, Attributes.ARMOR_TOUGHNESS),
                addedValue(stack, slot, Attributes.KNOCKBACK_RESISTANCE),
                enchantment(stack, Enchantments.PROTECTION),
                enchantment(stack, Enchantments.PROJECTILE_PROTECTION),
                enchantment(stack, Enchantments.BLAST_PROTECTION),
                enchantment(stack, Enchantments.FIRE_PROTECTION),
                enchantment(stack, Enchantments.THORNS),
                enchantment(stack, Enchantments.UNBREAKING),
                durabilityFraction(stack), stack.isDamageableItem(),
                stack.has(DataComponents.CUSTOM_NAME));
    }

    public static ItemScoring.WeaponStats weaponStats(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        // Player base values; item modifiers are deltas applied on top of them.
        double damage = 1 + addedValue(stack, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE);
        double speed = Attributes.DEFAULT_ATTACK_SPEED + addedValue(stack, EquipmentSlot.MAINHAND, Attributes.ATTACK_SPEED);
        return new ItemScoring.WeaponStats(damage, speed,
                enchantment(stack, Enchantments.SHARPNESS),
                enchantment(stack, Enchantments.SMITE),
                enchantment(stack, Enchantments.BANE_OF_ARTHROPODS),
                enchantment(stack, Enchantments.FIRE_ASPECT),
                enchantment(stack, Enchantments.KNOCKBACK),
                durabilityFraction(stack), stack.isDamageableItem(),
                stack.has(DataComponents.CUSTOM_NAME));
    }

    /**
     * Which damage-enchantment family applies to this target, using the vanilla entity-type tags.
     *
     * <p>Asked through the registry rather than through {@code EntityType.builtInRegistryHolder()},
     * which is deprecated: an intrusive holder is an implementation detail of how built-in registries
     * are populated, and the registry is the supported way to get a holder for a value. It is the
     * same holder object either way for a registered type - {@code wrapAsHolder} returns the
     * registry's own reference - so the tag test is unchanged, and an unregistered type now yields a
     * direct holder that simply has no tags instead of relying on the intrusive one being empty.
     *
     * <p>The tags themselves are data the server sends, bound onto those holders when it arrives. If
     * that binding were missing this would answer GENERIC for everything, with no exception and no
     * log line, and Smite and Bane of Arthropods weighting would silently never apply. That is why
     * the {@code weaponFamilies} game test classifies a real zombie, spider and pig rather than
     * trusting it.
     */
    public static ItemScoring.TargetFamily familyOf(LivingEntity target) {
        if (target == null) return ItemScoring.TargetFamily.GENERIC;
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .wrapAsHolder(target.getType());
        if (type.is(EntityTypeTags.SENSITIVE_TO_SMITE)) return ItemScoring.TargetFamily.UNDEAD;
        if (type.is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)) return ItemScoring.TargetFamily.ARTHROPOD;
        return ItemScoring.TargetFamily.GENERIC;
    }

    public double armorScore(ItemStack stack, EquipmentSlot slot) {
        var stats = armorStats(stack, slot);
        return stats == null ? Double.NEGATIVE_INFINITY : ItemScoring.armorScore(stats);
    }

    public double weaponScore(ItemStack stack, ItemScoring.TargetFamily family, double speedWeight) {
        var stats = weaponStats(stack);
        return stats == null ? Double.NEGATIVE_INFINITY : ItemScoring.weaponScore(stats, family, speedWeight);
    }

    /** Best hotbar weapon for the given target, or -1 when nothing scores above bare fists. */
    public int findBestWeapon(ItemScoring.TargetFamily family, double speedWeight, int minimumDurability) {
        if (mc.player == null) return -1;
        double fists = ItemScoring.weaponScore(new ItemScoring.WeaponStats(1, Attributes.DEFAULT_ATTACK_SPEED,
                0, 0, 0, 0, 0, 1, false, false), family, speedWeight);
        return InventorySelection.best(9, fists, slot -> {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.isEmpty()) return -1;
            if (stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= minimumDurability) return -1;
            return weaponScore(stack, family, speedWeight);
        });
    }

    /**
     * Best replacement for a worn armour piece. Returns the inventory index of a strictly better
     * candidate, or -1 when the equipped piece already wins.
     */
    public int findBestArmor(EquipmentSlot slot, double minimumImprovement, boolean preserveNamed, boolean storageOnly) {
        if (mc.player == null || slot == null) return -1;
        ItemStack worn = mc.player.getItemBySlot(slot);
        // Wings are worn for flying and not for what they stop, and taking them off in the air is a fall. What is cursed does not come off at all.
        if (worn.has(DataComponents.GLIDER) || cursed(worn)) return -1;
        double current = armorScore(worn, slot);
        // The same rule isUpgrade applies, taken from it rather than written out again here. The
        // second copy is what was wrong: it floored an empty slot at negative infinity, which the
        // -1 refusals below clear.
        double baseline = ItemScoring.upgradeBaseline(current, minimumImprovement);
        return InventorySelection.best(InventoryTransfers.INVENTORY_SIZE, baseline, index -> {
            if (storageOnly && InventoryTransfers.isHotbarIndex(index)) return -1;
            ItemStack stack = mc.player.getInventory().getItem(index);
            if (stack.isEmpty() || equipmentSlotOf(stack) != slot) return -1;
            if (preserveNamed && stack.has(DataComponents.CUSTOM_NAME) || cursed(stack)) return -1;
            return armorScore(stack, slot);
        });
    }

    /** Whether it stays on for good once it is worn. */
    private static boolean cursed(ItemStack stack) {
        return net.minecraft.world.item.enchantment.EnchantmentHelper.has(stack, net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }
}
