package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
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
    private BlockPos target;
    private ItemEntity loot;
    private final Set<Long> givenUp = new HashSet<>();
    private final Set<Integer> lootGivenUp = new HashSet<>();
    private final Map<Long, Integer> chunksSeen = new HashMap<>();
    private Goal leg;
    private int legs, heading = -1;
    private int limit, dug;
    private Listener listener = (owner, dug, problem) -> { };

    public Harvester(Minecraft mc, Navigator navigator) {
        this.mc = mc;
        this.navigator = navigator;
    }

    /** Told once when gathering ends by itself: with enough dug, or with a problem. */
    public interface Listener { void ended(String owner, int dug, String problem); }

    public void listener(Listener listener) { this.listener = listener; }

    /** Blocks not to take although they are of the right kind. */
    public void leave(Predicate<BlockPos> leave) { this.leave = leave; }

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
        lootGivenUp.clear();
        chunksSeen.clear();
        legs = 0;
        heading = -1;
        return true;
    }

    public boolean active() { return wanted != null; }
    public boolean owns(String owner) { return active() && owner.equals(this.owner); }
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
        loot = null;
        leg = null;
        settle = 0;
    }

    /** Blocks dug since the start. */
    public int dug() { return dug; }

    private void end(String why) {
        String whose = owner;
        stop();
        problem = why;
        listener.ended(whose, dug, why);
    }

    public void tick() {
        if (!active()) return;
        if (mc.player == null || mc.level != world || !mc.player.isAlive()) { end("the journey was cut short"); return; }
        if (mc.gui.screen() != null) { navigator.hands().stopDigging(); return; }
        // Somebody else took the wheel. This is theirs now.
        if (navigator.active() && !navigator.owns(owner)) { end("something else started travelling"); return; }
        try {
            search();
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
        // Whatever is next to lava stays where it is.
        for (Direction side : Direction.values()) if (mc.level.getFluidState(pos.relative(side)).is(FluidTags.LAVA)) return false;
        return true;
    }

    private boolean still(BlockPos pos) { return wanted.test(mc.level.getBlockState(pos)); }

    // ---------------------------------------------------------------- digging

    /** Digs whatever can be reached from here. False when there is nothing. */
    private boolean dig() {
        Hands hands = navigator.hands();
        if (target != null && !still(target)) {
            known.remove(target);
            target = null;
            digging = 0;
            settle = SETTLE;
            dug++;
        }
        if (target == null) {
            if (limit > 0 && dug >= limit || !steady()) return false;
            known.removeIf(pos -> !still(pos));
            for (BlockPos pos : known) {
                if (hands.inReach(pos) && hands.visible(pos) != null) { target = pos; break; }
            }
            if (target == null) return false;
            navigator.cancel(owner);
            leg = null;
            digging = 0;
        }
        LiveTerrain now = navigator.look();
        if (++digging > 40 + 4 * Math.min(2000, now.digTicks(target.getX(), target.getY(), target.getZ())) || !hands.inReach(target)
                || hands.dig(target, now) == Hands.Dig.BLOCKED) {
            // Seen from where it was chosen, and not any more. The route will come closer.
            if (digging > 40) forget(target);
            hands.stopDigging();
            target = null;
        }
        return true;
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
        if (loot == null) {
            loot = nearestLoot();
            if (loot == null) return false;
            navigator.cancel(owner);
            chasing = 0;
        }
        BlockPos at = loot.blockPosition();
        Goal goal = Goal.near(at.getX(), at.getY(), at.getZ(), 1);
        if (navigator.active()) return true;
        if (navigator.state() == Navigator.State.FAILED && navigator.owns(owner) && goal.equals(navigator.goal())) {
            lootGivenUp.add(loot.getId());
            navigator.cancel(owner);
            loot = null;
            return false;
        }
        // Standing on it without it going in means the pack is full, and that is not for this to solve.
        if (goal.reached(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()) && chasing > 40) { lootGivenUp.add(loot.getId()); loot = null; return false; }
        navigator.go(owner, goal);
        return true;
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

    private void travel() {
        boolean mine = navigator.owns(owner);
        if (mine && navigator.active() && (leg == null || known.isEmpty())) return;
        if (!known.isEmpty()) {
            if (mine && navigator.state() == Navigator.State.ARRIVED && leg == null) {
                // Got to one and could still not dig it. Not that one, then.
                BlockPos here = mc.player.blockPosition();
                known.stream().min((a, b) -> Double.compare(a.distSqr(here), b.distSqr(here))).ifPresent(this::forget);
            } else if (mine && navigator.state() == Navigator.State.FAILED && leg == null) {
                new ArrayList<>(known).forEach(this::forget);
            }
            leg = null;
            if (known.isEmpty()) { navigator.cancel(owner); return; }
            navigator.go(owner, Goal.any(known.stream().map(pos -> Goal.touching(pos.getX(), pos.getY(), pos.getZ())).toList()));
            return;
        }
        if (finder != null) return;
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
