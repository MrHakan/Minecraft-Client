package me.mrhakan.agalarhack.services.builder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.managers.UtilityActionManager;
import me.mrhakan.agalarhack.services.Buildings;
import me.mrhakan.agalarhack.services.ChestRun;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.InventoryTransfers;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;
import me.mrhakan.agalarhack.services.RotationService;
import me.mrhakan.agalarhack.services.TargetSelection;
import me.mrhakan.agalarhack.services.WorldActions;
import me.mrhakan.agalarhack.services.nav.Goal;
import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Builds a {@link Site} block by block: digs out what is in the way, lays one layer after the other,
 * fetches what runs out from chests nearby or digs it up, and looks over the whole of it at the end.
 */
public final class Builder {
    public static final String OWNER = "builder";
    private static final int PRIORITY = 48, BATCH = 48, SCAN = 20_000, MOST_ROUNDS = 4;
    /** Tries at getting to a block before it is put off, and blocks around the site to look for chests in. */
    private static final int TRIES = 3, CHEST_RANGE = 24, GATHER_RANGE = 96, LITTER_RANGE = 8;

    public enum Phase { IDLE, CLEARING, BUILDING, FETCHING, WAITING, DONE }

    /**
     * @param clear  dig out what is in the way
     * @param chests take what is missing from chests near the site
     * @param gather dig up what is missing and can be dug up
     * @param delay  ticks between two blocks
     */
    public record Preferences(boolean clear, boolean chests, boolean gather, int delay) { }

    private final Minecraft mc = Minecraft.getInstance();
    private final Navigator navigator;
    private final Harvester harvester;
    private final InventoryService inventory;
    private final RotationService rotations;
    private Supplier<Preferences> wishes = () -> new Preferences(true, true, true, 2);

    private Site site;
    private ClientLevel world;
    private Phase phase = Phase.IDLE;
    private String waitingFor;
    /** Where in the site the search for things in the way has got to, from the top down. */
    private int scan;
    private int layer, rounds, clock, pause, placed, placedBefore, tidied;
    private final List<BlockPos> todo = new ArrayList<>(), later = new ArrayList<>();
    private final Map<BlockPos, Integer> tries = new HashMap<>();
    private BlockPos aim, heading;
    private Placing.Click chosen;
    private int aiming;
    /** Where the player stood when it began, which is somewhere one can get back down to. */
    private BlockPos began;
    /** The last click it meant to make, for {@link #detail}. */
    private String doing;
    private boolean down;
    private final Set<Item> unavailable = new HashSet<>();
    /** What there was no room for in the pack, not even for one, while it waits for some. */
    private Item cramped;
    /** How many blocks had been put down when the pack was full the last time. */
    private int placedWhenFull;
    /** What the navigator put down on the way, beside the site. */
    private final Set<BlockPos> scaffold = new HashSet<>();
    /** Spare blocks put up to build against, and the cell each is for. */
    private final Map<BlockPos, BlockPos> props = new HashMap<>();
    private final ChestRun chests;

    public Builder(Navigator navigator, Harvester harvester, InventoryService inventory, RotationService rotations, UtilityActionManager actions) {
        this.navigator = navigator; this.harvester = harvester; this.inventory = inventory; this.rotations = rotations;
        chests = new ChestRun(navigator, rotations, actions, OWNER, PRIORITY);
        Predicate<BlockPos> ours = pos -> running() && site.built(mc.level, pos);
        navigator.keep(ours);
        Buildings buildings = new Buildings(pos -> running() && (site.contains(pos) || scaffold.contains(pos)));
        harvester.leave(pos -> running() && (site.contains(pos) || digging != null && harvester.owns(OWNER) && buildings.holds(pos)));
        navigator.placed(pos -> { if (running() && navigator.owns(OWNER) && !site.contains(pos)) scaffold.add(pos.immutable()); });
    }

    public void preferences(Supplier<Preferences> wishes) { this.wishes = wishes; }

    public Site site() { return site; }
    public Phase phase() { return phase; }
    public boolean running() { return site != null && mc.level != null && mc.level == world && phase != Phase.IDLE && phase != Phase.DONE; }
    /** Blocks put down since the start. */
    public int placed() { return placed; }

    public void load(Site site) {
        stop();
        this.site = site;
        world = mc.level;
    }

    public void unload() { stop(); site = null; }

    public boolean start() {
        if (site == null || mc.level != world) return false;
        harvester.stop();
        navigator.stop();
        scan = site.size() - 1;
        layer = -1;
        rounds = placed = placedBefore = pause = 0;
        todo.clear(); later.clear(); tries.clear(); unavailable.clear(); scaffold.clear(); props.clear(); picking = null; leftLying.clear(); chests.forget(); tidied = 0;
        began = mc.player.blockPosition();
        cramped = null;
        placedWhenFull = -1;
        down = false;
        aim = heading = null;
        digging = null;
        phase = Phase.CLEARING;
        return true;
    }

    public void stop() {
        if (phase == Phase.IDLE) return;
        phase = Phase.IDLE;
        letGo();
    }

    private void letGo() {
        harvester.cancel(OWNER);
        navigator.cancel(OWNER);
        inventory.release(OWNER);
        inventory.transfers().release(OWNER);
        chests.stop();
        rotations.release(OWNER);
        digging = null;
        picking = null;
        aim = heading = null;
    }

    private static void say(ChatFormatting color, String message) { MessageManager.sendMessagePrefix(color + message); }

    /** What it is doing, in a few words. */
    public String describe() {
        if (site == null) return "nothing loaded";
        return switch (phase) {
            case IDLE -> site.name + " is ready to be built";
            case CLEARING -> "clearing the ground for " + site.name;
            case BUILDING -> "building " + site.name + ", layer " + (Math.max(0, layer) + 1) + " of " + site.height + ", " + placed + " blocks placed";
            case FETCHING -> "fetching " + names(chests.lacking());
            case WAITING -> "waiting for " + waitingFor;
            case DONE -> site.name + " is built";
        };
    }

    /** What it is up to, for a log or a failing test. */
    public String detail() { return describe() + ", todo " + todo.size() + ", later " + later.size() + ", heading " + heading + ", aim " + aim + ", click " + doing + ", props " + props + ", navigator " + navigator.state() + " " + navigator.problem() + ", " + harvester.describe(); }

    static String names(Map<Item, Integer> items) {
        String list = items.entrySet().stream().limit(6).map(entry -> entry.getValue() + " " + new ItemStack(entry.getKey()).getHoverName().getString()).collect(Collectors.joining(", "));
        return items.size() > 6 ? list + " and " + (items.size() - 6) + " more" : list;
    }

    public void tick() {
        if (!running()) { if (phase != Phase.IDLE && phase != Phase.DONE) stop(); return; }
        if (mc.player == null || !mc.player.isAlive()) { stop(); return; }
        if (navigator.active() && !navigator.owns(OWNER) && !harvester.owns(OWNER) || harvester.active() && !harvester.owns(OWNER)) {
            phase = Phase.IDLE;
            chests.stop();
            say(ChatFormatting.GRAY, "Building stopped, something else is travelling. " + ".build start goes on.");
            return;
        }
        clock++;
        if (inventory.transfers().busy()) return;
        switch (phase) {
            case CLEARING -> clearing();
            case BUILDING -> building();
            case FETCHING -> fetching();
            case WAITING -> waiting();
            default -> { }
        }
    }

    // ---------------------------------------------------------------- the ground

    private void clearing() {
        if (harvester.owns(OWNER) || navigator.owns(OWNER) && navigator.active()) return;
        if (!wishes.get().clear()) { nextLayer(); return; }
        List<BlockPos> batch = new ArrayList<>();
        for (int looked = 0; scan >= 0 && looked < SCAN && batch.size() < BATCH; looked++) {
            BlockPos pos = site.cell(scan);
            if (!loaded(pos)) {
                if (!batch.isEmpty()) break;
                if (navigator.state() == Navigator.State.FAILED && navigator.owns(OWNER)) { say(ChatFormatting.RED, "No way to the site: " + navigator.problem() + "."); stop(); return; }
                navigator.go(OWNER, Goal.near(pos.getX(), pos.getY(), pos.getZ(), 24));
                return;
            }
            scan--;
            if (site.compare(mc.level, pos) == Site.Cell.WRONG) batch.add(pos);
        }
        if (!batch.isEmpty()) harvester.clear(OWNER, batch);
        else if (scan < 0) nextLayer();
    }

    private boolean loaded(BlockPos pos) { return mc.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null; }

    // ---------------------------------------------------------------- laying blocks

    private void nextLayer() {
        phase = Phase.BUILDING;
        tries.clear();
        props.clear();
        if (++layer >= site.height) { lookOver(); return; }
        todo.addAll(later);
        later.clear();
        List<BlockPos> inTheWay = new ArrayList<>();
        for (int i = layer * site.width * site.length, end = i + site.width * site.length; i < end; i++) {
            BlockPos pos = site.cell(i);
            Site.Cell cell = site.compare(mc.level, pos);
            if (site.wanted(pos) == null || cell != Site.Cell.MISSING && cell != Site.Cell.WRONG) continue;
            todo.add(pos);
            if (cell == Site.Cell.WRONG && wishes.get().clear() && loaded(pos)) inTheWay.add(pos);
        }
        // Mostly what was put there to climb on, or what fell in. Where nothing belongs, it can stay to be climbed on until the end.
        if (!inTheWay.isEmpty()) harvester.clear(OWNER, inTheWay);
    }

    /** The way to put down what belongs here with something that is being carried, or null. */
    private Map.Entry<Item, BlockState> way(BlockPos pos) {
        for (var way : Site.ways(site.wanted(pos))) if (creative() || slot(way.getKey()) >= 0) return way;
        return null;
    }

    private boolean creative() { return mc.player.getAbilities().instabuild; }
    private int slot(Item item) { return inventory.findInventory(stack -> stack.is(item)); }
    /** Whether any more of this goes into the pack. */
    private boolean room(Item item) {
        var pack = mc.player.getInventory();
        return pack.getFreeSlot() >= 0 || pack.getSlotWithRemainingSpace(new ItemStack(item)) >= 0;
    }
    private int carried(Item item) { return mc.player.getInventory().countItem(item); }

    private void building() {
        if (harvester.owns(OWNER) || navigator.owns(OWNER) && navigator.active()) return;
        if (pause > 0) { pause--; return; }
        todo.removeIf(pos -> site.compare(mc.level, pos) == Site.Cell.DONE && loaded(pos));
        // What was only put up to build against comes away as soon as that is done.
        props.keySet().removeIf(prop -> mc.level.getBlockState(prop).canBeReplaced());
        for (var prop : props.entrySet()) if (site.compare(mc.level, prop.getValue()) == Site.Cell.DONE) { harvester.clear(OWNER, List.of(prop.getKey())); return; }
        if (todo.isEmpty()) { nextLayer(); return; }
        if (aim != null && todo.contains(aim) && lay(aim)) return;
        aim = null;
        chosen = null;
        Vec3 eye = mc.player.getEyePosition();
        List<BlockPos> near = new ArrayList<>();
        for (BlockPos pos : todo) if (Vec3.atCenterOf(pos).distanceToSqr(eye) < 30) near.add(pos);
        near.sort(Comparator.comparingDouble(pos -> Vec3.atCenterOf(pos).distanceToSqr(eye)));
        for (BlockPos pos : near) if (lay(pos)) { aim = pos; heading = null; return; }
        for (BlockPos pos : near) if (tries.getOrDefault(pos, 0) > 0 && prop(pos)) return;
        rotations.release(OWNER);
        walk();
    }

    /** Puts a spare block beside a cell, where the right block for it can then be put against. */
    private boolean prop(BlockPos pos) {
        var way = way(pos);
        Item spare = navigator.spare();
        if (way == null || spare == null || props.containsValue(pos)) return false;
        for (BlockPos beside : Placing.props(mc.player, mc.level, pos, way.getValue(), new ItemStack(way.getKey()))) {
            Placing.Click click = Placing.find(mc.player, mc.level, beside, Block.byItem(spare).defaultBlockState(), new ItemStack(spare));
            if (click == null) continue;
            if (press(click, spare)) {
                props.put(beside.immutable(), pos);
                if (!site.contains(beside)) scaffold.add(beside.immutable());
                pause = 2;
            }
            return true;
        }
        return false;
    }

    /** One tick of putting the right block here. False when it cannot be done from where the player stands. */
    private boolean lay(BlockPos pos) {
        var way = way(pos);
        if (way == null) return false;
        // Once chosen it stays chosen. Sneaking for one side brings the eyes down to where another would do as well, and so on for ever.
        if (!pos.equals(aim) || chosen == null) { chosen = Placing.find(mc.player, mc.level, pos, way.getValue(), new ItemStack(way.getKey())); aiming = 0; }
        if (chosen == null || passing(pos, way.getValue(), chosen.hit().getBlockPos())) { chosen = null; return false; }
        if (!press(chosen, way.getKey())) {
            if (++aiming < 40) return true;
            // It should not take two seconds to look at a block.
            chosen = null;
            if (tries.merge(pos, 1, Integer::sum) >= TRIES) putOff(pos);
            return false;
        }
        if (site.compare(mc.level, pos) == Site.Cell.DONE) placed++;
        // Not there now means refused. It is not worth trying more than a few times.
        if (site.compare(mc.level, pos) != Site.Cell.DONE && tries.merge(pos, 1, Integer::sum) >= TRIES * 2) putOff(pos);
        pause = wishes.get().delay();
        aim = null;
        chosen = null;
        return true;
    }

    /** Whether a lantern or the like would hang on something that is taken away again, and come down with it. */
    private boolean passing(BlockPos pos, BlockState what, BlockPos on) {
        if (what.isCollisionShapeFullBlock(mc.level, pos)) return false;
        return props.containsKey(on) ? !pos.equals(props.get(on)) : scaffold.contains(on);
    }

    /** One tick of turning the right way, taking the item in hand and clicking. True once clicked. */
    private boolean press(Placing.Click click, Item item) {
        doing = item + " at " + click.hit().getBlockPos().toShortString() + " " + click.hit().getDirection() + (click.sneak() ? " sneaking" : "") + ", holding " + mc.player.getMainHandItem();
        Vec3 at = click.hit().getLocation().subtract(mc.player.getEyePosition());
        double flat = Math.hypot(at.x, at.z);
        float yaw = click.turned() ? click.yaw() : flat < 0.05 ? mc.player.getYRot() : (float) Math.toDegrees(Math.atan2(-at.x, at.z));
        float pitch = click.turned() ? click.pitch() : (float) -Math.toDegrees(Math.atan2(at.y, flat));
        rotations.request(new RotationService.Request(OWNER, PRIORITY, RotationService.Mode.CLIENT, yaw, pitch, 540, 180, 90, false));
        if (click.sneak()) PlayerInputOverrides.hold(PlayerInputOverrides.Key.SNEAK);
        if (!hold(item)) return false;
        if (Math.abs(TargetSelection.wrapDegrees(yaw - mc.player.getYRot())) > 2 || Math.abs(pitch - mc.player.getXRot()) > 2 || click.sneak() != mc.player.isShiftKeyDown()) return false;
        WorldActions.use(mc, click.hit());
        return true;
    }

    private void putOff(BlockPos pos) { todo.remove(pos); later.add(pos); tries.remove(pos); }

    /** Puts an item in the hand. False while that takes another tick. */
    private boolean hold(Item item) {
        if (mc.player.getMainHandItem().is(item)) return true;
        int slot = slot(item);
        if (slot < 0) {
            if (!creative()) return false;
            int into = inventory.selectedSlot();
            ItemStack stack = new ItemStack(item);
            mc.player.getInventory().setItem(into, stack);
            mc.gameMode.handleCreativeModeItemAdd(stack, InventoryTransfers.menuSlot(into));
            return false;
        }
        if (slot < InventoryTransfers.HOTBAR_SIZE) return inventory.select(OWNER, PRIORITY, slot, false, true) && inventory.selectedSlot() == slot;
        int into = inventory.findHotbar(ItemStack::isEmpty);
        if (into < 0) {
            // Rather a block than the pickaxe.
            into = inventory.findHotbar(stack -> stack.getItem() instanceof net.minecraft.world.item.BlockItem && !stack.is(item));
            if (into < 0) into = inventory.selectedSlot();
        }
        inventory.transfers().begin(OWNER, PRIORITY, InventoryTransfers.equipPlan(slot, InventoryTransfers.menuSlot(into)), 0);
        return false;
    }

    private boolean supported(BlockPos pos) {
        BlockState there = mc.level.getBlockState(pos);
        if (!there.canBeReplaced()) return true;
        for (Direction side : Direction.values()) {
            BlockState beside = mc.level.getBlockState(pos.relative(side));
            if (!beside.canBeReplaced() && !beside.getShape(mc.level, pos.relative(side)).isEmpty()) return true;
        }
        return false;
    }

    /** Goes to where the nearest block that can be laid can be laid from, or finds out why there is none. */
    private void walk() {
        if (heading != null) {
            // Been there, or could not get there, and it is still not laid.
            if (todo.contains(heading) && tries.merge(heading, 1, Integer::sum) >= TRIES) putOff(heading);
            heading = null;
            if (todo.isEmpty()) return;
        }
        Vec3 here = mc.player.position();
        BlockPos next = null;
        boolean lacking = false;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : todo) {
            if (!supported(pos)) continue;
            if (way(pos) == null) { lacking |= !unavailable.contains(site.wanted(pos).getBlock().asItem()); continue; }
            double far = Vec3.atCenterOf(pos).distanceToSqr(here) + 64 * tries.getOrDefault(pos, 0);
            if (far < best) { best = far; next = pos; }
        }
        if (next != null) {
            heading = next;
            Goal goal = loaded(next) ? navigator.within(next, Math.min(2, tries.getOrDefault(next, 0))) : Goal.near(next.getX(), next.getY(), next.getZ(), 24);
            navigator.go(OWNER, goal);
        } else if (lacking) beginFetch();
        else {
            // All that is left needs something beside it first, or something nobody has.
            later.addAll(todo);
            todo.clear();
        }
    }

    // ---------------------------------------------------------------- the end of it

    private void lookOver() {
        todo.clear();
        List<BlockPos> wrong = new ArrayList<>();
        int missing = 0, kept = 0;
        for (int i = site.size() - 1; i >= 0; i--) {
            BlockPos pos = site.cell(i);
            switch (site.compare(mc.level, pos)) {
                case MISSING -> missing++;
                // Something in a place that is to have a block is seen to when the block is.
                case WRONG -> { if (site.wanted(pos) != null) missing++; else if (wishes.get().clear()) wrong.add(pos); }
                case KEPT -> kept++;
                default -> { }
            }
        }
        scaffold.removeIf(pos -> mc.level.getBlockState(pos).canBeReplaced());
        wrong.addAll(scaffold);
        wrong.sort(Comparator.comparingInt((BlockPos pos) -> -pos.getY()));
        boolean further = placed > placedBefore;
        placedBefore = placed;
        later.clear();
        if (missing > 0 && further && rounds++ < MOST_ROUNDS * 2) { layer = -1; return; }
        // Last of all, because getting to a block that is missing may take putting up some more of it.
        if (!wrong.isEmpty() && tidied < MOST_ROUNDS) {
            // Down first, the way it came up. Taking the scaffold away from up here would leave no way down.
            if (!down && mc.player.getBlockY() > began.getY() + 2 && navigator.go(OWNER, Goal.near(began.getX(), began.getY(), began.getZ(), 3))) { down = true; return; }
            down = false;
            tidied++;
            harvester.clear(OWNER, wrong);
            return;
        }
        Map<Item, Integer> needed = site.materials(mc.level, 0);
        needed.keySet().removeIf(item -> !unavailable.contains(item) || slot(item) >= 0);
        if (!needed.isEmpty() && !creative()) {
            waitingFor = names(needed);
            letGo();
            phase = Phase.WAITING;
            say(ChatFormatting.YELLOW, "Building needs " + ChatFormatting.WHITE + waitingFor + ChatFormatting.YELLOW + ". It goes on once you carry some, or have put some in a chest nearby and typed .build start.");
            return;
        }
        letGo();
        phase = Phase.DONE;
        say(missing + kept + wrong.size() == 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW, site.name + " is built, " + placed + " blocks placed."
                + (missing > 0 ? " " + missing + " could not be put where they belong." : "") + (wrong.isEmpty() ? "" : " " + wrong.size() + " blocks are left over that could not be dug up.") + (kept > 0 ? " " + kept + " places are taken by chests or blocks that cannot be dug." : ""));
    }

    private void waiting() {
        if (clock % 20 != 0) return;
        if (cramped != null) {
            if (!room(cramped)) return;
            cramped = null;
            placedWhenFull = -1;
            phase = Phase.BUILDING;
            return;
        }
        for (Item item : unavailable) if (slot(item) >= 0) {
            unavailable.clear();
            rounds = tidied = 0;
            placedBefore = placed;
            layer = -1;
            nextLayer();
            return;
        }
    }

    // ---------------------------------------------------------------- materials

    /** Which item is being dug up on a trip for materials, and where the trip began. */
    private Item digging;
    /** Something lying about that is wanted, for how many ticks it has been gone after, and what could not be had. */
    private ItemEntity picking;
    private int picked;
    private final Set<Integer> leftLying = new java.util.HashSet<>();
    private BlockPos from;

    /** One trip for what comes next: first through the chests nearby, then with a pickaxe. */
    private void beginFetch() {
        from = mc.player.blockPosition();
        digging = null;
        int room = 0;
        for (int i = 0; i < InventoryTransfers.INVENTORY_SIZE; i++) if (mc.player.getInventory().getItem(i).isEmpty()) room++;
        room = Math.max(2, room - 3);
        Map<Item, Integer> wants = new LinkedHashMap<>();
        for (var need : site.materials(mc.level, 0).entrySet()) {
            int missing = need.getValue() - carried(need.getKey());
            if (missing <= 0 || unavailable.contains(need.getKey())) continue;
            if (room <= 0) break;
            int stack = need.getKey().getDefaultMaxStackSize(), stacks = Math.min(room, (missing + stack - 1) / stack);
            room -= stacks;
            wants.put(need.getKey(), carried(need.getKey()) + Math.min(missing, stacks * stack));
        }
        chests.begin(wants, stack -> false, wishes.get().chests() ? ChestRun.around(mc, site.origin.offset(-CHEST_RANGE, -CHEST_RANGE, -CHEST_RANGE),
                site.origin.offset(site.width + CHEST_RANGE, site.height + CHEST_RANGE, site.length + CHEST_RANGE)) : List.of());
        phase = Phase.FETCHING;
    }

    private void fetching() {
        if (picking != null) pickUp();
        else if (digging != null) digUp();
        else if (!chests.tick()) nextToDig();
    }

    /** The blocks an item can be had from by digging, without any skill at it. */
    private static Predicate<BlockState> source(Item item) {
        if (item == Items.COBBLESTONE) return state -> state.is(Blocks.STONE);
        if (item == Items.COBBLED_DEEPSLATE) return state -> state.is(Blocks.DEEPSLATE);
        if (item == Items.DIRT || item == Items.GRASS_BLOCK) return state -> state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK);
        Block block = Block.byItem(item);
        return DUG_UP.contains(block) || block.defaultBlockState().is(net.minecraft.tags.BlockTags.OVERWORLD_NATURAL_LOGS) ? state -> state.is(block) : null;
    }

    private static final Set<Block> DUG_UP = Set.of(Blocks.SAND, Blocks.RED_SAND, Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.MUD, Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.ANDESITE, Blocks.DIORITE, Blocks.GRANITE,
            Blocks.TUFF, Blocks.CALCITE, Blocks.TERRACOTTA, Blocks.NETHERRACK, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.SOUL_SAND, Blocks.SOUL_SOIL, Blocks.END_STONE, Blocks.MOSS_BLOCK, Blocks.DRIPSTONE_BLOCK, Blocks.PUMPKIN, Blocks.CACTUS);

    private void nextToDig() {
        for (var need : chests.lacking().entrySet()) {
            Item item = need.getKey();
            if (unavailable.contains(item)) continue;
            picking = lying(item);
            if (picking != null) { picked = 0; navigator.go(OWNER, Goal.lying(picking.getBlockX(), picking.getBlockY(), picking.getBlockZ())); return; }
            Predicate<BlockState> source = wishes.get().gather() ? source(item) : null;
            if (source == null) { unavailable.add(item); continue; }
            Item gives = gives(item);
            int want = chests.wants().get(item);
            if (!harvester.start(OWNER, source, stack -> stack.is(gives), 0)) return;
            harvester.needing(() -> want - carried(gives));
            digging = item;
            return;
        }
        phase = Phase.BUILDING;
        heading = null;
    }

    /** Something that was dug away or came off again lies about where it was, and is as good as any out of a chest. */
    private ItemEntity lying(Item item) {
        ItemEntity best = null;
        double nearest = Double.MAX_VALUE;
        AABB around = AABB.encapsulatingFullBlocks(site.origin, site.origin.offset(site.width - 1, site.height - 1, site.length - 1)).inflate(LITTER_RANGE);
        for (ItemEntity entity : mc.level.getEntitiesOfClass(ItemEntity.class, around, lies -> lies.getItem().is(item) && lies.isAlive() && !leftLying.contains(lies.getId()))) {
            double far = entity.distanceToSqr(mc.player);
            if (far < nearest) { nearest = far; best = entity; }
        }
        return best;
    }

    private void pickUp() {
        if (picking.isAlive() && ++picked < 200) {
            if (navigator.active()) return;
            // Still there with the journey over: just out of reach, or not to be got at.
            if (navigator.state() == Navigator.State.ARRIVED && picked < 160) { navigator.lean(picking.position()); return; }
        }
        if (picking.isAlive()) leftLying.add(picking.getId());
        navigator.cancel(OWNER);
        picking = null;
        nextToDig();
    }

    private static Item gives(Item item) { return item == Items.GRASS_BLOCK ? Items.DIRT : item; }

    private void digUp() {
        Item gives = gives(digging);
        boolean enough = carried(gives) >= chests.wants().getOrDefault(digging, 0);
        if (harvester.owns(OWNER) && !enough && room(gives) && mc.player.blockPosition().closerThan(from, GATHER_RANGE)) return;
        harvester.cancel(OWNER);
        if (!enough && !room(gives)) {
            // Digging on, all of it would stay where it falls. Building with what is there makes room, unless it takes just this to go on.
            digging = null;
            heading = null;
            phase = Phase.BUILDING;
            if (placed > placedWhenFull) { placedWhenFull = placed; return; }
            cramped = gives;
            waitingFor = "room in the pack for " + new ItemStack(gives).getHoverName().getString();
            letGo();
            phase = Phase.WAITING;
            say(ChatFormatting.YELLOW, "The pack is full. Building waits for " + waitingFor + " and goes on by itself.");
            return;
        }
        // Something is better than nothing, but not worth setting out for again.
        if (!enough) unavailable.add(digging);
        else if (gives != digging) chests.wants().remove(digging);
        digging = null;
    }
}
