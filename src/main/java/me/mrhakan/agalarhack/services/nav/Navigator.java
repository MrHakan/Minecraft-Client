package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import me.mrhakan.agalarhack.services.OpenScreens;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;
import me.mrhakan.agalarhack.services.PlayerInputOverrides.Key;
import me.mrhakan.agalarhack.services.RotationService;
import me.mrhakan.agalarhack.services.nav.Route.Move;
import me.mrhakan.agalarhack.services.nav.Route.Step;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Takes the player somewhere: finds a route and walks it, digging, building, climbing, swimming and
 * opening doors as the route calls for.
 *
 * <p>Everything happens the way a player does it. The view turns to what is dug or placed, the keys
 * held are the movement keys, and nothing is ever said in chat. One owner at a time has the wheel;
 * whoever asks next takes it, and the one before can see that it lost it.
 *
 * <p>A route is a plan made from what the world looked like. Every move looks at the world again
 * before it is made: what got in the way is dug if that is allowed, and what no longer works sends
 * the player back to planning. A move that keeps failing is held against the place it failed in, so
 * the next plan goes another way.
 */
public final class Navigator {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("agalarhack-travel");
    public enum State { IDLE, SEARCHING, MOVING, ARRIVED, FAILED }

    /**
     * What the player lets it do.
     *
     * @param dig       break natural blocks
     * @param breakBuilt break blocks somebody placed, too. Storage and the like never
     * @param build     place spare blocks
     * @param leap      jump over gaps
     * @param maxDrop   furthest fall, in blocks
     */
    public record Preferences(boolean dig, boolean breakBuilt, boolean build, boolean leap, boolean sprint, boolean avoidMobs, int maxDrop) {
        public static final Preferences DEFAULT = new Preferences(true, false, true, true, true, true, 3);
    }

    private static final long STANDING_SLICE = 12_000_000, WALKING_SLICE = 3_000_000;
    /** Blocks from the end of an unfinished route at which working out the rest begins. */
    private static final double LOOK_AHEAD = 24;
    private static final int MAX_RETRIES = 8;
    /** Ticks to give a slow server to send the ground the player is about to walk on. */
    private static final int MAX_WAIT = 1200;
    private static final int LONGEST_SHORTCUT = 12;

    private final Minecraft mc;
    private final Toolbelt tools;
    private final Hands hands;
    private Supplier<Preferences> wishes = () -> Preferences.DEFAULT;
    private Preferences preferences = Preferences.DEFAULT;
    private Listener listener = (owner, state, problem) -> { };
    private Predicate<BlockPos> keep = pos -> false;

    private String owner;
    private Goal goal;
    private State state = State.IDLE;
    private String problem;
    private ClientLevel world;

    private RouteSearch search, ahead;
    private boolean aheadTried;
    private Route route;
    private int index;
    private int stepTicks, waited, retries, farthest;
    private boolean linedUp;
    /** Out of breath, and staying at the surface until it is back. */
    private boolean winded;
    /** Nearly out of breath under water, and leaving the route to come up for it. */
    private boolean gasping;
    private int gaspAgain;
    private final Map<Long, Double> blamed = new HashMap<>();
    /** The world as it is this tick. */
    private LiveTerrain now;

    public Navigator(Minecraft mc, InventoryService inventory, RotationService rotations) {
        this.mc = mc;
        tools = new Toolbelt(mc, inventory);
        hands = new Hands(mc, rotations, tools);
    }

    /** Told once when a journey ends by itself, whether it got there or not. */
    public interface Listener { void ended(String owner, State state, String problem); }

    /** Where to read what is allowed. Asked again for every plan. */
    public void preferences(Supplier<Preferences> wishes) { this.wishes = wishes; }
    public void listener(Listener listener) { this.listener = listener; }
    /** How many of an item are needed for something else, and not for bridges. */
    public void promised(java.util.function.ToIntFunction<net.minecraft.world.item.Item> promised) { tools.promised(promised); }
    /** Blocks that must be left standing whatever they are made of. Added to those that are already. */
    public void keep(Predicate<BlockPos> keep) { this.keep = this.keep.or(keep); }
    /** Told about every block put down to walk or climb on. */
    public void placed(java.util.function.Consumer<BlockPos> placed) { hands.placed(placed); }
    /** The block to be used up first for bridges and the like, or null when none is to spare. */
    public net.minecraft.world.item.Item spare() { return tools.spare(); }
    public int spareBlocks() { return tools.spareBlocks(); }
    /** A point on a block that can be seen from here and is in reach, or null. */
    public Vec3 visible(BlockPos pos) { return hands.visible(pos); }

    Toolbelt tools() { return tools; }
    Hands hands() { return hands; }
    LiveTerrain look() { return new LiveTerrain(mc, tools, keep, preferences.breakBuilt(), false, Map.of()); }

    /**
     * Sets off for a goal, taking over from whoever was travelling. Asking again for the goal already
     * being travelled to changes nothing.
     */
    public boolean go(String owner, Goal goal) {
        if (mc.player == null || mc.level == null || !mc.player.isAlive()) return false;
        if (active() && owner.equals(this.owner) && goal.equals(this.goal)) return true;
        halt();
        blamed.clear();
        gasping = false;
        gaspAgain = 0;
        this.owner = owner;
        this.goal = goal;
        world = mc.level;
        problem = null;
        retries = 0;
        replan();
        return true;
    }

    public State state() { return state; }
    public boolean active() { return state == State.SEARCHING || state == State.MOVING; }
    /** Whether this owner's journey is the one that is, or last was, under way. */
    public boolean owns(String owner) { return owner.equals(this.owner); }
    public Goal goal() { return goal; }
    /** Why the last journey ended early, or null. */
    public String problem() { return problem; }
    /** What is left of the route being walked, for drawing it. Empty while there is none. */
    public List<Step> remaining() { return route == null ? List.of() : route.steps().subList(Math.max(0, index - 1), route.steps().size()); }

    /**
     * Somewhere a block can be seen and touched from, or an empty cell filled. When no such place is
     * known, right beside it.
     *
     * @param closer how many blocks nearer than arm's length to be, for when further off was not enough
     */
    public Goal within(BlockPos block, int closer) {
        Goal places = within(block, closer, false);
        return places != null ? places : Goal.touching(block.getX(), block.getY(), block.getZ());
    }

    /** The same, but nowhere one would have to swim, for standing there a while. Null when there is no such place. */
    public Goal ashoreWithin(BlockPos block, int closer) { return within(block, closer, true); }

    private Goal within(BlockPos block, int closer, boolean dry) {
        LiveTerrain look = look();
        List<Goal> places = new ArrayList<>();
        Vec3 middle = Vec3.atCenterOf(block);
        double reach = Math.min(4.2, mc.player.blockInteractionRange() - 0.3) - closer;
        for (BlockPos feet : BlockPos.betweenClosed(block.offset(-4, -5, -4), block.offset(4, 3, 4))) {
            if (places.size() == 64) break;
            int stand = RouteSearch.stand(look, feet.getX(), feet.getY(), feet.getZ());
            if (stand < 0 || !Terrain.open(look.at(feet.getX(), feet.getY() + 1, feet.getZ())) || stand > 3 && !Terrain.open(look.at(feet.getX(), feet.getY() + 2, feet.getZ()))) continue;
            if (dry && ((look.at(feet.getX(), feet.getY() + 1, feet.getZ()) & Terrain.WATER) != 0
                    || (look.at(feet.getX(), feet.getY(), feet.getZ()) & Terrain.WATER) != 0 && !Terrain.floor(look.at(feet.getX(), feet.getY() - 1, feet.getZ())))) continue;
            // Standing in it would be in the way of filling it.
            if (feet.getX() == block.getX() && feet.getZ() == block.getZ() && (feet.getY() == block.getY() || feet.getY() == block.getY() - 1)) continue;
            Vec3 eye = new Vec3(feet.getX() + 0.5, feet.getY() + stand / 16.0 + mc.player.getEyeHeight(Pose.STANDING), feet.getZ() + 0.5);
            if (eye.distanceTo(middle) > reach) continue;
            HitResult hit = mc.level.clip(new ClipContext(eye, middle, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() == HitResult.Type.BLOCK && !((BlockHitResult) hit).getBlockPos().equals(block)) continue;
            places.add(Goal.at(feet.getX(), feet.getY(), feet.getZ()));
        }
        return places.isEmpty() ? null : Goal.any(places);
    }

    /**
     * One tick of getting away from a point, for when there is no time to plan: whichever way leads
     * furthest from it over ground that can be walked on. Does nothing when there is none.
     */
    public void backAway(Vec3 from) {
        if (mc.player == null || mc.level == null) return;
        LiveTerrain look = look();
        Vec3 at = mc.player.position();
        double furthest = at.distanceToSqr(from);
        Vec3 best = null;
        for (int way = 0; way < 16; way++) {
            double angle = Math.PI / 8 * way;
            Vec3 to = at.add(Math.cos(angle) * 1.6, 0, Math.sin(angle) * 1.6);
            BlockPos cell = BlockPos.containing(to.x, at.y + 0.01, to.z);
            boolean safe = false;
            for (int down = 0; down <= 1 && !safe; down++) safe = RouteSearch.stand(look, cell.getX(), cell.getY() - down, cell.getZ()) >= 0;
            if (!safe || !Terrain.open(look.at(cell.getX(), cell.getY(), cell.getZ())) || !Terrain.open(look.at(cell.getX(), cell.getY() + 1, cell.getZ()))) continue;
            if (to.distanceToSqr(from) > furthest) { furthest = to.distanceToSqr(from); best = to; }
        }
        if (best != null) press(Hands.yaw(best.x - at.x, best.z - at.z), true);
    }

    /**
     * One tick of getting out of lava: up, and along the shortest way through it to somewhere to stand.
     * It kills in a few seconds, so there is no time for a proper search.
     */
    public void outOfLava() {
        if (mc.player == null || mc.level == null) return;
        LiveTerrain look = look();
        BlockPos start = mc.player.blockPosition(), dry = null;
        var queue = new java.util.ArrayDeque<BlockPos>(List.of(start));
        var from = new java.util.HashMap<BlockPos, BlockPos>();
        from.put(start, start);
        while (dry == null && !queue.isEmpty() && from.size() < 1500) {
            BlockPos at = queue.poll();
            boolean swims = (look.at(at.getX(), at.getY(), at.getZ()) & Terrain.LAVA) != 0;
            if (!swims && RouteSearch.stand(look, at.getX(), at.getY(), at.getZ()) >= 0 && Terrain.open(look.at(at.getX(), at.getY() + 1, at.getZ()))) { dry = at; break; }
            // Out of the lava one gets no higher than just above it.
            if (!swims && (look.at(at.getX(), at.getY() - 1, at.getZ()) & Terrain.LAVA) == 0) continue;
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                if (side == net.minecraft.core.Direction.UP && !swims) continue;
                BlockPos next = at.relative(side);
                int cell = look.at(next.getX(), next.getY(), next.getZ());
                if ((cell & Terrain.LAVA) == 0 && !Terrain.open(cell) || from.putIfAbsent(next, at) != null) continue;
                queue.add(next);
            }
        }
        PlayerInputOverrides.hold(Key.JUMP);
        if (dry == null) {
            // No edge low enough to climb. One block in it beside a wall makes a step.
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) if (hands.place(start.relative(side)) != Hands.Place.CANNOT_SEE) return;
            return;
        }
        BlockPos next = dry;
        for (BlockPos back = dry; !back.equals(start); back = from.get(back)) if (back.getX() != start.getX() || back.getZ() != start.getZ()) next = back;
        press(Hands.yaw(next.getX() + 0.5 - mc.player.getX(), next.getZ() + 0.5 - mc.player.getZ()), false);
    }

    /**
     * One tick of running at something that will not stand still to be planned for. False when no step
     * over ground that can be walked on brings the player any closer.
     */
    public boolean closeIn(Vec3 to) {
        if (mc.player == null || mc.level == null) return false;
        LiveTerrain look = look();
        Vec3 at = mc.player.position();
        double straight = Math.atan2(to.z - at.z, to.x - at.x);
        // Straight ahead first, then further and further to either side of it.
        for (int turn = 0; turn <= 6; turn++) {
            double angle = straight + (turn % 2 == 0 ? 1 : -1) * ((turn + 1) / 2) * Math.PI / 8;
            BlockPos cell = BlockPos.containing(at.x + Math.cos(angle), at.y + 0.01, at.z + Math.sin(angle));
            for (int up : new int[] { 0, 1, -1 }) {
                int y = cell.getY() + up;
                if (RouteSearch.stand(look, cell.getX(), y, cell.getZ()) < 0 || !Terrain.open(look.at(cell.getX(), y, cell.getZ()))
                        || !Terrain.open(look.at(cell.getX(), y + 1, cell.getZ()))) continue;
                if (up == 1 && mc.player.onGround()) PlayerInputOverrides.hold(Key.JUMP);
                press(Hands.yaw(Math.cos(angle), Math.sin(angle)), true);
                return true;
            }
        }
        return false;
    }

    /** One tick of leaning towards a point as far as the ground allows, without stepping off it. */
    public void lean(Vec3 to) {
        if (mc.player == null) return;
        PlayerInputOverrides.hold(Key.SNEAK);
        creep(to.x, to.z);
    }

    /** Whether a block is part of the world rather than something somebody built, as far as its kind can tell. */
    public static boolean isNatural(BlockState state) { return (BlockTraits.of(state) & (BlockTraits.BUILT | Terrain.KEEP)) == 0; }

    /** Stops, if it is this owner's journey. */
    public void cancel(String owner) { if (owns(owner)) stop(); }

    public void stop() {
        halt();
        owner = null;
        goal = null;
        state = State.IDLE;
        problem = null;
    }

    /** Lets go of whatever was being dug, without giving up the journey. */
    public void hold() { hands.stopDigging(); }

    public void worldChanged() { stop(); BlockTraits.forget(); }

    private void halt() {
        if (active()) hands.letGo();
        search = ahead = null;
        route = null;
    }

    private void replan() {
        preferences = wishes.get();
        search = ahead = null;
        aheadTried = false;
        route = null;
        waited = 0;
        state = State.SEARCHING;
    }

    private void end(State result, String why) {
        halt();
        state = result;
        problem = why;
        listener.ended(owner, result, why);
    }

    public void tick() {
        if (!active()) return;
        if (mc.player == null || mc.level != world || !mc.player.isAlive()) { end(State.FAILED, "the journey was cut short"); return; }
        // At an open chest or in a paused game. The route is still good afterwards.
        if (OpenScreens.stops(mc)) { hands.stopDigging(); return; }
        hands.beginTick();
        try {
            now = look();
            if (gasp()) return;
            if (route == null) think();
            else follow();
        } catch (RuntimeException failure) {
            // Left to escape, this would be the last tick anything here ever ran.
            LOGGER.error("Navigator failed", failure);
            end(State.FAILED, "something went wrong; the log says what");
        } finally {
            now = null;
        }
    }

    // ---------------------------------------------------------------- finding the way

    private RouteSearch.Rules rules() {
        int spare = preferences.build() ? Math.min(tools.spareBlocks(), 256) : 0;
        boolean canSprint = mc.player.getFoodData().getFoodLevel() > 6 || mc.player.getAbilities().mayfly;
        RouteSearch.Rules rules = new RouteSearch.Rules(preferences.dig(), spare, preferences.maxDrop(), preferences.leap() && canSprint);
        // Whoever is after air already goes for the nearest there is, however far.
        return gasping || needsNoAir() ? rules.holding(Integer.MAX_VALUE) : rules;
    }

    private boolean needsNoAir() { return mc.player.canBreatheUnderwater() || MobEffectUtil.hasWaterBreathing(mc.player) || mc.player.getAbilities().invulnerable; }

    /** Whether it is time to come up: the deeper the water overhead, the sooner. */
    boolean outOfBreath() {
        if (!mc.player.isUnderWater() || needsNoAir()) return false;
        BlockPos.MutableBlockPos eye = BlockPos.containing(mc.player.getEyePosition()).mutable();
        int deep = 0;
        while (deep < 20 && mc.level.getFluidState(eye).is(FluidTags.WATER)) { eye.move(0, 1, 0); deep++; }
        // A ceiling of rock means finding a way round it first.
        if (!mc.level.getBlockState(eye).getCollisionShape(mc.level, eye).isEmpty()) deep += 8;
        return mc.player.getAirSupply() < Math.min(50 + 10 * deep, 200);
    }

    /** Goes wherever there is air to breathe, and stays there until out of breath no longer. */
    void breathe(String owner) { go(owner, air(look())); }

    /** Goes to the nearest dry place there is to stand on. */
    public void ashore(String owner) {
        LiveTerrain look = look();
        go(owner, nearest((x, y, z) -> ((look.at(x, y, z) | look.at(x, y + 1, z)) & Terrain.WATER) == 0 && RouteSearch.stand(look, x, y, z) >= 0));
    }

    private static Goal air(Terrain look) { return nearest((x, y, z) -> (look.at(x, y + 1, z) & Terrain.WATER) == 0); }

    interface Place { boolean suits(int x, int y, int z); }

    /** With no idea where to look, everything around is looked at in order of how long it takes to get there. */
    static Goal nearest(Place place) {
        return new Goal() {
            @Override public boolean reached(int x, int y, int z) { return place.suits(x, y, z); }
            @Override public double estimate(int x, int y, int z) { return 0; }
        };
    }

    /** True while coming up for air is all there is time for. */
    private boolean gasp() {
        if (gaspAgain > 0) gaspAgain--;
        if (!gasping) {
            if (gaspAgain > 0 || !outOfBreath()) return false;
            gasping = true;
            hands.stopDigging();
            replan();
            return false;
        }
        if (mc.player.isUnderWater()) return false;
        if (mc.player.isInWater()) PlayerInputOverrides.hold(Key.JUMP);
        if (mc.player.getAirSupply() < mc.player.getMaxAirSupply() - 10) return true;
        gasping = false;
        retry(null);
        return !active();
    }

    private LiveTerrain survey() { return new LiveTerrain(mc, tools, keep, preferences.breakBuilt(), preferences.avoidMobs(), blamed); }

    private void think() {
        if (mc.player.isInWater()) PlayerInputOverrides.hold(Key.JUMP);
        if (search == null) {
            BlockPos start = footing();
            if (start == null || !surroundingsLoaded()) {
                if (++waited > (start == null ? 200 : MAX_WAIT)) end(State.FAILED, start == null ? "there is nothing here to stand on" : "the world around you has not loaded");
                return;
            }
            LiveTerrain ground = survey();
            search = new RouteSearch(ground, gasping ? air(ground) : goal, rules(), start.getX(), start.getY(), start.getZ(), Math.max(0, RouteSearch.stand(now, start.getX(), start.getY(), start.getZ())));
        }
        switch (search.advance(STANDING_SLICE)) {
            case RUNNING -> { }
            case UNREACHABLE -> {
                if (!gasping) { end(State.FAILED, retries == 0 ? "there is no way there" : "every way there turned out to be blocked"); return; }
                // Nothing to breathe anywhere near. Then the goal is as good a direction as any.
                gasping = false;
                gaspAgain = 200;
                replan();
            }
            case FOUND, PARTIAL -> {
                route = search.route();
                search = null;
                index = 1;
                farthest = 0;
                stepTicks = 0;
                linedUp = false;
                state = State.MOVING;
            }
        }
    }

    /** The cell the player is standing in, which near an edge is not the one the feet are over. */
    private BlockPos footing() {
        Vec3 at = mc.player.position();
        BlockPos under = BlockPos.containing(at.x, at.y + 0.01, at.z);
        if (RouteSearch.stand(now, under.getX(), under.getY(), under.getZ()) >= 0) return under;
        if (!mc.player.onGround()) return null;
        BlockPos best = null;
        double nearest = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos cell = under.offset(dx, 0, dz);
            int stand = RouteSearch.stand(now, cell.getX(), cell.getY(), cell.getZ());
            if (stand < 0 || Math.abs(cell.getY() + stand / 16.0 - at.y) > 0.3) continue;
            double far = Math.hypot(cell.getX() + 0.5 - at.x, cell.getZ() + 0.5 - at.z);
            if (far < nearest && far < 1.15) { nearest = far; best = cell; }
        }
        return best;
    }

    private boolean surroundingsLoaded() {
        int x = mc.player.getBlockX(), y = mc.player.getBlockY(), z = mc.player.getBlockZ();
        for (int dx = -10; dx <= 10; dx += 10) for (int dz = -10; dz <= 10; dz += 10) {
            if ((now.at(x + dx, y, z + dz) & Terrain.UNKNOWN) != 0) return false;
        }
        return true;
    }

    /** Works out the next stretch of an unfinished route while this one is still being walked. */
    private void lookAhead() {
        if (route.complete() || aheadTried) return;
        Step end = route.end();
        if (ahead == null) {
            if (mc.player.position().distanceTo(middle(end)) > LOOK_AHEAD) return;
            ahead = new RouteSearch(survey(), goal, rules(), end.x(), end.y(), end.z(), end.rise());
        }
        switch (ahead.advance(WALKING_SLICE)) {
            case RUNNING -> { }
            case UNREACHABLE -> { ahead = null; aheadTried = true; }
            case FOUND, PARTIAL -> {
                // What has been walked is dropped, so a journey of any length stays a short list.
                List<Step> left = route.steps().subList(index - 1, route.steps().size());
                route = new Route(left, false, 0).then(ahead.route());
                index = 1;
                farthest = 0;
                ahead = null;
            }
        }
    }

    // ---------------------------------------------------------------- walking it

    private void follow() {
        List<Step> steps = route.steps();
        for (int i = Math.min(index + 4, steps.size() - 1); i >= index; i--) if (isAt(steps.get(i))) { reached(i); break; }
        lookAhead();
        steps = route.steps();
        if (index >= steps.size()) { finish(steps.getLast()); return; }

        Step from = steps.get(index - 1), to = steps.get(index);
        if (lost(from, to)) { retry(null); return; }
        // Digging is allowed the time it takes; everything else has a few seconds.
        if (++stepTicks > 80 + 4 * Math.min(to.cost(), 2000)) { retry(to); return; }
        if ((now.at(to.x(), to.y(), to.z()) & Terrain.UNSAFE) != 0) { retry(to); return; }
        switch (to.move()) {
            case START, WALK -> walk(from, to);
            case JUMP -> jump(from, to);
            case DROP -> drop(from, to);
            case SWIM -> swim(from, to);
            case CLIMB -> climb(to);
            case BRIDGE -> bridge(from, to);
            case PILLAR -> pillar(from, to);
            case DIG_DOWN -> digDown(from, to);
            case LEAP -> leap(from, to);
        }
    }

    private void reached(int i) {
        index = i + 1;
        stepTicks = 0;
        linedUp = false;
        // Getting well past where the last trouble was means it is behind us.
        if (index > farthest + 8) { farthest = index; retries = 0; }
    }

    private void finish(Step end) {
        if (gasping) {
            // Right under the surface. Up the last bit, which is not a step of its own.
            PlayerInputOverrides.hold(Key.JUMP);
            if (++stepTicks > 40) retry(null);
            return;
        }
        if (!route.complete()) {
            // The rest was not ready in time. Plan again from here.
            replan();
            return;
        }
        if (mc.player.onGround() && !approach(end.x() + 0.5, end.z() + 0.5, 0.25) && ++stepTicks < 60) return;
        end(State.ARRIVED, null);
    }

    private void retry(Step blame) {
        if (blame != null) blamed.merge(BlockPos.asLong(blame.x(), blame.y(), blame.z()), 60.0, Double::sum);
        if (++retries > MAX_RETRIES) {
            end(State.FAILED, "kept getting stuck near " + mc.player.blockPosition().toShortString());
            return;
        }
        hands.stopDigging();
        replan();
    }

    private boolean isAt(Step step) {
        Vec3 at = mc.player.position();
        if ((int) Math.floor(at.x) != step.x() || (int) Math.floor(at.z) != step.z()) return false;
        double up = at.y - step.floorY();
        int cell = now.at(step.x(), step.y(), step.z());
        if ((cell & Terrain.WATER) != 0) return up > -0.4 && up < 1 && mc.player.isInWater();
        if ((cell & Terrain.CLIMB) != 0) return up > -0.1 && up < 0.9;
        // Leaning over an edge to build puts the player's middle over the next cell while their feet are not in it yet.
        return mc.player.onGround() && Math.abs(up) < 0.15 && RouteSearch.stand(now, step.x(), step.y(), step.z()) >= 0;
    }

    /** Knocked off, washed away, or fallen past where the route went. */
    private boolean lost(Step from, Step to) {
        Vec3 at = mc.player.position();
        double x0 = from.x() + 0.5, z0 = from.z() + 0.5, dx = to.x() - from.x(), dz = to.z() - from.z(), length = dx * dx + dz * dz;
        double along = length == 0 ? 0 : Math.clamp(((at.x - x0) * dx + (at.z - z0) * dz) / length, 0, 1);
        double off = Math.hypot(at.x - x0 - dx * along, at.z - z0 - dz * along);
        if (off > 2.6) return true;
        return (mc.player.onGround() || mc.player.isInWater()) && at.y < Math.min(from.floorY(), to.floorY()) - 0.9;
    }

    private void walk(Step from, Step to) {
        if (!clear(to.x(), to.y(), to.z(), to.rise()) || !doors(from, to)) return;
        if (to.rise() == 0 && (now.at(to.x(), to.y(), to.z()) & Terrain.CLIMB) == 0 && !Terrain.floor(now.at(to.x(), to.y() - 1, to.z()))) { retry(to); return; }
        onward(to);
    }

    /** Along the floor, straight for the furthest cell of the route that nothing stands between. */
    private void onward(Step to) {
        List<Step> steps = route.steps();
        Vec3 at = mc.player.position();
        int far = index;
        while (far + 1 < steps.size() && far - index < LONGEST_SHORTCUT && flat(steps.get(far + 1), to) && sweep(at, steps.get(far + 1))) far++;
        while (index < far && flat(steps.get(index), to) && nearer(steps.get(index + 1), steps.get(index))) reached(index);
        Step aim = steps.get(far);
        boolean last = index >= steps.size() - 1;
        boolean careful = last || precise(steps.get(Math.min(far + 1, steps.size() - 1)).move());
        if (careful && far == index && far + 1 >= steps.size()) { approach(aim.x() + 0.5, aim.z() + 0.5, 0.2); return; }
        steer(aim.x() + 0.5, aim.z() + 0.5, !careful || at.distanceTo(middle(aim)) > 2.5);
    }

    private boolean flat(Step step, Step like) { return step.move() == Move.WALK && step.y() == like.y() && step.rise() == like.rise(); }

    private boolean nearer(Step one, Step other) {
        Vec3 at = mc.player.position();
        return at.distanceToSqr(middle(one)) <= at.distanceToSqr(middle(other));
    }

    private static boolean precise(Move move) { return move == Move.BRIDGE || move == Move.PILLAR || move == Move.DIG_DOWN || move == Move.LEAP; }

    /** Whether the player's whole width can walk a straight line to a cell with ground under it all the way. */
    private boolean sweep(Vec3 at, Step to) {
        double dx = to.x() + 0.5 - at.x, dz = to.z() + 0.5 - at.z;
        int points = (int) Math.ceil(Math.hypot(dx, dz) * 4);
        for (int i = 1; i <= points; i++) {
            double x = at.x + dx * i / points, z = at.z + dz * i / points;
            for (int corner = 0; corner < 4; corner++) {
                int cx = (int) Math.floor(x + ((corner & 1) == 0 ? -0.33 : 0.33)), cz = (int) Math.floor(z + ((corner & 2) == 0 ? -0.33 : 0.33));
                int feet = now.at(cx, to.y(), cz), head = now.at(cx, to.y() + 1, cz);
                if ((feet & (Terrain.OBSTACLE | Terrain.UNSAFE | Terrain.SHUT_X | Terrain.SHUT_Z | Terrain.WATER)) != 0 || Terrain.top(feet) != to.rise() || !Terrain.open(head)) return false;
                if (to.rise() == 0 && !Terrain.floor(now.at(cx, to.y() - 1, cz))) return false;
                if (to.rise() > 3 && !Terrain.open(now.at(cx, to.y() + 2, cz))) return false;
            }
        }
        return true;
    }

    private void jump(Step from, Step to) {
        if (!clear(from.x(), from.y() + 2, from.z()) || !clear(to.x(), to.y(), to.z(), to.rise()) || !doors(from, to)) return;
        if (to.rise() == 0 && !Terrain.floor(now.at(to.x(), to.y() - 1, to.z())) && (now.at(to.x(), to.y(), to.z()) & Terrain.CLIMB) == 0) { retry(to); return; }
        double x = to.x() + 0.5, z = to.z() + 0.5;
        if (mc.player.isInWater() || mc.player.onClimbable()) {
            steer(x, z, false);
            PlayerInputOverrides.hold(Key.JUMP);
            return;
        }
        if (!mc.player.onGround()) {
            // Forward until the feet are over the edge, and only then mind where they come down.
            if (mc.player.getY() < to.floorY()) steer(x, z, false);
            else glide(x, z, to.floorY());
            return;
        }
        boolean straight = from.x() == to.x() || from.z() == to.z();
        double across = from.x() == to.x() ? mc.player.getX() - x : mc.player.getZ() - z;
        if (straight && Math.abs(across) > 0.25 && !mc.player.horizontalCollision) { approach(from.x() + 0.5, from.z() + 0.5, 0.2); return; }
        steer(x, z, true);
        double left = Math.max(Math.abs(mc.player.getX() - x), Math.abs(mc.player.getZ() - z));
        if (left < 1.45 && to.floorY() - mc.player.getY() > 0.55) PlayerInputOverrides.hold(Key.JUMP);
    }

    private void drop(Step from, Step to) {
        if (mc.player.onGround() || mc.player.isInWater()) {
            if (!doors(from, to)) return;
            for (int y = from.y() + 1; y >= to.y(); y--) {
                if (y == to.y() && to.rise() > 0) break;
                if (!clear(to.x(), y, to.z())) return;
            }
        }
        double x = to.x() + 0.5, z = to.z() + 0.5;
        if (mc.player.onGround() || mc.player.isInWater() || mc.player.onClimbable()) steer(x, z, from.y() - to.y() == 1 && !precise(after().move()));
        else glide(x, z, to.floorY());
    }

    private Step after() { return route.steps().get(Math.min(index + 1, route.steps().size() - 1)); }

    private void swim(Step from, Step to) {
        if (!clear(to.x(), to.y(), to.z(), to.rise()) || !doors(from, to)) return;
        double y = mc.player.getY();
        boolean along = to.x() != from.x() || to.z() != from.z(), under = (now.at(to.x(), to.y() + 1, to.z()) & Terrain.WATER) != 0;
        if (!along || !shoulders(from, to)) {
            if (along && under && dash(to) || crawl()) return;
            if (along) steer(to.x() + 0.5, to.z() + 0.5, false);
            else approach(to.x() + 0.5, to.z() + 0.5, 0.2);
        }
        if (!mc.player.isInWater()) return;
        if (!under || y < to.y() + 0.1) PlayerInputOverrides.hold(Key.JUMP);
        // Sneaking slows down whoever swims, and against running water that is backwards. Sinking does it too.
        else if (y > to.y() + 0.6 && push() == Vec3.ZERO) PlayerInputOverrides.hold(Key.SNEAK);
    }

    /**
     * Gets back onto the line of a step before going in between walls, when running water has carried the
     * player off it. True while that is what this tick was for: straight on would be into the door jamb.
     */
    private boolean shoulders(Step from, Step to) {
        boolean alongX = from.z() == to.z();
        if (!alongX && from.x() != to.x()) return false;
        double across = alongX ? mc.player.getZ() - to.z() - 0.5 : mc.player.getX() - to.x() - 0.5;
        // A doorway one wide leaves a fifth of a block on either side.
        if (Math.abs(across) < 0.21) return false;
        int side = across > 0 ? 1 : -1, x = to.x() + (alongX ? 0 : side), z = to.z() + (alongX ? side : 0);
        if (Terrain.open(now.at(x, to.y(), z)) && Terrain.open(now.at(x, to.y() + 1, z))) return false;
        steer(alongX ? mc.player.getX() : to.x() + 0.5, alongX ? to.z() + 0.5 : mc.player.getZ(), false);
        return true;
    }

    /**
     * Flat out against running water, which wants the eyes under it: that way of swimming keeps more of
     * its speed, and gets on two to three times as fast. False when it is not the thing to do here.
     */
    private boolean dash(Step to) {
        if (!preferences.sprint() || mc.player.getFoodData().getFoodLevel() <= 6 || mc.player.getAirSupply() < 80) return false;
        if (!mc.player.isSwimming() && !mc.player.isUnderWater()) return false;
        double dx = to.x() + 0.5 - mc.player.getX(), dz = to.z() + 0.5 - mc.player.getZ(), far = Math.hypot(dx, dz);
        Vec3 push = push();
        if (far < 0.05 || (push.x * dx + push.z * dz) / far > -0.004) return false;
        float yaw = heading(dx, dz);
        hands.look(yaw, (float) Math.clamp((mc.player.getY() - to.y() - 0.25) * 45, -35, 35), 30);
        press(yaw, true);
        return true;
    }

    /** What running water does to the player's speed this tick, worked out as the game does. */
    private Vec3 push() {
        AABB box = mc.player.isInWater() ? mc.player.getFluidInteractionBox() : null;
        if (box == null) return Vec3.ZERO;
        Vec3 flow = Vec3.ZERO;
        double deep = 0, scale = 0;
        int cells = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(box.minX); x < box.maxX; x++) for (int y = Mth.floor(box.minY); y < box.maxY; y++) for (int z = Mth.floor(box.minZ); z < box.maxZ; z++) {
            FluidState fluid = mc.level.getFluidState(pos.set(x, y, z));
            double top = y + fluid.getHeight(mc.level, pos);
            if (!fluid.is(FluidTags.WATER) || top < box.minY) continue;
            deep = Math.max(deep, top - mc.player.getY());
            scale = fluid.getType().getFlowScale(mc.level);
            flow = flow.add(fluid.getFlow(mc.level, pos).scale(deep < 0.4 ? deep : 1));
            cells++;
        }
        return cells == 0 || flow.horizontalDistanceSqr() < 1e-5 ? Vec3.ZERO : flow.scale(scale / cells);
    }

    /**
     * Which way to swim to end up going in a direction: into running water by as much as it carries the
     * player aside. A swimmer is always a little stronger than the current, so there is always such a way.
     */
    private float heading(double dx, double dz) {
        Vec3 push = push();
        double far = Math.hypot(dx, dz);
        if (push == Vec3.ZERO || far < 1e-6) return Hands.yaw(dx, dz);
        double x = dx / far, z = dz / far, own = stroke(), aside = Math.clamp(push.z * x - push.x * z, -own * 0.95, own * 0.95);
        double ahead = Math.sqrt(own * own - aside * aside);
        return Hands.yaw(x * ahead + z * aside, z * ahead - x * aside);
    }

    /** The speed a swimmer gains in a tick. */
    private double stroke() {
        double wade = mc.player.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) * (mc.player.onGround() ? 1 : 0.5);
        return 0.98 * (0.02 + (mc.player.getSpeed() - 0.02) * wade);
    }

    /**
     * Swims the way a player in a hurry does: under the surface, flat out. It needs a stretch of deep
     * water to be worth going under for, and air. False when it is not the thing to do here.
     */
    private boolean crawl() {
        if (!preferences.sprint() || !mc.player.isInWater() || mc.player.getFoodData().getFoodLevel() <= 6) { winded = false; return false; }
        if (mc.player.getAirSupply() < 80) winded = true;
        else if (mc.player.getAirSupply() >= mc.player.getMaxAirSupply() - 20) winded = false;
        List<Step> steps = route.steps();
        Step to = steps.get(index);
        int far = index;
        while (far < steps.size() && far - index < LONGEST_SHORTCUT && deep(steps.get(far)) && steps.get(far).y() == to.y()) far++;
        if (winded || far - index < (mc.player.isSwimming() ? 3 : 6)) return false;
        Step aim = steps.get(index + 2);
        double depth = mc.player.getY() - to.y() - 0.25;
        float yaw = heading(aim.x() + 0.5 - mc.player.getX(), aim.z() + 0.5 - mc.player.getZ());
        hands.look(yaw, (float) Math.clamp(depth * 45, -35, 35), 30);
        press(yaw, true);
        if (!mc.player.isUnderWater() && !mc.player.isSwimming()) PlayerInputOverrides.hold(Key.SNEAK);
        return true;
    }

    private boolean deep(Step step) {
        return step.move() == Move.SWIM && (now.at(step.x(), step.y(), step.z()) & now.at(step.x(), step.y() - 1, step.z()) & Terrain.WATER) != 0;
    }

    private void climb(Step to) {
        if (!clear(to.x(), to.y(), to.z(), 0)) return;
        approach(to.x() + 0.5, to.z() + 0.5, 0.15);
        if (to.y() > mc.player.getY()) PlayerInputOverrides.hold(Key.JUMP);
    }

    private void bridge(Step from, Step to) {
        if (!clear(to.x(), to.y(), to.z(), 0)) return;
        BlockPos floor = new BlockPos(to.x(), to.y() - 1, to.z());
        if (Terrain.floor(now.at(floor.getX(), floor.getY(), floor.getZ()))) { onward(to); return; }
        // Sneaking is what keeps the player on the edge while leaning over it to see the side of the block.
        PlayerInputOverrides.hold(Key.SNEAK);
        if (!mc.player.onGround()) return;
        if (tools.spareBlocks() == 0) { retry(null); return; }
        if (hands.place(floor) == Hands.Place.CANNOT_SEE) {
            double lean = 0.76;
            creep(from.x() + 0.5 + (to.x() - from.x()) * lean, from.z() + 0.5 + (to.z() - from.z()) * lean);
        }
    }

    private void pillar(Step from, Step to) {
        if (!clear(from.x(), from.y() + 2, from.z())) return;
        if (tools.spareBlocks() == 0) { retry(null); return; }
        if (mc.player.onGround() && !approach(from.x() + 0.5, from.z() + 0.5, 0.18)) return;
        boolean ready = tools.readyToBuild();
        hands.look(mc.player.getYRot(), 90, 45);
        if (!ready || mc.player.getXRot() < 80) return;
        BlockPos into = new BlockPos(from.x(), from.y(), from.z());
        if (mc.player.onGround()) PlayerInputOverrides.hold(Key.JUMP);
        else if (mc.player.getY() >= to.y()) hands.place(into);
    }

    private void digDown(Step from, Step to) {
        if (!mc.player.onGround()) { glide(to.x() + 0.5, to.z() + 0.5, to.floorY()); return; }
        if (!approach(from.x() + 0.5, from.z() + 0.5, 0.18)) return;
        for (int y = from.y() - 1; y >= to.y(); y--) if (!clear(to.x(), y, to.z())) return;
    }

    private void leap(Step from, Step to) {
        int dx = Integer.signum(to.x() - from.x()), dz = Integer.signum(to.z() - from.z());
        int far = Math.abs(to.x() - from.x()) + Math.abs(to.z() - from.z());
        double x = to.x() + 0.5, z = to.z() + 0.5;
        if (!mc.player.onGround()) { glide(x, z, to.floorY()); return; }
        double along = (mc.player.getX() - from.x() - 0.5) * dx + (mc.player.getZ() - from.z() - 0.5) * dz;
        double across = Math.abs((mc.player.getX() - from.x() - 0.5) * dz) + Math.abs((mc.player.getZ() - from.z() - 0.5) * dx);
        if (!linedUp) {
            // Back to the near edge for a run at the long ones, and facing the right way for all of them.
            boolean wall = !Terrain.open(now.at(from.x() - dx, from.y(), from.z() - dz)) || !Terrain.open(now.at(from.x() - dx, from.y() + 1, from.z() - dz));
            double back = far == 2 ? 0 : wall ? 0.1 : 0.35;
            boolean there = approach(from.x() + 0.5 - dx * back, from.z() + 0.5 - dz * back, 0.14);
            float turn = hands.turn(Hands.yaw(dx, dz));
            hands.look(Hands.yaw(dx, dz), 12, 45);
            linedUp = there && Math.abs(turn) < 3;
            if (!linedUp) return;
        }
        if (across > 0.3) { linedUp = false; return; }
        hands.look(Hands.yaw(dx, dz), 12, 45);
        press(Hands.yaw(dx, dz), far > 2);
        if (along > (far == 2 ? 0.45 : 0.55)) PlayerInputOverrides.hold(Key.JUMP);
    }

    // ---------------------------------------------------------------- making room

    /** Makes the feet and head cells of a step passable. False while there is still something to dig. */
    private boolean clear(int x, int y, int z, int rise) {
        return (rise <= 3 || clear(x, y + 2, z)) && clear(x, y + 1, z) && (rise > 0 || clear(x, y, z));
    }

    private boolean clear(int x, int y, int z) {
        int cell = now.at(x, y, z);
        if (Terrain.open(cell)) return true;
        if ((cell & (Terrain.KEEP | Terrain.UNSAFE)) != 0 || !preferences.dig()) { retry(route.steps().get(Math.min(index, route.steps().size() - 1))); return false; }
        // It may have run in since the way was planned.
        if (RouteSearch.holdsBack(now, x, y, z, Terrain.LAVA)) { retry(route.steps().get(Math.min(index, route.steps().size() - 1))); return false; }
        BlockPos pos = new BlockPos(x, y, z);
        if (mc.player.isInWater()) PlayerInputOverrides.hold(Key.JUMP);
        if (hands.dig(pos, now) == Hands.Dig.BLOCKED) {
            // Not from here. A step back to the middle of the last cell is where the plan expected to dig from.
            Step from = route.steps().get(index - 1);
            if (approach(from.x() + 0.5, from.z() + 0.5, 0.15)) retry(route.steps().get(index));
        }
        return false;
    }

    /** Opens what is shut across the way of this step. False while it still is. */
    private boolean doors(Step from, Step to) {
        int axis = from.x() != to.x() ? from.z() != to.z() ? 0 : Terrain.SHUT_X : Terrain.SHUT_Z;
        if (from.x() == to.x() && from.z() == to.z() || axis == 0) return true;
        for (Step step : new Step[] { from, to }) for (int up = 0; up <= 1; up++) {
            int cell = now.at(step.x(), step.y() + up, step.z());
            if ((cell & axis) == 0) continue;
            if ((cell & Terrain.OPENS) == 0) { retry(to); return false; }
            hands.open(new BlockPos(step.x(), step.y() + up, step.z()));
            return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- the keys

    private static Vec3 middle(Step step) { return new Vec3(step.x() + 0.5, step.floorY(), step.z() + 0.5); }

    /** Heads for a point, the view following. */
    private void steer(double x, double z, boolean sprint) {
        double dx = x - mc.player.getX(), dz = z - mc.player.getZ();
        if (dx * dx + dz * dz < 0.0025) return;
        float yaw = heading(dx, dz);
        if (!hands.looking()) hands.look(yaw, 12, 30);
        press(yaw, sprint);
    }

    /** Heads for a point without turning, at sneaking pace. */
    private void creep(double x, double z) {
        double dx = x - mc.player.getX(), dz = z - mc.player.getZ();
        if (dx * dx + dz * dz < 0.0009) return;
        press(Hands.yaw(dx, dz), false);
    }

    /** Comes to rest at a point. True once there. */
    private boolean approach(double x, double z, double within) {
        double dx = x - mc.player.getX(), dz = z - mc.player.getZ(), far = Math.hypot(dx, dz);
        Vec3 motion = mc.player.getDeltaMovement();
        double speed = Math.hypot(motion.x, motion.z);
        if (far <= within && speed < 0.08) return true;
        // How much further the speed there already is will carry.
        double towards = far < 1e-6 ? 0 : (motion.x * dx + motion.z * dz) / far;
        if (far <= within || towards * 1.2 >= far) return false;
        // Sneaking is too weak against running water, and pulls down in any.
        if (far < 0.6 && !mc.player.isInWater()) {
            PlayerInputOverrides.hold(Key.SNEAK);
            press(Hands.yaw(dx, dz), false);
        } else steer(x, z, false);
        return false;
    }

    /** Steers a fall so that it comes down on a point rather than past it. */
    private void glide(double x, double z, double floor) {
        double dx = x - mc.player.getX(), dz = z - mc.player.getZ(), far = Math.hypot(dx, dz);
        if (far < 0.05) return;
        Vec3 motion = mc.player.getDeltaMovement();
        int left = 0;
        for (double y = mc.player.getY(), speed = motion.y; left < 60 && (y > floor || speed > 0); left++) { y += speed; speed = (speed - 0.08) * 0.98; }
        double towards = (motion.x * dx + motion.z * dz) / far;
        double carry = towards * (1 - Math.pow(0.91, left)) / 0.09;
        float yaw = Hands.yaw(dx, dz);
        if (carry < far - 0.1) press(yaw, mc.player.isSprinting());
        else if (carry > far + 0.15) press(yaw + 180, false);
    }

    /**
     * Holds whichever movement keys go closest to a direction, given where the view is pointing now.
     * Walking does not wait for the view that way, and still works while something else has it.
     */
    private void press(float yaw, boolean sprint) {
        int eighth = Math.floorMod(Math.round(hands.turn(yaw) / 45), 8);
        if (eighth == 0 || eighth == 1 || eighth == 7) PlayerInputOverrides.hold(Key.FORWARD);
        if (eighth >= 1 && eighth <= 3) PlayerInputOverrides.hold(Key.RIGHT);
        if (eighth >= 3 && eighth <= 5) PlayerInputOverrides.hold(Key.BACKWARD);
        if (eighth >= 5) PlayerInputOverrides.hold(Key.LEFT);
        if (sprint && eighth == 0 && preferences.sprint()) PlayerInputOverrides.hold(Key.SPRINT);
    }
}
