package me.mrhakan.agalarhack.module.player;

import java.util.Set;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.InventoryTransfers;
import me.mrhakan.agalarhack.services.NotificationService;
import me.mrhakan.agalarhack.services.combat.BlastMath;
import me.mrhakan.agalarhack.services.combat.Blasts;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Keeps a totem of undying in the offhand and can hand the slot back when the danger passes. */
public class AutoTotem extends Module {
    private static final String OWNER = "autototem";
    /** Above AutoArmor: staying alive outranks wearing a slightly better helmet. */
    private static final int PRIORITY = 90;

    private int cooldown;
    private int restoreIndex = -1;
    private Item restoreItem;
    private int lastReportedCount = -1;

    public AutoTotem() {
        super("AutoTotem", Category.PLAYER, "Keeps a totem of undying in the offhand and reports how many are left");
    }

    @Override
    public void selfSettings() {
        addChoiceSetting("mode", "health", "Always hold a totem, or only once health drops", "always", "health");
        addNumberSetting("health", 12, 1, 40, "Equip at or below this combined health and absorption");
        addNumberSetting("restoreMargin", 6, 0, 20, "Extra health above the threshold before the offhand is handed back");
        addBooleanSetting("restore", true, "Return the previous offhand item once health has recovered");
        addNumberSetting("delay", 2, 0, 40, "Ticks to wait between offhand swaps");
        addBooleanSetting("explosions", true, "Take a totem as soon as a crystal nearby could kill you, whatever health is left");
        addBooleanSetting("falling", true, "Take a totem while falling far enough to die of it");
        addChoiceSetting("otherwise", "leave", "What to hold in the offhand while no totem is needed", "leave", "golden_apple", "end_crystal", "shield");
        addBooleanSetting("warnWhenEmpty", true, "Notify once when no totem is left in the inventory");
    }

    @Override
    public void onEnable() { reset(); }

    @Override
    public void onDisable() {
        reset();
        service(InventoryService.class).transfers().release(OWNER);
        setDisplayName(null);
    }

    @Override public void onDisconnect() { onDisable(); }

    private void reset() {
        cooldown = 0;
        restoreIndex = -1;
        restoreItem = null;
        lastReportedCount = -1;
    }

    @Override
    public void onUpdate() {
        InventoryService inventory = service(InventoryService.class);
        var transfers = inventory.transfers();
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) { setDisplayName(null); return; }

        int available = countTotems();
        boolean holding = mc.player.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.TOTEM_OF_UNDYING);
        setDisplayName("AutoTotem [" + (available + (holding ? 1 : 0)) + "]");
        warnIfEmpty(available, holding);

        // Deliberately not gated on transfers.busy(): AutoTotem outranks AutoArmor and is allowed to
        // take the channel from it. The controller rejects self-preemption, so an in-flight totem
        // swap still completes untouched.
        if (cooldown > 0) { cooldown--; return; }

        boolean wanted = wantsTotem();
        if (!wanted && !transfers.owns(OWNER) && (!holding || recovered()) && holdOther(inventory)) return;
        if (holding) {
            if (!wanted && recovered()) tryRestore(inventory);
            return;
        }
        // Our own swap is still running, so the offhand holds no totem yet for a reason we already
        // know. Without this the module read its own half-finished plan as the player having done
        // something: with the click delay set to 0 the cooldown expires before the three-click plan
        // lands, the next tick cleared what to put back, and the restore setting then did nothing at
        // all - the displaced item simply stayed in the bag. A delay of one or more hid it, because
        // the second click fills the offhand before the cooldown runs out.
        if (transfers.owns(OWNER)) return;
        // A totem that leaves the offhand without us moving it was consumed or taken by the player.
        restoreIndex = -1;
        restoreItem = null;
        if (!wanted || available <= 0) return;

        int source = inventory.findItem(Items.TOTEM_OF_UNDYING, false);
        if (source < 0) return;
        equip(inventory, source);
    }

    private void equip(InventoryService inventory, int source) {
        var transfers = inventory.transfers();
        ItemStack displaced = mc.player.getItemBySlot(EquipmentSlot.OFFHAND);
        Item displacedItem = displaced.isEmpty() ? null : displaced.getItem();
        boolean started;
        if (InventoryTransfers.isHotbarIndex(source)) {
            // A single atomic swap; the displaced item lands in the totem's old hotbar slot.
            started = transfers.swapHotbar(OWNER, PRIORITY, InventoryTransfers.MENU_OFFHAND, source);
        } else {
            started = transfers.begin(OWNER, PRIORITY,
                    InventoryTransfers.equipPlan(source, InventoryTransfers.MENU_OFFHAND));
        }
        if (!started) return;
        cooldown = (int) Math.round(getNumberSetting("delay", 2));
        restoreIndex = displacedItem == null ? -1 : source;
        restoreItem = displacedItem;
    }

    /** Only undoes a swap this module made, and only if the item is still where it was put. */
    private void tryRestore(InventoryService inventory) {
        if (!getBooleanSetting("restore", true) || restoreIndex < 0 || restoreItem == null) return;
        if (!inventory.stackAt(restoreIndex).is(restoreItem)) { restoreIndex = -1; restoreItem = null; return; }
        var transfers = inventory.transfers();
        boolean started = InventoryTransfers.isHotbarIndex(restoreIndex)
                ? transfers.swapHotbar(OWNER, PRIORITY, InventoryTransfers.MENU_OFFHAND, restoreIndex)
                : transfers.begin(OWNER, PRIORITY,
                        InventoryTransfers.equipPlan(restoreIndex, InventoryTransfers.MENU_OFFHAND));
        if (!started) return;
        cooldown = (int) Math.round(getNumberSetting("delay", 2));
        restoreIndex = -1;
        restoreItem = null;
    }

    /** Fills the offhand with what was asked for. True when it is there already or on its way. */
    private boolean holdOther(InventoryService inventory) {
        Item other = switch (getStringSetting("otherwise", "leave")) {
            case "golden_apple" -> Items.GOLDEN_APPLE;
            case "end_crystal" -> Items.END_CRYSTAL;
            case "shield" -> Items.SHIELD;
            default -> null;
        };
        if (other == null) return false;
        if (mc.player.getItemBySlot(EquipmentSlot.OFFHAND).is(other)) return true;
        int source = inventory.findItem(other, false);
        if (source < 0) return false;
        equip(inventory, source);
        return true;
    }

    private boolean wantsTotem() {
        if (!"health".equalsIgnoreCase(getStringSetting("mode", "health"))) return true;
        return health() <= getNumberSetting("health", 12) || inDanger(0);
    }

    /** Whether something under way could take everything that is left, give or take this much. */
    private boolean inDanger(double margin) {
        if (mc.player.getAbilities().invulnerable) return false;
        double left = health() - margin;
        if (getBooleanSetting("falling", true) && !mc.player.isFallFlying() && !mc.player.isInWater()
                && mc.player.fallDistance - mc.player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE) >= left) return true;
        if (!getBooleanSetting("explosions", true)) return false;
        for (EndCrystal crystal : mc.level.getEntitiesOfClass(EndCrystal.class, mc.player.getBoundingBox().inflate(12))) {
            if (Blasts.damage(mc.player, Vec3.ZERO, crystal.position(), BlastMath.CRYSTAL, Set.of()) >= left) return true;
        }
        return false;
    }

    /** Hysteresis keeps the offhand from flickering while health hovers around the threshold. */
    private boolean recovered() {
        return health() >= getNumberSetting("health", 12) + getNumberSetting("restoreMargin", 6) && !inDanger(2);
    }

    private double health() {
        return mc.player.getHealth() + mc.player.getAbsorptionAmount();
    }

    private int countTotems() {
        int count = 0;
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.is(Items.TOTEM_OF_UNDYING)) count += stack.getCount();
        }
        return count;
    }

    private void warnIfEmpty(int available, boolean holding) {
        if (!getBooleanSetting("warnWhenEmpty", true)) return;
        int total = available + (holding ? 1 : 0);
        if (total == lastReportedCount) return;
        if (total == 0 && lastReportedCount > 0) {
            service(NotificationService.class).publish(NotificationService.Type.WARNING, "No totems left");
        }
        lastReportedCount = total;
    }
}
