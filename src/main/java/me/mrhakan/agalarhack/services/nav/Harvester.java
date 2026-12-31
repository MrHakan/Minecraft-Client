package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import me.mrhakan.agalarhack.services.Gaze;
import me.mrhakan.agalarhack.services.OpenScreens;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;
import me.mrhakan.agalarhack.services.WorldActions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Goes and gets blocks of a kind: finds the nearest, travels to them with {@link Navigator}, digs
 * them, walks over what they drop, and moves on to country it has not seen when there are none left.
 *
 * <p>It never decides that it has enough. Whoever started it counts, and stops it.
 */
public final class Harvester {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("agalarhack-travel");
    /** Ticks between looking again even though there are blocks left, so newly loaded ones are found. */
    private static final int LOOK_AGAIN = 600;
    private static final int SCAN_SLICE = 2_000_000;
    /** Ticks a drop is given to appear, and to be reached. */
    private static final int SETTLE = 12, CHASE = 300;
    /** Ticks after which something that has not come to rest is gone after wherever it is. */
    private static final int FALLING = 100;
    /** Blocks of water overhead from which on something at the bottom is left alone. */
    private static final int DEEP = 5;
    private static final double LOOT_RANGE = 12;
    private static final int EXPLORE = 80, MAX_LEGS = 24;

    private final Minecraft mc;
    private final Navigator navigator;

    private String owner;
    private Predicate<BlockState> wanted;
    private Predicate<ItemStack> drops;
    private Predicate<BlockPos> leave = pos -> false;
    private ClientLevel world;
    private String problem;

    private BlockFinder finder;
    private List<BlockPos> known = new ArrayList<>();
    private BlockPos centre;
    private int age, settle, chasing, digging;
    /** How often in a row a block was let go of again as soon as it was chosen. */
    private int fumbled;
    private BlockPos target;
    private ItemEntity loot;
    private final Set<Long> givenUp = new HashSet<>();
    private final Set<Integer> lootGivenUp = new HashSet<>();
    private final Map<Long, Integer> chunksSeen = new HashMap<>();
    private Goal leg;
    private int legs, heading = -1;
    private int limit, dug;
    /** Blocks worth taking when they happen to be in reach, though not worth a detour. */
    private Predicate<BlockState> onTheWay = state -> false;
    /** Given exact blocks to remove, it looks for no others. */
    private boolean given;
    private int glance;
    /** Gone up for air, and not digging until it is back. */
    private boolean surfacing;
    /** When each block was last dug, to notice the ones that come back. */
    private final Map<Long, Integer> dugAt = new HashMap<>();
    /** How often that has happened lately, and the ticks to wait before the next dig because of it. */
    private int clock, refused, breather;
    /** The tree being felled, for how long it has not got on, and the ones that have to be dug like anything else. */
    private Felling.Trunk tree;
    private int stuck;
    private BlockPos preferred;
    private final Set<Long> ordinary = new HashSet<>();
    /** How many more items are wanted, so that digging stops once enough is lying about. */
    private IntSupplier needed = () -> Integer.MAX_VALUE;
    private Listener listener = (owner, dug, problem) -> { };

    public Harvester(Minecraft mc, Navigator navigator) {
        this.mc = mc;
        this.navigator = navigator;
    }

    /** Told once when gathering ends by itself: with enough dug, or with a problem. */
    public interface Listener { void ended(String owner, int dug, String problem); }

    public void listener(Listener listener) { this.listener = listener; }

    /** Blocks not to take although they are of the right kind. Added to what is left alone already. */
    public void leave(Predicate<BlockPos> leave) { this.leave = this.leave.or(leave); }

    /**
     * Starts gathering. Asking again for what is already being gathered changes nothing.
     *
     * @param wanted which blocks to dig
     * @param drops  which items on the ground are worth walking over
     * @param limit  how many blocks to dig, or 0 to go on until stopped
     */
    public boolean start(String owner, Predicate<BlockState> wanted, Predicate<ItemStack> drops, int limit) {
        if (mc.player == null || mc.level == null) return false;
        stop();
        given = false;
        onTheWay = state -> false;
        needed = () -> Integer.MAX_VALUE;
        this.owner = owner;
        this.wanted = wanted;
        this.drops = drops;
        this.limit = limit;
        dug = 0;
        world = mc.level;
        problem = null;
        known = new ArrayList<>();
        centre = null;
        givenUp.clear();
        ordinary.clear();
        leaveTree(false);
        surfacing = false;
        dugAt.clear();
        refused = breather = 0;
        lootGivenUp.clear();
        left = ItemStack.EMPTY;
        chunksSeen.clear();
        legs = 0;
        heading = -1;
        return true;
    }

    /** Also takes these when they can be touched from where the player is standing anyway, and picks up what they drop. */
    public void alsoTake(Predicate<BlockState> blocks, Predicate<ItemStack> items) {
        onTheWay = blocks;
        Predicate<ItemStack> asked = drops;
        drops = stack -> asked.test(stack) || items.test(stack);
    }

    /** Tells it how many items are still missing. It digs no more than that ahead of picking them up. */
    public void needing(IntSupplier needed) { this.needed = needed; }

    /** Removes exactly these blocks, whatever they are made of by the time it gets to them. Ends when none is left. */
    public boolean clear(String owner, List<BlockPos> blocks) {
        if (!start(owner, state -> !state.canBeReplaced(), stack -> false, 0)) return false;
        given = true;
        known = new ArrayList<>(blocks);
        centre = mc.player.blockPosition();
        return true;
    }

    /** Blocks that turned out to be out of reach. */
    public int givenUp() { return givenUp.size(); }

    public boolean active() { return wanted != null; }
    public boolean owns(String owner) { return active() && owner.equals(this.owner); }
    /** What it is up to, for a log or a failing test. */
    public String describe() {
        if (!active()) return problem == null ? "idle" : "stopped: " + problem;
        return "known " + known.size() + ", given up " + givenUp.size() + ", dug " + dug + ", target " + (target == null ? "none" : target.toShortString() + " for " + digging)
                + ", loot " + (loot == null ? "none" : loot.getItem() + " at " + loot.blockPosition().toShortString() + " for " + chasing) + ", settling " + settle + ", refused " + refused + ", " + enoughLying() + " " + needed.getAsInt()
                + ", " + (leg != null ? "exploring" : "gathering") + ", navigator " + navigator.state() + " " + navigator.problem();
    }

    /** Why it stopped by itself, or null. */
    public String problem() { return problem; }

    public void cancel(String owner) { if (owns(owner)) stop(); }

    public void stop() {
        if (!active()) return;
        navigator.cancel(owner);
        navigator.hands().letGo();
        wanted = null;
        finder = null;
        target = null;
        leaveTree(false);
        loot = null;
        leg = null;
        settle = 0;
    }

    /** Blocks dug since the start. */
    public int dug() { return dug; }

    /** Stops for a reason that whoever asked for it is told. */
    public void cutShort(String why) { if (active()) end(why); }

    private void end(String why) {
        String whose = owner;
        stop();
        problem = why;
        listener.ended(whose, dug, why);
    }

    public void tick() {
        if (!active()) return;
        if (mc.player == null || mc.level != world || !mc.player.isAlive()) { end("the journey was cut short"); return; }
        if (OpenScreens.stops(mc)) { navigator.hands().stopDigging(); return; }
        // Somebody else took the wheel. This is theirs now.
        if (navigator.active() && !navigator.owns(owner)) { end("something else started travelling"); return; }
        clock++;
        navigator.hands().natural(navigator.wishes().natural());
        // On the way somewhere the navigator sees to it itself.
        if (!navigator.active() && navigator.reacts()) { navigator.hands().stopDigging(); return; }
        if (surfacing) {
            if (navigator.active()) return;
            surfacing = false;
            navigator.cancel(owner);
        }
        try {
            search();
            if (target == null && enoughLying() && collect()) return;
            if (fell()) return;
            if (dig() || collect()) return;
            if (limit > 0 && dug >= limit) end(null);
            else travel();
        } catch (RuntimeException failure) {
            // Left to escape, this would be the last tick anything here ever ran.
            LOGGER.error("Harvester failed", failure);
            end("something went wrong; the log says what");
        }
    }

    // ---------------------------------------------------------------- finding

    private void search() {
        if (given) return;
        if (finder == null) {
            boolean moved = centre == null || centre.distSqr(mc.player.blockPosition()) > 32 * 32;
            if (!known.isEmpty() && !moved && ++age < LOOK_AGAIN) return;
            if (known.isEmpty() && centre != null && !moved && ++age < 40) return;
            finder = new BlockFinder(mc, wanted, this::takeable);
        }
        if (!finder.advance(SCAN_SLICE)) return;
        known = new ArrayList<>(finder.found());
        centre = finder.centre();
        for (long chunk : finder.seen()) chunksSeen.put(chunk, legs);
        finder = null;
        age = 0;
    }

    private boolean takeable(BlockPos pos) {
        if (givenUp.contains(pos.asLong()) || leave.test(pos)) return false;
        // Nor is a portal taken apart for its obsidian.
        for (Direction side : Direction.values()) if (mc.level.getBlockState(pos.relative(side)).is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL)) return false;
        return !holdsLava(pos) && !sunken(pos);
    }

    /** Whatever is next to lava stays where it is, and so does what holds up gravel with lava on it. */
    private boolean holdsLava(BlockPos pos) {
        for (Direction side : Direction.values()) if (mc.level.getFluidState(pos.relative(side)).is(FluidTags.LAVA)) return true;
        BlockPos above = pos.above();
        for (int up = 0; up < 12 && mc.level.getBlockState(above).getBlock() instanceof net.minecraft.world.level.block.FallingBlock; up++) above = above.above();
        return mc.level.getFluidState(above).is(FluidTags.LAVA);
    }

    /** At the bottom of deep water, where digging takes five times as long and there is no air for it. */
    private boolean sunken(BlockPos pos) {
        if (!mc.level.getFluidState(pos.above()).is(FluidTags.WATER)) return false;
        for (int up = 2; up <= DEEP; up++) if (!mc.level.getFluidState(pos.above(up)).is(FluidTags.WATER)) return false;
        return true;
    }

    private boolean still(BlockPos pos) { return wanted.test(mc.level.getBlockState(pos)); }

    // ---------------------------------------------------------------- felling

    /**
     * Goes about a tree the way a person does, see {@link Felling}. True while that means walking; which log is next
     * is in {@link #preferred} otherwise, and the digging goes on as with any other block.
     */
    private boolean fell() {
        preferred = null;
        if (given || !navigator.hands().natural() || known.isEmpty() && tree == null) return false;
        if (tree != null && target != null) {
            // The lowest one is at the feet. Down to it, and up again for the next.
            if (navigator.wishes().crouch() && tree.base().equals(log(target))) PlayerInputOverrides.hold(PlayerInputOverrides.Key.SNEAK);
            return false;
        }
        if (target != null || !steady()) return false;
        // Enough, even halfway up.
        if (limit > 0 && dug >= limit) { leaveTree(false); return false; }
        if (tree == null && !choose()) return false;

        Vec3 at = mc.player.position();
        Felling.Trunk trunk = tree;
        BlockPos base = new BlockPos(trunk.base().x(), trunk.base().y(), trunk.base().z());
        double away = Math.hypot(at.x - base.getX() - 0.5, at.z - base.getZ() - 0.5);
        int next = 0;
        while (next < trunk.tall() && !still(base.above(next))) next++;
        Hands hands = navigator.hands();
        Felling.Part part = Felling.next(trunk, up -> still(base.above(up)), away, hands.reach());
        if (part == Felling.Part.GO_UP_TO && away < 2.2 && !navigator.active() && hands.visible(base.above(next)) != null) part = Felling.Part.LOW;
        switch (part) {
            case GO_UP_TO -> {
                if (navigator.active() && navigator.owns(owner)) return true;
                Goal goal = ++stuck > 2 ? null : navigator.beside(base);
                if (goal == null || !navigator.go(owner, goal)) { leaveTree(true); return false; }
                leg = null;
                return true;
            }
            case STEP_IN -> {
                LiveTerrain look = navigator.look();
                boolean room = RouteSearch.stand(look, base.getX(), base.getY(), base.getZ()) >= 0 && Terrain.open(look.at(base.getX(), base.getY() + 1, base.getZ()));
                if (!room || Math.abs(at.y - base.getY()) > 0.6 || ++stuck > 60) { leaveTree(true); return false; }
                navigator.cancel(owner);
                hands.beginTick();
                // Up already on the way in, where the next one hangs, and without turning round for it.
                hands.look(mc.player.getYRot(), -72, 8, Gaze.Pace.CALM);
                navigator.stepTo(base);
                return true;
            }
            case LOW, UP -> {
                preferred = base.above(next);
                if (hands.inReach(preferred) && hands.visible(preferred) != null && takeable(preferred)) { stuck = 0; return false; }
                if (++stuck > 10) { leaveTree(true); return false; }
                preferred = null;
                return false;
            }
            default -> { leaveTree(true); return false; }
        }
    }

    private static Felling.Log log(BlockPos pos) { return new Felling.Log(pos.getX(), pos.getY(), pos.getZ()); }

    /** Picks the tree to go for, if there is a proper one that can be walked up to. */
    private boolean choose() {
        if (navigator.active() && navigator.owns(owner) && leg == null) return false;
        List<Felling.Log> logs = new ArrayList<>();
        for (BlockPos pos : known) if (mc.level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS)) logs.add(log(pos));
        if (logs.size() < Felling.TRUNK) return false;
        Vec3 at = mc.player.position();
        int tried = 0;
        for (Felling.Trunk trunk : Felling.trunks(logs, at.x, at.y, at.z)) {
            BlockPos base = new BlockPos(trunk.base().x(), trunk.base().y(), trunk.base().z());
            if (ordinary.contains(base.asLong())) continue;
            if (++tried > 4) break;
            // A log on its side under it, or a floor it grows out of, and it is no tree to walk up to.
            if (navigator.beside(base) == null) { ordinary.add(base.asLong()); continue; }
            tree = trunk;
            stuck = 0;
            return true;
        }
        return false;
    }

    /** @param forGood whether what is left of it is dug like any other block */
    private void leaveTree(boolean forGood) {
        if (forGood && tree != null) ordinary.add(new BlockPos(tree.base().x(), tree.base().y(), tree.base().z()).asLong());
        tree = null;
        preferred = null;
        stuck = 0;
    }

    // ---------------------------------------------------------------- digging

    /** Digs whatever can be reached from here. False when there is nothing. */
    private boolean dig() {
        Hands hands = navigator.hands();
        if (target != null && !still(target) && !onTheWay.test(mc.level.getBlockState(target))) {
            known.remove(target);
            dugAt.put(target.asLong(), clock);
            if (dugAt.size() > 512) dugAt.clear();
            target = null;
            digging = 0;
            settle = SETTLE;
            fumbled = 0;
            dug++;
            breather = Math.min(40, refused * 6);
            // Going straight on to the next one, nobody would ever look at what is lying there already.
            if (lying() + 1 >= needed.getAsInt()) return true;
        }
        // What comes next with a tree is for fell() to say, and it has not been asked since the last log went.
        if (target == null && tree != null && preferred == null) return true;
        if (target == null) {
            if (limit > 0 && dug >= limit || !steady()) return false;
            if (breather > 0) { breather--; return true; }
            known.removeIf(pos -> !still(pos));
            // Before what was asked for, or a face full of stone would be dug away around the coal in it.
            if (--glance <= 0) {
                target = glance(hands);
                glance = target == null ? 10 : 0;
            }
            BlockPos dangerous = null;
            for (BlockPos pos : target != null ? List.<BlockPos>of() : preferred != null ? List.of(preferred) : handiest(hands)) {
                if (!hands.inReach(pos) || hands.visible(pos) == null) continue;
                // It ran in after this was found.
                if (holdsLava(pos)) { dangerous = pos; continue; }
                target = pos;
                break;
            }
            if (dangerous != null) forget(dangerous);
            if (target == null) return false;
            noticeRefusal(target);
            navigator.cancel(owner);
            leg = null;
            digging = 0;
        }
        if (navigator.outOfBreath()) {
            // Not done in one breath, and it would not be in the next either: a dig begins anew every time.
            forget(target);
            hands.stopDigging();
            target = null;
            surfacing = true;
            navigator.breathe(owner);
            return true;
        }
        LiveTerrain now = navigator.look();
        if (++digging > 40 + 4 * Math.min(2000, now.digTicks(target.getX(), target.getY(), target.getZ())) || !hands.inReach(target)
                || hands.dig(target, now) == Hands.Dig.BLOCKED) {
            // Seen from where it was chosen, and not any more. The route will come closer.
            if (digging > 40 || ++fumbled > 40) { forget(target); fumbled = 0; }
            hands.stopDigging();
            target = null;
        }
        return true;
    }

    /** The blocks within reach, the ones first that take the least turning and stretching to get at. */
    private List<BlockPos> handiest(Hands hands) {
        Vec3 eye = mc.player.getEyePosition(), view = mc.player.getViewVector(1);
        List<BlockPos> near = new ArrayList<>();
        for (BlockPos pos : known) if (hands.inReach(pos)) near.add(pos);
        near.sort(java.util.Comparator.comparingDouble(pos -> {
            Vec3 way = Vec3.atCenterOf(pos).subtract(eye);
            double far = way.length();
            return Math.toDegrees(Math.acos(Math.clamp(way.dot(view) / Math.max(far, 1e-6), -1, 1))) / 30 + far * 0.5;
        }));
        return near;
    }

    /**
     * A server that runs behind counts fewer ticks of digging than were spent, finds the block not dug
     * yet when it is reported gone, and puts it back. Going on at the same speed gets nothing at all, so
     * every block that comes back makes the next ones wait a little longer for the server to catch up.
     */
    private void noticeRefusal(BlockPos pos) {
        Integer when = dugAt.remove(pos.asLong());
        if (when != null && clock - when < 400) {
            refused = Math.min(8, refused + 1);
            dug = Math.max(0, dug - 1);
        } else if (clock % 4 == 0) refused = Math.max(0, refused - 1);
    }

    /** Something useful within arm's length that nobody asked for by name. */
    private BlockPos glance(Hands hands) {
        for (BlockPos pos : WorldActions.nearest(mc.player.getEyePosition(), hands.reach())) {
            BlockState state = mc.level.getBlockState(pos);
            // By the same measure as the digging goes by, or it is taken up and dropped again every tick, for ever.
            if (onTheWay.test(state) && hands.inReach(pos) && takeable(pos) && navigator.tools().canHarvest(state) && hands.visible(pos) != null) return pos;
        }
        return null;
    }

    /** Not in the middle of a move that has to be finished first. */
    private boolean steady() { return mc.player.onGround() || mc.player.isInWater(); }

    private void forget(BlockPos pos) {
        givenUp.add(pos.asLong());
        known.remove(pos);
    }

    // ---------------------------------------------------------------- picking up

    private boolean collect() {
        if (settle > 0) { settle--; if (nearestLoot() == null) return true; settle = 0; }
        if (loot != null && (!loot.isAlive() || ++chasing > CHASE)) {
            if (loot.isAlive()) lootGivenUp.add(loot.getId());
            navigator.cancel(owner);
            loot = null;
        }
        // What was out of reach once may not be after some more digging.
        if (clock % 600 == 0) lootGivenUp.clear();
        if (loot == null) {
            loot = nearestLoot();
            if (loot == null) return false;
            navigator.cancel(owner);
            chasing = 0;
            besideIt = false;
            reachedLoot = 0;
        }
        // Still on its way down. There is no walking to where it is now, and that is no reason to give it up.
        if (!loot.onGround() && !loot.isInWater() && loot.getAge() < FALLING && !navigator.active()) return true;
        BlockPos at = loot.blockPosition();
        // Things are picked up from a little over a block away, which the next cell is not always near enough for.
        Goal goal = besideIt ? Goal.near(at.getX(), at.getY(), at.getZ(), 1) : Goal.lying(at.getX(), at.getY(), at.getZ());
        if (navigator.active()) return true;
        if (navigator.state() == Navigator.State.FAILED && navigator.owns(owner)) {
            // No standing where it lies, as with something that fell into a crack. Beside it, then, or not at all.
            navigator.cancel(owner);
            if (besideIt) { leaveLoot(); return false; }
            besideIt = true;
            return true;
        }
        if (goal.reached(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ())) {
            // In a niche beside the player, it can be just too far to go in by itself.
            if (reachedLoot++ < 40) { navigator.lean(loot.position()); return true; }
            // Standing on it without it going in means the pack is full, and that is not for this to solve.
            left = loot.getItem().copy();
            leaveLoot();
            return false;
        }
        navigator.go(owner, goal);
        return true;
    }

    /** What was stood on and did not go in, or nothing. */
    public ItemStack left() { return left; }
    private ItemStack left = ItemStack.EMPTY;

    private boolean besideIt;
    private int reachedLoot;

    private void leaveLoot() {
        if (loot != null) lootGivenUp.add(loot.getId());
        loot = null;
    }

    /**
     * Whether to go and pick up before digging on. What falls at the player's feet is picked up without
     * asking, so it is only worth it once what lies around is all that is wanted, or a few things have
     * rolled away.
     */
    private boolean enoughLying() {
        int away = 0;
        Vec3 at = mc.player.position();
        for (ItemEntity item : loose()) if (item.position().distanceTo(at) > 2) away++;
        // The last block dug has not dropped anything yet for as long as this is settling.
        return lying() + (settle > 0 ? 1 : 0) >= needed.getAsInt() || away >= 5;
    }

    private int lying() { return loose().stream().mapToInt(item -> item.getItem().getCount()).sum(); }

    /** What there is to be picked up around here. */
    private List<ItemEntity> loose() {
        List<ItemEntity> loose = new ArrayList<>();
        Vec3 at = mc.player.position();
        for (var entity : mc.level.entitiesForRendering())
            if (entity instanceof ItemEntity item && item.isAlive() && drops.test(item.getItem()) && !lootGivenUp.contains(item.getId()) && item.position().distanceTo(at) <= LOOT_RANGE) loose.add(item);
        return loose;
    }

    private ItemEntity nearestLoot() {
        ItemEntity best = null;
        double nearest = LOOT_RANGE * LOOT_RANGE;
        Vec3 at = mc.player.position();
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity item) || !item.isAlive() || !drops.test(item.getItem()) || lootGivenUp.contains(item.getId())) continue;
            double far = item.position().distanceToSqr(at);
            if (far < nearest) { nearest = far; best = item; }
        }
        return best;
    }

    // ---------------------------------------------------------------- getting there

    private record Known(BlockPos pos) implements Veins.At {
        public int x() { return pos.getX(); }
        public int y() { return pos.getY(); }
        public int z() { return pos.getZ(); }
    }

    private void travel() {
        boolean mine = navigator.owns(owner);
        if (mine && navigator.active() && (leg == null || known.isEmpty())) return;
        if (!known.isEmpty()) {
            if (mine && navigator.state() == Navigator.State.ARRIVED && leg == null) {
                // Got to one and could still not dig it. Not that one, then.
                BlockPos here = mc.player.blockPosition();
                known.stream().min((a, b) -> Double.compare(a.distSqr(here), b.distSqr(here))).ifPresent(this::forget);
            } else if (mine && navigator.state() == Navigator.State.FAILED && leg == null) {
                // No way to any of those. They were the best of what is known, not all of it.
                for (BlockPos pos : List.copyOf(known)) if (navigator.goal() instanceof Goal.Any any
                        ? any.goals().contains(Goal.touching(pos.getX(), pos.getY(), pos.getZ()))
                        : Goal.touching(pos.getX(), pos.getY(), pos.getZ()).equals(navigator.goal())) forget(pos);
            }
            leg = null;
            if (known.isEmpty()) { navigator.cancel(owner); return; }
            Vec3 here = mc.player.position();
            List<Known> best = Veins.best(known.stream().map(Known::new).toList(), one ->
                    Math.hypot(one.x() - here.x, one.z() - here.z) + 1.7 * Math.abs(one.y() - here.y));
            navigator.go(owner, Goal.any(best.stream().map(one -> Goal.touching(one.x(), one.y(), one.z())).toList()));
            return;
        }
        if (finder != null) return;
        if (given) { end(null); return; }
        explore();
    }

    /** Walks towards whichever direction has the most country not looked at yet. */
    private void explore() {
        if (mc.player == null || centre == null) return;
        if (++legs > MAX_LEGS) { end("found none in " + chunksSeen.size() + " chunks"); return; }
        BlockPos at = mc.player.blockPosition();
        int best = 0;
        double most = Double.NEGATIVE_INFINITY;
        for (int way = 0; way < 8; way++) {
            double angle = Math.PI / 4 * way;
            int x = at.getX() + (int) Math.round(Math.cos(angle) * EXPLORE), z = at.getZ() + (int) Math.round(Math.sin(angle) * EXPLORE);
            int fresh = 0;
            for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                if (!chunksSeen.containsKey(ChunkPos.pack((x >> 4) + dx, (z >> 4) + dz))) fresh++;
            }
            // Keeping on the same way is worth a little, or it would turn about at every leg.
            double score = fresh + (way == heading ? 12 : 0);
            if (leg != null && navigator.state() == Navigator.State.FAILED && way == heading) score -= 60;
            if (score > most) { most = score; best = way; }
        }
        heading = best;
        double angle = Math.PI / 4 * best;
        leg = Goal.column(at.getX() + (int) Math.round(Math.cos(angle) * EXPLORE), at.getZ() + (int) Math.round(Math.sin(angle) * EXPLORE));
        navigator.go(owner, leg);
    }
}
