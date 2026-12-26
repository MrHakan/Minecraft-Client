package me.mrhakan.agalarhack.services;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import me.mrhakan.agalarhack.managers.UtilityActionManager;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Walks from chest to chest, taking out what is wanted and putting in what is not. */
public final class ChestRun {
    private final Minecraft mc = Minecraft.getInstance();
    private final Navigator navigator;
    private final RotationService rotations;
    private final UtilityActionManager actions;
    private final String owner;
    private final int priority;

    private final Map<Item, Integer> wants = new LinkedHashMap<>();
    private Predicate<ItemStack> stow = stack -> false;
    private final Deque<BlockPos> left = new ArrayDeque<>();
    /** What was still in each chest when it was closed. Kept from one run to the next. */
    private final Map<BlockPos, Set<Item>> stock = new HashMap<>();
    private BlockPos chest;
    private boolean open;
    private int waited, looks, before;
    /** Ticks to wait for the chest to open before clicking on it once more. */
    private int clicked;

    public ChestRun(Navigator navigator, RotationService rotations, UtilityActionManager actions, String owner, int priority) {
        this.navigator = navigator; this.rotations = rotations; this.actions = actions; this.owner = owner; this.priority = priority;
    }

    /**
     * @param wants  how many of each item to be carrying in the end
     * @param stow   what to leave behind
     * @param chests where to look, in this order
     */
    public void begin(Map<Item, Integer> wants, Predicate<ItemStack> stow, Collection<BlockPos> chests) {
        stop();
        this.wants.putAll(wants);
        this.stow = stow;
        for (BlockPos pos : chests) {
            Set<Item> known = stock.get(pos);
            if (known == null || known.stream().anyMatch(this.wants::containsKey) || stowing()) left.add(pos);
        }
    }

    /** What it looked for and did not find enough of, and how many are missing. */
    public Map<Item, Integer> lacking() {
        Map<Item, Integer> lacking = new LinkedHashMap<>();
        wants.forEach((item, count) -> { if (carried(item) < count) lacking.put(item, count - carried(item)); });
        return lacking;
    }

    public Map<Item, Integer> wants() { return wants; }
    /** Forgets what is in which chest. */
    public void forget() { stock.clear(); }

    public void stop() {
        if (open && mc.player != null && container(mc.player.containerMenu)) mc.player.closeContainer();
        navigator.cancel(owner);
        rotations.release(owner);
        wants.clear();
        left.clear();
        stow = stack -> false;
        chest = null;
        open = false;
    }

    private int carried(Item item) { return mc.player.getInventory().countItem(item); }
    private static boolean container(AbstractContainerMenu menu) { return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu; }

    private boolean stowing() {
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) if (surplus(mc.player.getInventory().getItem(slot))) return true;
        return false;
    }

    private boolean surplus(ItemStack stack) { return !stack.isEmpty() && stow.test(stack); }

    /** One tick of it. False once everything is in hand, or there is no chest left to look in. */
    public boolean tick() {
        if (open) { unpack(); return true; }
        if (navigator.owns(owner) && navigator.active()) return true;
        if (chest == null) {
            if (lacking().isEmpty() && !stowing() || left.isEmpty()) { rotations.release(owner); return false; }
            chest = left.poll();
            waited = looks = clicked = 0;
        }
        open();
        return true;
    }

    private void giveUp() { stock.put(chest, Set.of()); chest = null; }

    private void open() {
        Vec3 eye = mc.player.getEyePosition(), point = navigator.visible(chest);
        if (container(mc.player.containerMenu)) { open = true; waited = 0; before = -1; return; }
        if (point == null || eye.distanceTo(Vec3.atCenterOf(chest)) > mc.player.blockInteractionRange() - 0.3) {
            if (++looks > 3) giveUp();
            else navigator.go(owner, navigator.within(chest, looks - 1));
            return;
        }
        Vec3 way = point.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), pitch = (float) -Math.toDegrees(Math.atan2(way.y, Math.hypot(way.x, way.z)));
        rotations.turnTo(owner, priority, yaw, pitch, 1, Gaze.Pace.CALM);
        // Shut by a cat or a block on top of it, perhaps. There are others.
        if (++waited > 60) { giveUp(); return; }
        if (clicked > 0 && --clicked > 0 || waited < 5 || mc.player.isShiftKeyDown() || RotationMath.apart(yaw, pitch, mc.player.getYRot(), mc.player.getXRot()) > 2) return;
        clicked = 20;
        WorldActions.use(mc, new BlockHitResult(point, WorldActions.faceTowards(chest, eye), chest, false));
    }

    private void unpack() {
        var menu = mc.player.containerMenu;
        if (!container(menu)) { open = false; chest = null; return; }
        // The contents come a moment after the window does.
        if (++waited < 6 || waited % 2 != 0 || !actions.claimContainer(owner, 30)) return;
        int storage = menu.slots.size() - InventoryTransfers.INVENTORY_SIZE;
        if (waited < 400) {
            for (int slot = storage; slot < menu.slots.size(); slot++) {
                ItemStack stack = menu.getSlot(slot).getItem();
                if (!surplus(stack)) continue;
                // The same stack twice in a row: it did not go in, so there is no room for more like it.
                if (slot == before) { before = -1; continue; }
                before = slot;
                if (slot > 0 && full(menu, storage, stack)) continue;
                mc.gameMode.handleContainerInput(menu.containerId, slot, 0, ContainerInput.QUICK_MOVE, mc.player);
                return;
            }
            for (int slot = 0; slot < storage; slot++) {
                ItemStack stack = menu.getSlot(slot).getItem();
                Integer want = stack.isEmpty() ? null : wants.get(stack.getItem());
                if (want == null || carried(stack.getItem()) >= want || mc.player.getInventory().getFreeSlot() < 0 && mc.player.getInventory().getSlotWithRemainingSpace(stack) < 0) continue;
                mc.gameMode.handleContainerInput(menu.containerId, slot, 0, ContainerInput.QUICK_MOVE, mc.player);
                return;
            }
        }
        Set<Item> remaining = new HashSet<>();
        for (int slot = 0; slot < storage; slot++) if (!menu.getSlot(slot).getItem().isEmpty()) remaining.add(menu.getSlot(slot).getItem().getItem());
        stock.put(chest, remaining);
        mc.player.closeContainer();
        open = false;
        chest = null;
    }

    private static boolean full(AbstractContainerMenu menu, int storage, ItemStack stack) {
        for (int slot = 0; slot < storage; slot++) {
            ItemStack there = menu.getSlot(slot).getItem();
            if (there.isEmpty() || ItemStack.isSameItemSameComponents(there, stack) && there.getCount() < there.getMaxStackSize()) return false;
        }
        return true;
    }

    /** Chests, barrels and shulker boxes in a box of the world that is loaded, nearest to the player first. */
    public static List<BlockPos> around(Minecraft mc, BlockPos low, BlockPos high) {
        List<BlockPos> found = new ArrayList<>();
        for (int x = low.getX() >> 4; x <= high.getX() >> 4; x++) for (int z = low.getZ() >> 4; z <= high.getZ() >> 4; z++) {
            var chunk = mc.level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            chunk.getBlockEntities().forEach((pos, entity) -> {
                if ((entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity || entity instanceof ShulkerBoxBlockEntity)
                        && pos.getX() >= low.getX() && pos.getX() <= high.getX() && pos.getY() >= low.getY() && pos.getY() <= high.getY() && pos.getZ() >= low.getZ() && pos.getZ() <= high.getZ()) found.add(pos.immutable());
            });
        }
        BlockPos here = mc.player.blockPosition();
        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(here)));
        return found;
    }
}
