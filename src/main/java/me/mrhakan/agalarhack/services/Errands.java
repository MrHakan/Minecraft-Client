package me.mrhakan.agalarhack.services;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.nav.Goal;
import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Longer jobs for the {@link Navigator} and the {@link Harvester}: staying with somebody, doing a round, digging out a space. One at a time. */
public final class Errands {
    public static final String OWNER = "errand";
    /** Blocks handed over at a time. More would only make it look through a longer list every tick. */
    private static final int BATCH = 48, PRIORITY = 46;

    private interface Errand { /** False once it is over. */ boolean tick(); }

    private final Minecraft mc = Minecraft.getInstance();
    private final Navigator navigator;
    private final Harvester harvester;
    private final InventoryService inventory;
    private final RotationService rotations;
    private final ChestRun chests;
    private Errand errand;
    private String what;

    public Errands(Navigator navigator, Harvester harvester, InventoryService inventory, RotationService rotations, me.mrhakan.agalarhack.managers.UtilityActionManager actions) {
        this.navigator = navigator; this.harvester = harvester; this.inventory = inventory; this.rotations = rotations;
        chests = new ChestRun(navigator, rotations, actions, OWNER, PRIORITY);
    }

    /** What it is doing, or null. */
    public String doing() { return errand == null ? null : what; }

    public void stop() {
        errand = null;
        what = null;
        chests.stop();
        harvester.cancel(OWNER);
        navigator.cancel(OWNER);
        inventory.release(OWNER);
        rotations.release(OWNER);
    }

    private void begin(String what, Errand errand) {
        stop();
        harvester.stop();
        navigator.stop();
        this.what = what;
        this.errand = errand;
    }

    public void tick() {
        if (errand == null) return;
        if (mc.player == null || mc.level == null || !mc.player.isAlive()) { stop(); return; }
        // Somebody asked for another journey in the meantime. That one is wanted now.
        if (navigator.active() && !navigator.owns(OWNER) || harvester.active() && !harvester.owns(OWNER)) { errand = null; what = null; chests.stop(); return; }
        // Not in a paused game, nor while the player is in the pack.
        if (OpenScreens.packTaken(mc) && !OpenScreens.containerOpen(mc)) return;
        if (!errand.tick()) stop();
    }

    private static void say(ChatFormatting color, String message) { MessageManager.sendMessagePrefix(color + message); }

    // ---------------------------------------------------------------- following

    /** @param gap how close to stay, in blocks */
    public void follow(String name, int gap) {
        begin("following " + name, new Errand() {
            private BlockPos last;
            private int lost, again;
            @Override public boolean tick() {
                Player target = find(name);
                if (target == null) {
                    // Out of sight. Where they were last seen is the best guess there is.
                    if (last != null && lost == 0) navigator.go(OWNER, Goal.near(last.getX(), last.getY(), last.getZ(), 2));
                    if (++lost < 1200) return true;
                    say(ChatFormatting.RED, "Lost sight of " + name + ".");
                    return false;
                }
                lost = 0;
                BlockPos at = target.blockPosition();
                double far = mc.player.distanceTo(target);
                if (far <= gap + 0.5) { if (navigator.owns(OWNER)) navigator.cancel(OWNER); last = at; return true; }
                if (again > 0) again--;
                // A new way every few blocks they move, sooner the closer they are.
                if (navigator.active() && last != null && (again > 0 || last.closerThan(at, Math.clamp(far / 6, 1.5, 8)))) return true;
                last = at;
                again = 8;
                navigator.go(OWNER, Goal.near(at.getX(), at.getY(), at.getZ(), gap));
                return true;
            }
        });
    }

    public Player find(String name) {
        for (Player player : mc.level.players()) if (player != mc.player && player.getName().getString().equalsIgnoreCase(name)) return player;
        return null;
    }

    // ---------------------------------------------------------------- doing a round

    public void patrol(List<Waypoint> stops) {
        begin("patrolling " + stops.size() + " waypoints", new Errand() {
            private int at = -1, failed;
            @Override public boolean tick() {
                if (navigator.active()) return true;
                if (at >= 0 && navigator.state() == Navigator.State.FAILED) {
                    say(ChatFormatting.GRAY, "Could not get to " + stops.get(at).name() + ": " + navigator.problem() + ".");
                    if (++failed >= stops.size()) { say(ChatFormatting.RED, "None of the waypoints can be reached."); return false; }
                } else failed = 0;
                at = (at + 1) % stops.size();
                Waypoint next = stops.get(at);
                return navigator.go(OWNER, Goal.near(next.x(), next.y(), next.z(), 1));
            }
        });
    }

    // ---------------------------------------------------------------- digging out a space

    /** Digs out every block between two corners, from the top down, or from the near end on for a tunnel. */
    public int clear(BlockPos from, BlockPos to, boolean nearFirst) {
        BlockPos start = mc.player.blockPosition();
        List<BlockPos> cells = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) cells.add(pos.immutable());
        cells.sort(nearFirst ? java.util.Comparator.comparingInt((BlockPos pos) -> Math.abs(pos.getX() - start.getX()) + Math.abs(pos.getZ() - start.getZ())).thenComparingInt(pos -> -pos.getY())
                : java.util.Comparator.comparingInt((BlockPos pos) -> -pos.getY()).thenComparingInt(pos -> pos.getX() * 31 + pos.getZ() / 6 * 6).thenComparingInt(BlockPos::getZ));
        Deque<BlockPos> left = new ArrayDeque<>(cells);
        int all = cells.size();
        begin((nearFirst ? "tunnelling" : "clearing") + " " + all + " blocks", new Errand() {
            private int givenUp;
            private boolean started;
            @Override public boolean tick() {
                if (harvester.owns(OWNER)) return true;
                if (started) givenUp += harvester.givenUp();
                List<BlockPos> batch = new ArrayList<>();
                while (batch.size() < BATCH && !left.isEmpty()) {
                    BlockPos pos = left.peek();
                    if (mc.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
                        if (!batch.isEmpty()) break;
                        // Too far off to see. Nearer first, and then on.
                        if (!navigator.active()) navigator.go(OWNER, Goal.near(pos.getX(), pos.getY(), pos.getZ(), 24));
                        return true;
                    }
                    left.poll();
                    if (diggable(pos)) batch.add(pos);
                }
                if (batch.isEmpty()) {
                    say(givenUp == 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY, "Dug out." + (givenUp == 0 ? "" : " " + givenUp + " blocks could not be reached."));
                    return false;
                }
                started = harvester.clear(OWNER, batch);
                return started;
            }
        });
        return all;
    }

    /** Not what holds something, not what cannot be dug, and nothing that would let a liquid in: the harvester sees to that. */
    private boolean diggable(BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        return !state.isAir() && !state.liquid() && !state.canBeReplaced() && !state.hasBlockEntity() && state.getDestroySpeed(mc.level, pos) >= 0;
    }

    // ---------------------------------------------------------------- stocking up

    private static int count(net.minecraft.world.entity.player.Player player, Item item) { return player.getInventory().countItem(item); }

    /**
     * Fills up to a kit from the chests around, or around a waypoint called base when there are none here.
     *
     * @param swap first puts away everything the kit does not have, and what is over
     */
    public void stockUp(String name, Map<Item, Integer> kit, boolean swap, Waypoint home) {
        begin("getting the kit " + name, new Errand() {
            private boolean travelled, putAway = !swap, taking;
            @Override public boolean tick() {
                if (!taking && navigator.active()) return true;
                if (chests.tick()) return true;
                if (taking && putAway) {
                    var lacking = chests.lacking();
                    if (lacking.isEmpty()) say(ChatFormatting.GREEN, "You have the kit " + name + ".");
                    else say(ChatFormatting.YELLOW, "The kit " + name + " is short of " + ChatFormatting.WHITE + names(lacking) + ChatFormatting.YELLOW + ".");
                    return false;
                }
                var around = near(24);
                if (around.isEmpty()) {
                    if (home == null || travelled) { say(ChatFormatting.RED, "There are no chests here" + (home == null ? ", and no waypoint called base to go to." : ".")); return false; }
                    travelled = true;
                    navigator.go(OWNER, Goal.near(home.x(), home.y(), home.z(), 3));
                    return true;
                }
                if (!putAway) {
                    putAway = true;
                    // Tools are what one works with, so one of each stays whether the kit has it or not.
                    chests.begin(Map.of(), stack -> !stack.isDamageableItem() && count(mc.player, stack.getItem()) - stack.getCount() >= kit.getOrDefault(stack.getItem(), 0), around);
                    return true;
                }
                taking = true;
                chests.forget();
                chests.begin(kit, stack -> false, around);
                return true;
            }
        });
    }

    private List<BlockPos> near(int range) {
        BlockPos here = mc.player.blockPosition();
        return ChestRun.around(mc, here.offset(-range, -range, -range), here.offset(range, range, range));
    }

    public static String names(Map<Item, Integer> items) {
        String list = items.entrySet().stream().limit(6).map(entry -> entry.getValue() + " " + new ItemStack(entry.getKey()).getHoverName().getString()).collect(java.util.stream.Collectors.joining(", "));
        return items.size() > 6 ? list + " and " + (items.size() - 6) + " more" : list;
    }

    // ---------------------------------------------------------------- working a field

    /** Goes round everything that grows near here, again and again, and puts what it brings in into chests beside the field. */
    public void farm(int radius) {
        BlockPos middle = mc.player.blockPosition();
        begin("farming", new Errand() {
            private List<BlockPos> work = new ArrayList<>();
            private BlockPos going;
            private final java.util.Set<BlockPos> skip = new java.util.HashSet<>();
            private int rest, wait, taken;
            private boolean storing;
            /** The chests there are when none of them takes any more and the pack is full as well. */
            private List<BlockPos> full;
            /** What it is on its way to pick up, where that lay when it set out, and for how long it has been at it. */
            private ItemEntity fetching;
            private BlockPos lay;
            private int chasing, tried;
            private final java.util.Set<Integer> left = new java.util.HashSet<>();
            @Override public boolean tick() {
                if (storing) {
                    if (chests.tick()) return true;
                    storing = false;
                    rest = 0;
                    if (!pack()) return true;
                    if (full == null) say(ChatFormatting.YELLOW, "The pack is full, and nothing more of it goes into the chests here. Farming goes on once there is room in the pack or another chest.");
                    full = near(24);
                }
                if (full != null) {
                    // Going round them again would change nothing. Whether somebody has emptied one shows only when it is opened, so every few minutes it looks.
                    if (pack() && ++rest < 6000 && (rest % 20 != 0 || near(24).size() == full.size())) return true;
                    rest = 0;
                    if (pack()) { store(); return true; }
                    full = null;
                }
                if (fetching != null) {
                    // Up and down does not count. On water it does that all the time.
                    boolean gone = !fetching.isAlive() || fetching.getBlockX() != lay.getX() || fetching.getBlockZ() != lay.getZ() || Math.abs(fetching.getY() - lay.getY()) > 2;
                    // The way there leads nowhere any more, or to something that cannot be had.
                    if (gone || ++chasing > 300) {
                        if (!gone) left.add(fetching.getId());
                        navigator.cancel(OWNER);
                        fetching = null;
                    }
                }
                if (wait > 0) { wait--; return true; }
                double reach = mc.player.blockInteractionRange() - 0.3;
                Vec3 eye = mc.player.getEyePosition();
                // Whatever is in reach is done in passing.
                for (BlockPos pos : WorldActions.nearest(eye, Math.min(4.5, reach))) {
                    if (Fieldwork.ripe(mc.level, pos)) { Fieldwork.harvest(mc, pos); taken++; wait = 1; return true; }
                    if (Fieldwork.bare(mc.level, pos) && plant(pos)) { wait = 2; return true; }
                }
                if (navigator.active()) return true;
                if (going != null) {
                    if (navigator.state() == Navigator.State.FAILED || work.contains(going) && pending(going)) skip.add(going);
                    going = null;
                }
                if (pack() && !near(24).isEmpty()) { store(); return true; }
                ItemEntity loot = lying(radius, left);
                if (loot != null) {
                    if (loot != fetching) chasing = tried = 0;
                    fetching = loot;
                    lay = loot.blockPosition();
                    BlockPos hole = hole(loot);
                    // Reached into from beside, one side after the other. What cannot be had that way stays there.
                    if (hole != null && tried >= 20) { left.add(loot.getId()); fetching = null; }
                    else navigator.go(OWNER, hole != null ? Fieldwork.beside(mc.level, hole, tried++ / 5) : Goal.lying(loot.getBlockX(), loot.getBlockY(), loot.getBlockZ()));
                    wait = 4;
                    return true;
                }
                if (rest > 0) { rest--; return true; }
                work.removeIf(pos -> !pending(pos) || skip.contains(pos));
                if (work.isEmpty()) {
                    for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-radius, -4, -radius), middle.offset(radius, 4, radius))) if (pending(pos) && !skip.contains(pos)) work.add(pos.immutable());
                    if (work.isEmpty()) {
                        // Nothing is ripe. Things grow slowly, so there is no hurry to look again.
                        skip.clear();
                        left.clear();
                        if (taken > 0 && !near(24).isEmpty()) { store(); return true; }
                        rest = 200;
                        return true;
                    }
                }
                BlockPos here = mc.player.blockPosition();
                going = work.stream().min(java.util.Comparator.comparingDouble(pos -> pos.distSqr(here))).orElseThrow();
                navigator.go(OWNER, navigator.within(going, 1));
                return true;
            }
            /**
             * The water it fell into, if that is what waters a field. Climbing out of there ends in a hop, and a
             * hop tramples the farmland it ends on. Things sink to the bottom first and bob above the surface later.
             */
            private BlockPos hole(ItemEntity loot) {
                for (BlockPos in : List.of(loot.blockPosition(), BlockPos.containing(loot.getX(), loot.getY() - 0.3, loot.getZ())))
                    if (mc.level.getFluidState(in).is(net.minecraft.tags.FluidTags.WATER) && Fieldwork.beside(mc.level, in, 0) != null) return in;
                return null;
            }
            private boolean pending(BlockPos pos) { return Fieldwork.ripe(mc.level, pos) || Fieldwork.bare(mc.level, pos) && seeds(pos); }
            private boolean seeds(BlockPos ground) {
                BlockState state = mc.level.getBlockState(ground);
                return inventory.findInventory(stack -> Fieldwork.seed(state, stack)) >= 0;
            }
            private boolean plant(BlockPos ground) {
                BlockState state = mc.level.getBlockState(ground);
                if (inventory.findHotbar(stack -> Fieldwork.seed(state, stack)) < 0) {
                    int slot = inventory.findInventory(stack -> Fieldwork.seed(state, stack));
                    if (slot < 0 || inventory.transfers().busy()) return false;
                    int into = inventory.findHotbar(ItemStack::isEmpty);
                    inventory.transfers().begin(OWNER, PRIORITY, InventoryTransfers.equipPlan(slot, InventoryTransfers.menuSlot(into < 0 ? 8 : into)), 0);
                    return true;
                }
                return Fieldwork.plant(mc, inventory, OWNER, ground);
            }
            private boolean pack() { return mc.player.getInventory().getFreeSlot() < 0; }
            /** Everything a field gives, but for a stack of each kind to plant with. */
            private void store() {
                taken = 0;
                storing = true;
                fetching = null;
                chests.forget();
                chests.begin(Map.of(), stack -> CROPS.contains(stack.getItem()) && (stack.is(Items.WHEAT) || stack.is(Items.SUGAR_CANE) || count(mc.player, stack.getItem()) - stack.getCount() >= 32), near(24));
            }
        });
    }

    private static final java.util.Set<Item> CROPS = java.util.Set.of(Items.WHEAT, Items.WHEAT_SEEDS, Items.CARROT, Items.POTATO, Items.POISONOUS_POTATO, Items.BEETROOT, Items.BEETROOT_SEEDS, Items.NETHER_WART, Items.SUGAR_CANE);

    /** The nearest thing off a field that has come to rest. While it falls there is no way to where it is. */
    private ItemEntity lying(double radius, java.util.Set<Integer> without) {
        ItemEntity best = null;
        double nearest = radius * radius;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity item) || !CROPS.contains(item.getItem().getItem()) || item.distanceToSqr(mc.player) >= nearest || item.getAge() < 10
                    || without.contains(item.getId()) || !item.onGround() && !item.isInWater() && item.getAge() < 200) continue;
            nearest = item.distanceToSqr(mc.player);
            best = item;
        }
        return best;
    }

    // ---------------------------------------------------------------- seeing the villagers

    /** Calls on every villager around in turn, and leaves the trading to {@link me.mrhakan.agalarhack.module.player.AutoTrade}. */
    public void callOnVillagers(int radius) {
        BlockPos middle = mc.player.blockPosition();
        begin("calling on the villagers", new Errand() {
            private final java.util.Set<Integer> seen = new java.util.HashSet<>();
            private AbstractVillager next;
            private int tries, waited, called, asked;
            @Override public boolean tick() {
                if (mc.player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu) {
                    if (next != null) { called++; next = null; }
                    // Closed by the module once there is nothing more to be had here.
                    return true;
                }
                if (next == null) {
                    next = nearest();
                    tries = waited = asked = 0;
                    if (next == null) { say(ChatFormatting.GREEN, "Called on " + called + " villagers."); return false; }
                    seen.add(next.getId());
                }
                if (!next.isAlive() || next.isRemoved()) { next = null; return true; }
                if (next.distanceTo(mc.player) > 2.6 || !mc.player.hasLineOfSight(next)) {
                    if (navigator.active()) return true;
                    if (++tries > 6) { next = null; return true; }
                    BlockPos at = next.blockPosition();
                    navigator.go(OWNER, Goal.near(at.getX(), at.getY(), at.getZ(), 1));
                    return true;
                }
                navigator.cancel(OWNER);
                Vec3 way = next.getEyePosition().subtract(mc.player.getEyePosition());
                float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), pitch = (float) -Math.toDegrees(Math.atan2(way.y, Math.hypot(way.x, way.z)));
                rotations.turnTo(OWNER, PRIORITY, yaw, pitch, 4, Gaze.Pace.CALM);
                // Asleep, a child, or out of work: such a one does not open.
                if (++waited > 50) { next = null; return true; }
                if (waited >= 4 && waited >= asked && RotationMath.apart(yaw, pitch, mc.player.getYRot(), mc.player.getXRot()) < 8) {
                    asked = waited + 15;
                    var hit = new net.minecraft.world.phys.EntityHitResult(next, next.getEyePosition());
                    if (mc.gameMode.interact(mc.player, next, hit, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction()) MeleeSwing.swing(mc);
                }
                return true;
            }
            private AbstractVillager nearest() {
                AbstractVillager best = null;
                for (var entity : mc.level.entitiesForRendering()) {
                    if (!(entity instanceof AbstractVillager villager) || villager.isBaby() || seen.contains(villager.getId()) || !villager.blockPosition().closerThan(middle, radius)) continue;
                    if (best == null || villager.distanceToSqr(mc.player) < best.distanceToSqr(mc.player)) best = villager;
                }
                return best;
            }
        });
    }
}
