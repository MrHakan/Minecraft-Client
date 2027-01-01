package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import me.mrhakan.agalarhack.services.Gaze;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;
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
     * @param maxDrop   furthest fall onto something hard, in blocks. It never falls so far that it gets dangerous
     * @param natural   turn the view and work the way a person does, rather than as quickly as the game allows
     * @param hop       jump along while running straight on, as people do. It is faster and makes hungry
     * @param crouch    crouch for the bottom of a tree
     */
    public record Preferences(boolean dig, boolean breakBuilt, boolean build, boolean leap, boolean sprint, boolean avoidMobs, int maxDrop,
            boolean natural, boolean hop, boolean crouch) {
        public static final Preferences DEFAULT = new Preferences(true, false, true, true, true, true, 3, true, true, true);
    }

    private static final long STANDING_SLICE = 12_000_000, WALKING_SLICE = 3_000_000;
    /** Blocks from the end of an unfinished route at which working out the rest begins. */
    private static final double LOOK_AHEAD = 24;
    /** Blocks from there at which it had better be done. */
    private static final double HURRY = 12;
    private static final int MAX_RETRIES = 8;
    /** Ticks to give a slow server to send the ground the player is about to walk on. */
    private static final int MAX_WAIT = 1200;
    private static final int LONGEST_SHORTCUT = 12;
    /** Blocks of water ahead that make it worth going under for a moment to begin swimming, and the air that takes. */
    private static final int WORTH_SWIMMING = 3, AIR_TO_BEGIN = 60;
    /** How many steps ahead to look for somewhere to swim straight to. All of the near ones are looked at, of the far ones only these. */
    private static final int[] FAR_AHEAD = { 48, 32, 20 };
    /** How much room a swimmer wants on either side of the middle, and how much there has to be. Whoever brushes along a bank is lifted out by it. */
    private static final double ROOM = 0.48, LEAST_ROOM = 0.33;
    /** How far the feet of a swimmer are below the surface with the eyes just out of the water. */
    private static final double EYES_OUT = 0.3;
    /** Air to have left on coming up. */
    private static final int SPARE_AIR = 60;
    /** Ticks for which keys may be thought better of before the way is taken to be a bad one. */
    private static final int LONGEST_DOUBT = 12;
    /** Flat ground ahead that a hop needs, in blocks, and the food it takes to be worth it. */
    private static final int RUNWAY = 6, HUNGRY = 12;
    /** How often one is in the mood for hopping. A run along a line of its own misses no chance to, and in the same mood would spend more of the time in the air than people do. */
    private static final double LIVELY = 0.65, LIVELY_ON_ITS_LINE = 0.5;
    /** Furthest way to water, in ticks, that is worth it for somebody on fire. */
    private static final double TO_WATER = 60;
    /** Cells to look at for some, which is about as far as that. Nobody stands still on fire to think. */
    private static final int LOOK_FOR_WATER = 3000;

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
    /** Nearly out of breath under water, and leaving the route to come up for it. */
    private boolean gasping;
    /** On fire, and leaving the route for the water next to it. */
    private boolean burning;
    private int burnAgain;
    /** For how many ticks in a row the keys chosen would have hurt, and what by. */
    private int doubts;
    private String feared;
    /** Whether this stretch is hopped along, and how near danger was when it was last looked at. */
    private boolean lively;
    /** Where this journey would rather go when nothing speaks against it, and how much open ground ahead that takes. */
    private Whim whim = Whim.NONE;
    private static final double OPEN = 5;
    /** How much of it is given in to just now. It grows little by little, or one would run from side to side whenever a tree goes by. */
    private double given;
    /** Less than this is not worth looking whether there is room for it. */
    private static final double LEAST_GIVEN = 0.1;
    /** One gets where one is making for only slowly, and before that it is somewhere else again. So the further off it is, in blocks, the more is made of it. */
    private static final double SLOWLY = 5;
    private int mood, wary;
    /** Whether the last tick was for getting out of the way of something. */
    private boolean reacted;
    private double nerves;
    /** Swimming straight to a step further on, which may lead well away from the ones in between. */
    private boolean cutsAcross;
    /** For how many ticks it has swum on with no route to follow, and for how many it may. */
    private int drifted;
    private static final int LONGEST_DRIFT = 12;
    private final java.util.SplittableRandom chance = new java.util.SplittableRandom();
    private int gaspAgain;
    private final Faults blamed = new Faults();
    private final MoveTimes times = new MoveTimes();
    /** The ground that was passed and is out of sight. */
    private final Remembered<net.minecraft.world.level.chunk.LevelChunkSection[]> passed = new Remembered<>();
    /** What this journey has found out about how far it is, for its own goal. */
    private final Lessons lessons = new Lessons();
    /** The world as it is this tick. */
    private LiveTerrain now;

    public Navigator(Minecraft mc, InventoryService inventory, RotationService rotations) {
        this.mc = mc;
        tools = new Toolbelt(mc, inventory);
        hands = new Hands(mc, rotations, tools);
    }

    /** Who knows what the other modules do for the player. */
    public void company(me.mrhakan.agalarhack.services.Company company) { this.company = company; }
    private me.mrhakan.agalarhack.services.Company company;
    /** Whether water holds the player up, so that they go along the top of it and do not swim. */
    private boolean afloat() { return company != null && company.carriedByWater(); }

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
    LiveTerrain look() { return new LiveTerrain(mc, tools, keep, preferences.breakBuilt(), false, false, new Faults(), null); }
    Preferences wishes() { return wishes.get(); }
    /** What made it think better of its last step, or null. */
    public String feared() { return feared; }

    /**
     * Sets off for a goal, taking over from whoever was travelling. Asking again for the goal already
     * being travelled to changes nothing.
     */
    public boolean go(String owner, Goal goal) {
        if (mc.player == null || mc.level == null || !mc.player.isAlive()) return false;
        boolean on = active() && owner.equals(this.owner);
        if (on && goal.equals(this.goal)) return true;
        halt();
        blamed.forget();
        times.clear();
        lessons.forget();
        headway.begin();
        asked = false;
        // Whoever is after something that moves keeps to their line, or they would swing from side to side with every step it takes.
        if (!wishes.get().natural()) whim = Whim.NONE;
        else if (!on || whim == Whim.NONE) whim = new Whim(chance.nextLong());
        gasping = burning = false;
        burnAgain = doubts = 0;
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
    /** What the moves of this journey, or the last one, have taken so far. */
    MoveTimes times() { return times; }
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

    /** A step or two from a cell that is to be filled, with no part of the body in it any more. Null when there is no such place. */
    public Goal clearOf(BlockPos cell) {
        LiveTerrain look = look();
        List<Goal> places = new ArrayList<>();
        for (BlockPos feet : BlockPos.betweenClosed(cell.offset(-3, -2, -3), cell.offset(3, 2, 3))) {
            int x = feet.getX(), y = feet.getY(), z = feet.getZ();
            if (Math.max(Math.abs(x - cell.getX()), Math.abs(z - cell.getZ())) < 2 || RouteSearch.stand(look, x, y, z) < 0 || !Terrain.open(look.at(x, y + 1, z))) continue;
            if (((look.at(x, y, z) | look.at(x, y + 1, z)) & (Terrain.WATER | Terrain.LAVA)) == 0) places.add(Goal.at(x, y, z));
        }
        return places.isEmpty() ? null : Goal.any(places);
    }

    /** Right beside a trunk, on dry ground and with nothing in between, as somebody stands who is going to fell it. Null when there is no room. */
    Goal beside(BlockPos lowest) {
        LiveTerrain look = look();
        List<Goal> places = new ArrayList<>();
        for (BlockPos feet : BlockPos.betweenClosed(lowest.offset(-1, -1, -1), lowest.offset(1, 1, 1))) {
            int x = feet.getX(), y = feet.getY(), z = feet.getZ();
            if (x == lowest.getX() && z == lowest.getZ()) continue;
            int stand = RouteSearch.stand(look, x, y, z);
            if (stand < 0 || stand > 3 || !Terrain.open(look.at(x, y + 1, z)) || ((look.at(x, y, z) | look.at(x, y + 1, z)) & Terrain.WATER) != 0) continue;
            // From up close the lowest log is behind the one above it until one crouches. Either will do to see that the way is free.
            Vec3 eye = new Vec3(x + 0.5, y + stand / 16.0 + mc.player.getEyeHeight(Pose.CROUCHING), z + 0.5);
            HitResult hit = mc.level.clip(new ClipContext(eye, Vec3.atCenterOf(lowest), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() != HitResult.Type.BLOCK) continue;
            BlockPos seen = ((BlockHitResult) hit).getBlockPos();
            if (seen.getX() == lowest.getX() && seen.getZ() == lowest.getZ()) places.add(Goal.at(x, y, z));
        }
        return places.isEmpty() ? null : Goal.any(places);
    }

    /** One tick of going to the middle of a cell close by without turning to it. True once there. */
    boolean stepTo(BlockPos cell) { return approach(cell.getX() + 0.5, cell.getZ() + 0.5, 0.2); }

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
     * furthest from it over ground that can be run on. Does nothing when there is none.
     */
    public void backAway(Vec3 from) {
        if (mc.player == null || mc.level == null) return;
        LiveTerrain look = look();
        Vec3 at = mc.player.position();
        double furthest = at.distanceToSqr(from);
        double best = Double.NaN;
        for (int way = 0; way < 16; way++) {
            double angle = Math.PI / 8 * way, cos = Math.cos(angle), sin = Math.sin(angle);
            int y = (int) Math.floor(at.y + 0.01);
            // Six blocks on, up and down a step at a time. A way that ends at a wall after one is no way out.
            for (int far = 1; far <= 6; far++) {
                int x = (int) Math.floor(at.x + cos * far), z = (int) Math.floor(at.z + sin * far), stand = Integer.MIN_VALUE;
                // A step up needs room for the head above where one comes from, and a step down above where one goes to.
                for (int step : new int[] { 0, -1, 1 }) if (stand == Integer.MIN_VALUE && RouteSearch.stand(look, x, y + step, z) >= 0 && Terrain.open(look.at(x, y + step + 1, z))
                        && (step == 0 || Terrain.open(step < 0 ? look.at(x, y + 1, z) : look.at((int) Math.floor(at.x + cos * (far - 1)), y + 2, (int) Math.floor(at.z + sin * (far - 1)))))) stand = y + step;
                if (stand == Integer.MIN_VALUE) break;
                y = stand;
                double off = from.distanceToSqr(at.x + cos * far, y, at.z + sin * far);
                if (off > furthest) { furthest = off; best = angle; }
            }
        }
        if (Double.isNaN(best)) return;
        float yaw = Hands.yaw(Math.cos(best), Math.sin(best));
        // Face first: running takes one further than walking backwards does.
        hands.look(yaw, 10, 8, Gaze.Pace.URGENT);
        if (mc.player.horizontalCollision && mc.player.onGround()) PlayerInputOverrides.hold(Key.JUMP);
        press(yaw, true);
        // Away from a blast and down a cliff is no improvement.
        foresee(look, 0);
    }

    // ---------------------------------------------------------------- seeing it coming

    /** What things would do to the player the way they are now. */
    Harm harm() {
        if (harmed == mc.player.tickCount && harm != null) return harm;
        harmed = mc.player.tickCount;
        double points = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD }) {
            var worn = mc.player.getItemBySlot(slot);
            points += Toolbelt.level(worn, Enchantments.PROTECTION) + 3 * Toolbelt.level(worn, Enchantments.FEATHER_FALLING);
        }
        var resistance = mc.player.getEffect(MobEffects.RESISTANCE);
        double left = (1 - Harm.absorbed(points)) * (resistance == null ? 1 : Math.max(0, 1 - 0.2 * (resistance.getAmplifier() + 1)));
        return harm = new Harm(mc.player.getHealth() + mc.player.getAbsorptionAmount(),
                mc.player.hasEffect(MobEffects.SLOW_FALLING) ? 10_000 : mc.player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE),
                mc.player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER), 1 - left, mc.player.hasEffect(MobEffects.FIRE_RESISTANCE), mc.player.getAbilities().invulnerable);
    }
    private Harm harm;
    private int harmed;

    /** The player's body as it is now, to be moved about in thought. */
    Body body(LiveTerrain ground) {
        Vec3 at = mc.player.position(), motion = mc.player.getDeltaMovement();
        Body body = new Body(ground.space(mc.player), build(), harm()).at(at.x, at.y, at.z).moving(motion.x, motion.y, motion.z)
                .standing(mc.player.onGround(), mc.player.isSprinting(), mc.player.fallDistance);
        body.low = mc.player.isShiftKeyDown();
        // The Speed module has its turn after this, and before anything moves again.
        if (mc.player.input.getMoveVector().lengthSquared() > 0) body.push();
        return body;
    }

    private Body.Build build() {
        return new Body.Build(mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) / (mc.player.isSprinting() ? 1.3F : 1), mc.player.getAttributeValue(Attributes.SNEAKING_SPEED),
                mc.player.getAttributeValue(Attributes.JUMP_STRENGTH) + mc.player.getJumpBoostPower(), mc.player.getAttributeValue(Attributes.GRAVITY),
                mc.player.maxUpStep(), me.mrhakan.agalarhack.module.movement.Step.ledge(mc.player.maxUpStep()), mc.player.getBbHeight(), company == null ? Boost.NONE : company.boost());
    }

    /** What a block takes this player, running and hopping, and for whom that was worked out. */
    private double running = Costs.SPRINT, hopping;
    private Body.Build paced;
    private boolean sprinted;

    /** Finds out how fast the player is now: potions, boots and the Speed module change it, and so does hunger. */
    private void takePace(boolean sprint) {
        Body.Build build = build();
        if (build.equals(paced) && sprint == sprinted) return;
        paced = build;
        sprinted = sprint;
        double usual = Body.pace(Body.Build.PLAIN, true, false);
        running = Costs.SPRINT * Math.clamp(Body.pace(build, sprint, false) / usual, 0.2, 5);
        hopping = Costs.SPRINT * Math.clamp(Body.pace(build, sprint, true) / usual, 0.2, 5);
    }

    private Body.Keys keys(java.util.Set<Key> asked) {
        return new Body.Keys(hands.facing(), (asked.contains(Key.FORWARD) ? 1 : 0) - (asked.contains(Key.BACKWARD) ? 1 : 0), (asked.contains(Key.LEFT) ? 1 : 0) - (asked.contains(Key.RIGHT) ? 1 : 0),
                asked.contains(Key.JUMP), asked.contains(Key.SNEAK), asked.contains(Key.SPRINT));
    }

    /**
     * How much holding these keys for one more tick is going to hurt, with the best made of it afterwards. As long as the
     * feet are on the ground that is stopping, and in the air whatever leads to the softest landing.
     */
    private static Body after(Body body, Body.Keys keys) {
        Body next = body.copy();
        next.tick(keys);
        if (next.wet || next.hurt > 0 && next.grounded) return next;
        if (next.grounded) return next.coast(keys.only(true), 10);
        Body best = null;
        for (Body.Keys then : new Body.Keys[] { keys.walking(), keys.only(false), new Body.Keys(keys.yaw(), -keys.forward(), -keys.left(), false, false, false) }) {
            Body one = next.copy();
            for (int i = 0; i < 100 && !one.wet && !one.grounded; i++) one.tick(then);
            // Coming down is not the end of it. The speed carries on for a bit, perhaps into what stands there.
            if (one.grounded) one.coast(keys.only(true), 10);
            if (best == null || one.hurt < best.hurt) best = one;
            if (best.hurt == 0) break;
        }
        return best;
    }

    /**
     * Thinks the keys just chosen through to where they lead, before they are used. Any that end in more damage than the
     * step they are for was planned with are exchanged for ones that do not: slower, crouching, not at all, or back.
     *
     * @param expected how much the step was known to hurt when it was chosen
     * @return whether the keys were good as they were
     */
    private boolean foresee(LiveTerrain ground, double expected) {
        var asked = PlayerInputOverrides.asked();
        // No keys at all is a choice as well, for somebody who is still moving.
        if (asked.isEmpty() && mc.player.onGround() && mc.player.getDeltaMovement().horizontalDistanceSqr() < 4e-4 || harm().immortal() || mc.player.isInWater() || mc.player.isInLava() || mc.player.onClimbable() || mc.player.isPassenger()
                || mc.player.getAbilities().flying || mc.player.isFallFlying()) return true;
        Body body = body(ground);
        Body still = body.copy();
        still.tick(keys(asked).only(asked.contains(Key.SNEAK)));
        // In the middle of it already. Out of there is what matters, and that is where the keys lead.
        if (body.grounded && still.hurt > 0) return true;
        double planned = expected + 1e-6;
        Body.Keys chosen = keys(asked);
        Body end = after(body, chosen);
        if (end.hurt <= planned) return true;
        // On a run one turns in the air, and that is not one of the ways looked at there. Braking for fear of the edge is what makes one miss it.
        if (!body.grounded && ran > 0 && !run.isEmpty()) {
            Body next = body.copy();
            next.tick(chosen);
            if (Stride.comesDown(next, chosen.yaw(), run, ran).hurt <= planned) return true;
        }
        feared = end.cause;
        Body.Keys best = chosen;
        double least = end.hurt;
        for (Body.Keys other : new Body.Keys[] { new Body.Keys(chosen.yaw(), chosen.forward(), chosen.left(), false, chosen.sneak(), chosen.sprint()), chosen.walking(), chosen.sneaking(), chosen.only(true), chosen.back() }) {
            double hurt = after(body, other).hurt;
            if (hurt < least) { least = hurt; best = other; }
            if (least <= planned) break;
        }
        PlayerInputOverrides.insteadHold(held(best));
        return false;
    }

    /** Looks at the step being made that way. One that keeps ending badly is not made, and the way goes elsewhere. */
    private void mindTheStep() {
        keepOff();
        if (foresee(now, planned())) { doubts = 0; return; }
        if (++doubts > LONGEST_DOUBT && mc.player.onGround() && route != null) {
            LOGGER.debug("Not going on from {}: it would end in {}", mc.player.blockPosition().toShortString(), feared);
            doubts = 0;
            retry(route.steps().get(Math.min(index, route.steps().size() - 1)));
        }
    }

    /**
     * Whoever runs past a plate or a shrieker and is not quite on their line treads on it, although the line goes past. With such keys it is slower instead, or round to where
     * the line is. Not where the way itself leads over it, for then there is no other.
     */
    private void keepOff() {
        var asked = PlayerInputOverrides.asked();
        if (route == null || index >= route.steps().size() || !mc.player.onGround() || mc.player.isInWater() || asked.contains(Key.JUMP)) return;
        List<Step> steps = route.steps();
        for (int i = Math.max(0, index - 1); i < Math.min(index + 4, steps.size()); i++) if (footing.touchy(steps.get(i).x(), steps.get(i).y(), steps.get(i).z())) return;
        Body from = body(now);
        Body.Keys chosen = keys(asked), best = null;
        if (Stride.touches(footing, from) || past(from, chosen) != null) return;
        Vec3 to = middle(steps.get(index));
        double nearest = Double.MAX_VALUE;
        for (int forward = -1; forward <= 1; forward++) for (int left = -1; left <= 1; left++) {
            Body.Keys other = new Body.Keys(chosen.yaw(), forward, left, false, false, false);
            Body end = past(from, other);
            double off = end == null ? Double.MAX_VALUE : Math.hypot(end.x - to.x, end.z - to.z);
            if (off < nearest) { nearest = off; best = other; }
        }
        // Too fast for all of them. Then as slowly as it goes.
        PlayerInputOverrides.insteadHold(held(best == null ? chosen.only(true) : best));
    }

    /** Where somebody comes to a stop who holds these keys for one more tick, or null when that treads on something. */
    private Body past(Body from, Body.Keys keys) {
        Body body = from.copy();
        body.tick(keys);
        return body.grounded && Stride.touches(footing, body) || !Stride.stopsClear(footing, body, keys.yaw()) ? null : body;
    }

    private static java.util.Set<Key> held(Body.Keys keys) {
        var held = java.util.EnumSet.noneOf(Key.class);
        if (keys.forward() > 0) held.add(Key.FORWARD);
        if (keys.forward() < 0) held.add(Key.BACKWARD);
        if (keys.left() > 0) held.add(Key.LEFT);
        if (keys.left() < 0) held.add(Key.RIGHT);
        if (keys.jump()) held.add(Key.JUMP);
        if (keys.sneak()) held.add(Key.SNEAK);
        if (keys.sprint()) held.add(Key.SPRINT);
        return held;
    }

    /** What the step being made, and the one after it, were expected to hurt when the way was chosen. */
    private double planned() {
        if (route == null) return 0;
        List<Step> steps = route.steps();
        double most = 0;
        for (int i = Math.max(1, index - 1); i <= index + 1 && i < steps.size(); i++) {
            Step from = steps.get(i - 1), to = steps.get(i);
            if (to.move() != Move.DROP && to.move() != Move.DIG_DOWN && to.move() != Move.LEAP) continue;
            int cell = now.at(to.x(), to.y(), to.z());
            most = Math.max(most, harm().fall(from.floorY() - to.floorY() + (to.move() == Move.LEAP ? Harm.HOP : 0), to.rise() > 0 || (cell & Terrain.WATER) != 0 ? cell : now.at(to.x(), to.y() - 1, to.z())));
        }
        // It was worth it with the health there was then.
        return harm().affords(most) ? most : 0;
    }

    /**
     * One tick of getting out of the way of what is about to hit, go off or burn, whether the player is on a journey or not.
     * True when that is what this tick was for, and everything else has to wait.
     */
    boolean reacts() {
        if (mc.player == null || mc.level == null || harm().immortal()) return false;
        if ((mc.player.isInLava() || flies()) && !harm().fireproof()) { hands.stopDigging(); outOfLava(); return true; }
        Vec3 blast = Threats.blast(mc);
        if (blast != null) { hands.stopDigging(); backAway(blast); return true; }
        return mc.player.onGround() && !mc.player.isInWater() && sidestep();
    }

    /** Whether something has been shot at the player lately. That it missed does not make whoever did it harmless. */
    public boolean underFire() { return mc.player != null && Math.abs(mc.player.tickCount - shotAt) < 100; }
    private int shotAt = -1000;

    /** Which way the player is getting out of the way, and for how many more ticks. */
    private float dodgeYaw;
    private int dodge;

    /** A step to whichever side takes the player out of the way of something flying at them. */
    private boolean sidestep() {
        if (dodge > 0) {
            dodge--;
            // Halfway there the thing is sure to miss, as long as one does not go back where one came from.
            Body body = body(now != null ? now : look());
            Body.Keys keys = new Body.Keys(dodgeYaw, 1, 0, false, false, false);
            if (after(body, keys).hurt == 0) { press(dodgeYaw, false); return true; }
            dodge = 0;
        }
        Threats.Shot shot = Threats.shot(mc);
        if (shot != null) shotAt = mc.player.tickCount;
        // Too late, and jumping about would only spoil what one was doing.
        if (shot == null || shot.ticks() < 3) return false;
        double length = Math.hypot(shot.state().vx(), shot.state().vz());
        // From straight above there is no side to it.
        double sx = length < 0.05 ? 1 : -shot.state().vz() / length, sz = length < 0.05 ? 0 : shot.state().vx() / length;
        LiveTerrain ground = now != null ? now : look();
        double side = Math.signum((mc.player.getX() - shot.state().x()) * sx + (mc.player.getZ() - shot.state().z()) * sz);
        for (double way : new double[] { side == 0 ? 1 : side, side == 0 ? -1 : -side }) {
            float yaw = Hands.yaw(sx * way, sz * way);
            Body body = body(ground);
            Body.Keys keys = new Body.Keys(yaw, 1, 0, false, false, false);
            double x = body.x, z = body.z;
            for (int i = 0; i < shot.ticks(); i++) body.tick(keys);
            if (body.hurt > 0 || !body.grounded || body.wet || Math.abs(body.y - mc.player.getY()) > 0.6) continue;
            if (Threats.hits(shot.state(), shot.physics(), x, mc.player.getY(), z, (body.x - x) / shot.ticks(), (body.z - z) / shot.ticks(), mc.player.getBbHeight(), Threats.SIGHT) >= 0) continue;
            dodgeYaw = yaw;
            dodge = shot.ticks();
            press(yaw, false);
            return true;
        }
        return false;
    }

    /** Whether something dangerous has come closer to the way ahead than it was when that was chosen. */
    private boolean closerThanPlanned() {
        if (!preferences.avoidMobs() || ++wary < 5 || !mc.player.onGround()) return false;
        wary = 0;
        LiveTerrain fresh = survey();
        double sum = 0;
        List<Step> steps = route.steps();
        for (int i = index; i < Math.min(index + 14, steps.size()); i++) sum += Math.min(200, fresh.danger(steps.get(i).x(), steps.get(i).y(), steps.get(i).z()));
        boolean closer = sum > nerves + 40;
        // The next look compares with what is known now, or it would turn round for the same zombie for ever.
        nerves = sum;
        if (closer) wary = -10;
        return closer;
    }

    private static Goal water(Terrain look) { return nearest((x, y, z) -> (look.at(x, y, z) & Terrain.WATER) != 0); }

    /** Goes for the water next to the way when on fire. True while standing in it. */
    private boolean burns() {
        if (burnAgain > 0) burnAgain--;
        if (burning && !mc.player.isOnFire()) { burning = false; replan(); return false; }
        if (burning || burnAgain > 0 || gasping || !mc.player.isOnFire() || harm().fireproof() || mc.player.isInWater()) return false;
        burning = true;
        hands.stopDigging();
        replan();
        return false;
    }

    /** No water near enough. It goes out by itself, and what is burning meanwhile gets on with it. */
    private void letBurn() {
        burning = false;
        burnAgain = 200;
        replan();
    }

    /**
     * One tick of getting out of lava: up, and along the shortest way through it to somewhere to stand.
     * It kills in a few seconds, so there is no time for a proper search.
     */
    public void outOfLava() {
        if (mc.player == null || mc.level == null) return;
        LiveTerrain look = look();
        BlockPos start = mc.player.blockPosition(), dry = null;
        if (flies() && fliesOut(look, start)) return;
        // Down again. Asked once more it would take off anew, tick after tick, and stand there on fire for as long as that burns.
        if (!mc.player.isInLava() && (mc.player.onGround() || mc.player.isInWater())) return;
        if (shutsOff(look, start.above(2))) return;
        // Swimming takes two seconds for a block upwards and more than one to the side, and all that time the lava runs after whoever is in it. Up an
        // edge one is out of it in a few ticks. So that comes first, then flying, then an edge of one's own, and swimming only when nothing else is left.
        if (climbsOut(look, start) || fliesOut(look, start) || stepsOut(look, start)) return;
        var queue = new java.util.ArrayDeque<BlockPos>(List.of(start));
        var from = new java.util.HashMap<BlockPos, BlockPos>();
        from.put(start, start);
        while (dry == null && !queue.isEmpty() && from.size() < 1500) {
            BlockPos at = queue.poll();
            boolean swims = (look.at(at.getX(), at.getY(), at.getZ()) & Terrain.LAVA) != 0;
            boolean stands = !swims && RouteSearch.stand(look, at.getX(), at.getY(), at.getZ()) >= 0;
            if (stands && Terrain.open(look.at(at.getX(), at.getY() + 1, at.getZ()))) { dry = at; break; }
            // Out of the lava one gets no higher than just above it. With nothing underneath one comes down, and where only the head is in it one walks.
            boolean falls = !swims && !stands && (look.at(at.getX(), at.getY() - 1, at.getZ()) & Terrain.LAVA) == 0;
            if (falls && start.getY() - at.getY() > 3 || stands && walls(look, at.above())) continue;
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                if (side == net.minecraft.core.Direction.UP && !swims || falls && side != net.minecraft.core.Direction.DOWN) continue;
                BlockPos next = at.relative(side);
                int cell = look.at(next.getX(), next.getY(), next.getZ());
                if ((cell & Terrain.LAVA) == 0 && !Terrain.open(cell) || from.putIfAbsent(next, at) != null) continue;
                queue.add(next);
            }
        }
        if (dry == null) {
            boolean niche = walls(look, start.above(2));
            if (!niche) PlayerInputOverrides.hold(Key.JUMP);
            // No edge low enough to climb. One block in it beside a wall makes a step, and in a niche it shuts out what runs in, at the feet and at the head.
            for (int up = 0; up <= (niche ? 1 : 0); up++) for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL)
                if (hands.place(start.above(up).relative(side)) != Hands.Place.CANNOT_SEE) return;
            return;
        }
        BlockPos next = dry;
        for (BlockPos back = dry; !back.equals(start); back = from.get(back)) if (back.getX() != start.getX() || back.getZ() != start.getZ()) next = back;
        // Up, unless the way out is further down, or so low that one bumps one's head on the way in.
        boolean here = RouteSearch.stand(look, start.getX(), start.getY(), start.getZ()) >= 0, swims = (look.at(start.getX(), start.getY(), start.getZ()) & Terrain.LAVA) != 0;
        if (next.getY() > start.getY() || !here && !(swims && (dry.getY() < start.getY() || walls(look, next.above(2))))) PlayerInputOverrides.hold(Key.JUMP);
        press(Hands.yaw(next.getX() + 0.5 - mc.player.getX(), next.getZ() + 0.5 - mc.player.getZ()), false);
    }

    /** One tick of climbing onto a block beside the player that is dry on top. False when there is none next to them. */
    private boolean climbsOut(LiveTerrain look, BlockPos start) {
        if (!Terrain.open(look.at(start.getX(), start.getY() + 2, start.getZ()))) return false;
        net.minecraft.core.Direction best = null;
        double nearest = 0.35;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos on = start.relative(side).above();
            double gap = 0.2 - side.getStepX() * (mc.player.getX() - start.getX() - 0.5) - side.getStepZ() * (mc.player.getZ() - start.getZ() - 0.5);
            if (gap >= nearest || !walls(look, on.below()) || RouteSearch.stand(look, on.getX(), on.getY(), on.getZ()) < 0 || !Terrain.open(look.at(on.getX(), on.getY() + 1, on.getZ()))) continue;
            nearest = gap;
            best = side;
        }
        if (best == null) return false;
        PlayerInputOverrides.hold(Key.JUMP);
        press(Hands.yaw(best.getStepX(), best.getStepZ()), false);
        return true;
    }

    /** One tick of putting a block beside the player, on the side they are nearest to, for {@link #climbsOut} to go up. */
    private boolean stepsOut(LiveTerrain look, BlockPos start) {
        if (Math.abs(mc.player.tickCount - steppedAt) > 20) stepping = 0;
        if (tools.spareBlocks() == 0 || stepping > LONGEST_CLIMB) return false;
        double east = mc.player.getX() - start.getX() - 0.5, south = mc.player.getZ() - start.getZ() - 0.5;
        var sides = new ArrayList<net.minecraft.core.Direction>();
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) sides.add(side);
        // As near as possible, and not behind them: it takes a second to get as far as a block, and a third of one to turn round.
        sides.sort(java.util.Comparator.comparingDouble(side -> Math.abs(hands.turn(Hands.yaw(side.getStepX(), side.getStepZ()))) / 25 - 25 * (side.getStepX() * east + side.getStepZ() * south)));
        for (net.minecraft.core.Direction side : sides) {
            BlockPos edge = start.relative(side);
            boolean room = !walls(look, edge) && Terrain.open(look.at(edge.getX(), edge.getY() + 1, edge.getZ())) && Terrain.open(look.at(edge.getX(), edge.getY() + 2, edge.getZ()));
            if (!room || mc.player.getBoundingBox().intersects(new AABB(edge))) continue;
            if (hands.placeAtOnce(edge) == Hands.Place.CANNOT_SEE) continue;
            stepping++;
            steppedAt = mc.player.tickCount;
            return true;
        }
        return false;
    }
    private int stepping, steppedAt;
    private static final int LONGEST_CLIMB = 15;

    /** For how many ticks one has been flying out of lava, when that was, the way out, and how long it may take at the most. */
    private int flies, flewAt, rose;
    private List<BlockPos> wayOut = List.of();
    /** The cell of that way one is flying to right now, in a straight line. */
    private BlockPos flownTo;
    private static final int LONGEST_FLIGHT = 400, ALL_ROUND = 6000, SEA = 30_000;

    /** Whether the player is on the way out of lava on borrowed wings. Until their feet are on something they are not to be left alone. */
    public boolean flies() { return flies > 0 && mc.player != null && Math.abs(mc.player.tickCount - flewAt) < 3; }

    /**
     * One tick of flying out of lava, straight through it and up any shaft, to the nearest place to stand: what is left where it cannot be shut off, swum out of or
     * walked away from. Only where Flight may be used. False when it may not, when there is no such place, or once the player stands on it.
     */
    private boolean fliesOut(LiveTerrain look, BlockPos start) {
        if (!flies()) { flies = 0; wayOut = List.of(); flownTo = null; }
        boolean burns = mc.player.isInLava();
        if (company == null || !company.mayFly() || flies >= LONGEST_FLIGHT || flies > 0 && !burns && (mc.player.onGround() || mc.player.isInWater())) { flies = 0; return false; }
        int here = wayOut.indexOf(start);
        // Off the way, which goes round corners a cell at a time, is all right as long as nothing has come between.
        // Where it was to come down there may be lava by now.
        if (!wayOut.isEmpty() && lava(look, wayOut.getLast()) || here < 0 && (flownTo == null || flownTo.getY() != start.getY() || !clearFlight(look, flownTo))) {
            wayOut = airway(look, start, burns);
            here = 0;
        }
        if (wayOut.isEmpty()) { flies = 0; return false; }
        flies++;
        flewAt = mc.player.tickCount;
        BlockPos end = wayOut.getLast();
        if (here == wayOut.size() - 1 && RouteSearch.stand(look, end.getX(), end.getY(), end.getZ()) < 0) {
            // Out of the lava, but above it still, or as far as one could see from where one looked last. From here on one looks for land.
            wayOut = airway(look, start, false);
            if (wayOut.size() < 2) { flies = 0; return false; }
            here = 0;
            end = wayOut.getLast();
        }
        boolean there = here == wayOut.size() - 1;
        if (there) flownTo = end;
        else if (here >= 0) {
            // On the level as far ahead as there is nothing in between: from cell to cell one brakes for each of them, and burns all that time.
            int next = here + 1;
            flownTo = wayOut.get(next);
            int rise = Integer.compare(flownTo.getY(), start.getY());
            while (rise != 0 && next + 1 < wayOut.size() && wayOut.get(next + 1).equals(flownTo.above(rise))) flownTo = wayOut.get(++next);
            while (flownTo.getY() == start.getY() && ++next < wayOut.size() && wayOut.get(next).getY() == start.getY() && clearFlight(look, wayOut.get(next))) flownTo = wayOut.get(next);
        }
        BlockPos next = flownTo;
        // Up and down one stops almost at once, to the side one glides on. So the keys are let go of as soon as what speed there is will do.
        Vec3 motion = mc.player.getDeltaMovement();
        // One press is more than a third of a block, so there is no keeping to a height more exactly than that. Never below it: there is lava.
        double over = mc.player.getY() + motion.y * 1.5 - next.getY();
        // Over firm ground there is nothing to be exact about: down until the feet are on it.
        if (there || over > 0.45) PlayerInputOverrides.hold(Key.SNEAK);
        // Pressed twice in seven ticks, that key ends the flight.
        else if (over < 0.05 && (mc.player.input.keyPresses.jump() || Math.abs(mc.player.tickCount - rose) > 8)) {
            if (!mc.player.input.keyPresses.jump()) rose = mc.player.tickCount;
            PlayerInputOverrides.hold(Key.JUMP);
        }
        // Round a corner of a shaft only once the feet are above its edge.
        BlockPos to = mc.player.getY() >= next.getY() - 0.05 && mc.player.getY() <= next.getY() + 0.7 ? next : start;
        double east = to.getX() + 0.5 - mc.player.getX() - motion.x * 9, south = to.getZ() + 0.5 - mc.player.getZ() - motion.z * 9;
        if (Math.hypot(east, south) > 0.12) press(Hands.yaw(east, south), false);
        company.fly(Math.abs(over) > 1.5 ? 0.1 : 0.05);
        return true;
    }

    /** Whether the player gets to a cell at their own height in a straight line, with nothing in the way and no lava to touch. */
    private boolean clearFlight(LiveTerrain look, BlockPos to) {
        double x = mc.player.getX(), z = mc.player.getZ(), east = to.getX() + 0.5 - x, south = to.getZ() + 0.5 - z;
        int parts = (int) Math.ceil(Math.hypot(east, south) * 2);
        for (int part = 1; part <= parts; part++) {
            double atX = x + east * part / parts, atZ = z + south * part / parts;
            for (int corner = 0; corner < 4; corner++) {
                BlockPos cell = BlockPos.containing(atX + ((corner & 1) == 0 ? -0.35 : 0.35), to.getY(), atZ + ((corner & 2) == 0 ? -0.35 : 0.35));
                if (!flown(look, cell) || ((look.at(cell.getX(), cell.getY(), cell.getZ()) | look.at(cell.getX(), cell.getY() + 1, cell.getZ())) & Terrain.LAVA) != 0) return false;
            }
        }
        return true;
    }

    /** What a cell of lava counts for on the way out of it, against one of air. Out of the top of it one is in five ticks, and to the side it runs along as fast as one flies. */
    private static final int THROUGH_LAVA = 8, CLOSE_OVER_LAVA = 2;

    private static boolean lava(LiveTerrain look, BlockPos at) { return (look.at(at.getX(), at.getY(), at.getZ()) & Terrain.LAVA) != 0; }

    /**
     * Cell by cell to the nearest place to stand, through lava only as far as there is no other way. In the middle of a sea of it there is none for as far as one can look in all
     * directions. Then up into the air first, and from there along the surface, which is flat and so can be looked over much further.
     *
     * @return beginning with where the player is, or empty when there is no way at all
     */
    private static List<BlockPos> airway(LiveTerrain look, BlockPos start, boolean burns) {
        record Reached(BlockPos at, int cost, int turn) { }
        var open = new java.util.PriorityQueue<Reached>(java.util.Comparator.comparingInt(Reached::cost).thenComparingInt(Reached::turn));
        var costs = new HashMap<BlockPos, Integer>(Map.of(start, 0));
        var from = new HashMap<BlockPos, BlockPos>();
        from.put(start, start);
        open.add(new Reached(start, 0, 0));
        BlockPos end = null, near = null, air = null;
        for (int turn = 0, most = Integer.MAX_VALUE; end == null && !open.isEmpty() && from.size() < ALL_ROUND; ) {
            Reached reached = open.poll();
            BlockPos at = reached.at();
            if (reached.cost() > costs.get(at)) continue;
            if (reached.cost() > most) break;
            boolean burning = lava(look, at) || lava(look, at.above());
            if (!burning && RouteSearch.stand(look, at.getX(), at.getY(), at.getZ()) >= 0) {
                // Right beside it one stands in it a moment later. A few steps further, when there is anywhere to go.
                if (net.minecraft.core.Direction.Plane.HORIZONTAL.stream().noneMatch(side -> lava(look, at.relative(side)))) { end = at; break; }
                if (near == null) { near = at; most = reached.cost() + THROUGH_LAVA; }
            }
            // With a block of air under the feet, or every wave of it burns again.
            if (!burning && air == null && !lava(look, at.below())) air = at;
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                BlockPos next = at.relative(side);
                if (!flown(look, next)) continue;
                int cost = reached.cost() + (lava(look, next) || lava(look, next.above()) ? THROUGH_LAVA : lava(look, next.below()) ? CLOSE_OVER_LAVA : 1);
                if (cost >= costs.getOrDefault(next, Integer.MAX_VALUE)) continue;
                costs.put(next, cost);
                from.put(next, at);
                open.add(new Reached(next, cost, ++turn));
            }
        }
        if (end == null) end = near;
        if (end == null && burns && air != null) {
            // Well above it. To the server whoever flies like this is falling faster and faster, and it burns them for all that they would have fallen through.
            for (int up = 0; up < 4; up++) {
                BlockPos higher = air.above();
                if (!flown(look, higher) || ((look.at(higher.getX(), higher.getY(), higher.getZ()) | look.at(higher.getX(), higher.getY() + 1, higher.getZ())) & Terrain.LAVA) != 0) break;
                from.putIfAbsent(higher, air);
                air = higher;
            }
            end = air;
        }
        if (end == null && !burns) {
            from.clear();
            from.put(start, start);
            var queue = new java.util.ArrayDeque<BlockPos>(List.of(start));
            BlockPos furthest = start;
            while (end == null && !queue.isEmpty() && from.size() < SEA) {
                BlockPos at = furthest = queue.poll();
                for (int down = 0; down <= 9 && end == null; down++) {
                    BlockPos below = at.below(down);
                    if (((look.at(below.getX(), below.getY(), below.getZ())) & Terrain.LAVA) != 0 || !flown(look, below)) break;
                    if (down > 0) from.putIfAbsent(below, below.above());
                    if (RouteSearch.stand(look, below.getX(), below.getY(), below.getZ()) >= 0) end = below;
                }
                for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    BlockPos next = at.relative(side);
                    if (flown(look, next) && ((look.at(next.getX(), next.getY(), next.getZ()) | look.at(next.getX(), next.getY() + 1, next.getZ())) & Terrain.LAVA) == 0 && from.putIfAbsent(next, at) == null) queue.add(next);
                }
            }
            // No land as far as one can see. Then as far as that, and look again: to come down here is death.
            if (end == null && !furthest.equals(start)) end = furthest;
        }
        if (end == null) return List.of();
        var way = new java.util.ArrayDeque<BlockPos>(List.of(end));
        while (!way.getFirst().equals(start)) way.addFirst(from.get(way.getFirst()));
        return List.copyOf(way);
    }

    /** Whether somebody who flies fits into a cell, be it air or lava. */
    private static boolean flown(LiveTerrain look, BlockPos at) { return (look.at(at.getX(), at.getY(), at.getZ()) & Terrain.UNKNOWN) == 0 && !walls(look, at) && !walls(look, at.above()); }

    /**
     * What comes down a shaft on one's head stops with a block over it. Swimming up it one would burn for as long as the shaft
     * is high, and what is beside one down here fills up as well. True while that is being done.
     */
    private boolean shutsOff(LiveTerrain look, BlockPos over) {
        boolean shaft = (look.at(over.getX(), over.getY(), over.getZ()) & Terrain.LAVA) != 0 && tools.spareBlocks() > 0;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) shaft = shaft && walls(look, over.relative(side));
        if (!shaft) { shutting = 0; return false; }
        // A second and a half is as long as anybody can afford to try.
        return shutting < 30 && hands.placeAtOnce(over) != Hands.Place.CANNOT_SEE && ++shutting > 0;
    }
    private int shutting;

    /** Whether there is neither lava nor room for the player in a cell. */
    private static boolean walls(LiveTerrain look, BlockPos pos) {
        int cell = look.at(pos.getX(), pos.getY(), pos.getZ());
        return (cell & Terrain.LAVA) == 0 && !Terrain.open(cell);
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
                foresee(look, 0);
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

    /** @param why what to say to whoever is on the way, or null when there is nobody to say it to */
    public void worldChanged(String why) {
        if (active() && why != null) end(State.FAILED, why); else stop();
        BlockTraits.forget();
        passed.forget();
    }

    private final Headway headway = new Headway();
    /** Whether the goal has been looked at from its own side. */
    private boolean asked;
    /** Why there is no use in going on, when a stretch does not get to the goal, or null. Whoever digs and builds can go on for ever. */
    private String hopeless(Route stretch) {
        if (stretch.complete() || gasping || burning) return null;
        Step end = stretch.end();
        if (!asked && !goal.places().isEmpty()) {
            LiveTerrain ground = map();
            int[] place = goal.places().getFirst();
            asked = (ground.at(place[0], place[1], place[2]) & Terrain.UNKNOWN) == 0;
            if (asked && Walled.in(ground, goal, rules(), mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ())) return "there is no way there";
        }
        return headway.goesOn(goal.estimate(end.x(), end.y(), end.z())) ? null : "no way there was to be found";
    }

    private void halt() {
        if (active()) hands.letGo();
        flies = 0;
        wayOut = List.of();
        flownTo = null;
        run = List.of();
        stride = null;
        search = ahead = null;
        route = null;
    }

    private void replan() {
        preferences = wishes.get();
        hands.natural(preferences.natural());
        search = ahead = null;
        aheadTried = false;
        route = null;
        run = List.of();
        stride = null;
        landing = null;
        waited = 0;
        state = State.SEARCHING;
    }

    private void end(State result, String why) {
        halt();
        LOGGER.debug("{} {}: {}", owner, result, times);
        state = result;
        problem = why;
        listener.ended(owner, result, why);
    }

    public void tick() {
        passed.tick(active());
        if (!active()) return;
        if (mc.player == null || mc.level != world || !mc.player.isAlive()) { end(State.FAILED, "the journey was cut short"); return; }
        // At an open chest or in a paused game. The route is still good afterwards.
        if (OpenScreens.stops(mc)) { hands.stopDigging(); return; }
        // Nobody walks with their wings spread or on somebody else's back. The first will be over by itself, and from the second one gets off.
        if (mc.player.isFallFlying() && !mc.player.isInWater() && !mc.player.onGround()) { hands.stopDigging(); return; }
        if (mc.player.isPassenger()) { hands.stopDigging(); PlayerInputOverrides.hold(Key.SNEAK); return; }
        hands.beginTick();
        try {
            now = survey();
            if (reacts()) { reacted = true; return; }
            // Somewhere else now, and for a good reason. The way goes on from here.
            if (reacted) { reacted = false; if (route != null) replan(); }
            if (gasp() || burns()) return;
            if (route == null) { times.thought(); think(); }
            else { follow(); holdOn(); }
            if (active()) mindTheStep();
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
        takePace(canSprint && preferences.sprint());
        RouteSearch.Rules rules = new RouteSearch.Rules(preferences.dig(), spare, preferences.maxDrop(), preferences.leap() && canSprint && preferences.sprint()).with(harm()).carried(afloat(), (int) (mc.player.maxUpStep() * 16)).running(running);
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

    /** The world as it can be seen from here. */
    private LiveTerrain survey() { return new LiveTerrain(mc, tools, keep, preferences.breakBuilt(), true, preferences.avoidMobs(), blamed, null); }
    /** The same, and what was seen on the way here. For planning over, and nothing else. */
    private LiveTerrain map() { return new LiveTerrain(mc, tools, keep, preferences.breakBuilt(), true, preferences.avoidMobs(), blamed, passed); }

    /** A chunk is about to go out of sight. */
    public void leaves(net.minecraft.world.level.chunk.LevelChunk chunk) {
        if (passed.listens() && chunk.getLevel() == mc.level) passed.leaves(chunk.getPos().x(), chunk.getPos().z(), chunk.getSections());
    }

    private void think() {
        // Thinking takes a few ticks, and beginning to swim again a second. So a swimmer goes on meanwhile.
        if (mc.player.isInWater() && mc.player.isSwimming() && !gasping && ++drifted <= LONGEST_DRIFT) {
            PlayerInputOverrides.hold(Key.FORWARD);
            trim(mc.player.getY());
        } else if (mc.player.isInWater()) PlayerInputOverrides.hold(Key.JUMP);
        if (search == null) {
            BlockPos start = footing();
            if (start == null || !surroundingsLoaded()) {
                if (++waited > (start == null ? 200 : MAX_WAIT)) end(State.FAILED, start == null ? "there is nothing here to stand on" : "the world around you has not loaded");
                return;
            }
            LiveTerrain ground = map();
            search = new RouteSearch(ground, gasping ? air(ground) : burning ? water(ground) : goal, rules(), start.getX(), start.getY(), start.getZ(), Math.max(0, RouteSearch.stand(now, start.getX(), start.getY(), start.getZ())), gasping || burning ? null : lessons).feeling(gasping || burning ? Whim.NONE : whim);
            if (mc.player.isUnderWater()) search.airFor(mc.player.getAirSupply() - SPARE_AIR);
        }
        switch (search.advance(STANDING_SLICE)) {
            case RUNNING -> { if (burning && search.expanded() > LOOK_FOR_WATER) letBurn(); }
            case UNREACHABLE -> {
                if (burning) { letBurn(); return; }
                // From down here, with this much air. From the top it may look different.
                if (!gasping && gaspAgain == 0 && mc.player.isUnderWater() && !needsNoAir()) { gasping = true; replan(); return; }
                if (!gasping) { end(State.FAILED, retries == 0 ? "there is no way there" : "every way there turned out to be blocked"); return; }
                // Nothing to breathe anywhere near. Then the goal is as good a direction as any.
                gasping = false;
                gaspAgain = 200;
                replan();
            }
            case FOUND, PARTIAL -> {
                route = search.route();
                search = null;
                drifted = 0;
                if (burning && (!route.complete() || route.cost() > TO_WATER)) { letBurn(); return; }
                String why = hopeless(route);
                if (why != null) { end(State.FAILED, why); return; }
                index = 1;
                farthest = 0;
                stepTicks = 0;
                linedUp = false;
                // Whatever danger this way passes, it was chosen knowing about it.
                nerves = Double.POSITIVE_INFINITY;
                wary = 0;
                state = State.MOVING;
            }
        }
    }

    /** The cell the player is standing in, which near an edge is not the one the feet are over. */
    private BlockPos footing() {
        Vec3 at = mc.player.position();
        BlockPos under = BlockPos.containing(at.x, at.y + 0.01, at.z);
        if (stands(under.getX(), under.getY(), under.getZ())) return under;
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
        // In a fire or a bush full of thorns there is no standing, and all the more reason to get going.
        return best != null ? best : (now.at(under.getX(), under.getY(), under.getZ()) & Terrain.UNSAFE) != 0 ? under : null;
    }

    /** Whether feet can rest here, treading carefully where they have to. */
    private boolean stands(int x, int y, int z) { return RouteSearch.stand(now, x, y, z) >= 0 || Terrain.open(now.at(x, y, z)) && Terrain.searing(now.at(x, y - 1, z)); }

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
            ahead = new RouteSearch(map(), goal, rules(), end.x(), end.y(), end.z(), end.rise(), lessons).feeling(whim);
            ahead.takeTime();
        }
        // Better any way in time than a good one too late.
        if (mc.player.position().distanceTo(middle(end)) < HURRY) ahead.hurry();
        switch (ahead.advance(WALKING_SLICE)) {
            case RUNNING -> { }
            case UNREACHABLE -> { ahead = null; aheadTried = true; }
            case FOUND, PARTIAL -> {
                String why = hopeless(ahead.route());
                if (why != null) { end(State.FAILED, why); return; }
                // What has been walked is dropped, so a journey of any length stays a short list.
                List<Step> left = route.steps().subList(index - 1, route.steps().size());
                route = new Route(left, false, 0).then(ahead.route());
                runFrom -= index - 1;
                index = 1;
                farthest = 0;
                ahead = null;
            }
        }
    }

    // ---------------------------------------------------------------- walking it

    private void follow() {
        if (--mood <= 0) { mood = 30 + chance.nextInt(60); lively = chance.nextDouble() < (whim == Whim.NONE ? LIVELY : LIVELY_ON_ITS_LINE); }
        List<Step> steps = route.steps();
        for (int i = Math.min(index + 4, steps.size() - 1); i >= index; i--) if (isAt(steps.get(i), i > 0 ? steps.get(i - 1) : null)) { reached(i); break; }
        lookAhead();
        if (!active()) return;
        steps = route.steps();
        if (index >= steps.size()) { finish(steps.getLast()); return; }

        // Before anything else: a run over level ground keeps to its line, whoever comes towards it.
        if (closerThanPlanned()) { replan(); return; }
        if (strides()) return;
        // The end of a run is past the last step when what comes after that has not been thought out in time.
        if (index >= steps.size()) { finish(steps.getLast()); return; }
        Step from = steps.get(index - 1), to = steps.get(index);
        if (lost(from, to)) { retry(null); return; }
        // Planned from memory, and not here again yet. Nobody walks into what has not been sent.
        if ((now.at(to.x(), to.y(), to.z()) & Terrain.UNKNOWN) != 0) {
            hands.stopDigging();
            if (++waited > MAX_WAIT) end(State.FAILED, "the world around you has not loaded");
            return;
        }
        waited = 0;
        // Digging is allowed the time it takes; everything else has a few seconds.
        if (++stepTicks > 80 + 4 * Math.min(to.cost(), 2000)) { retry(to); return; }
        if ((now.at(to.x(), to.y(), to.z()) & Terrain.UNSAFE) != 0) { retry(to); return; }
        // Over what burns, crouching all the way: from the step before it to the one after.
        if (onCoals(from) || onCoals(to)) PlayerInputOverrides.hold(Key.SNEAK);
        boolean swum = swum(to) && (to.move() == Move.SWIM || mc.player.isInWater());
        if (!swum) cutsAcross = false;
        if (swum) swim(from, to);
        else switch (to.move()) {
            case START, WALK -> walk(from, to);
            case JUMP -> jump(from, to);
            case DROP -> drop(from, to);
            case SWIM -> { }
            case CLIMB -> climb(to);
            case BRIDGE -> bridge(from, to);
            case LEDGE -> ledge(from, to);
            case PILLAR -> pillar(from, to);
            case DIG_DOWN -> digDown(from, to);
            case LEAP -> leap(from, to);
        }
    }

    private void reached(int i) {
        if (i >= index && index > 0) times.passed(route.steps(), index, i, Math.max(1, stepTicks));
        index = i + 1;
        stepTicks = 0;
        linedUp = false;
        // Getting well past where the last trouble was means it is behind us.
        if (index > farthest + 8) { farthest = index; retries = 0; }
    }

    private boolean onCoals(Step step) { return step.rise() == 0 && Terrain.searing(now.at(step.x(), step.y() - 1, step.z())) && !harm().fireproof(); }

    private void finish(Step end) {
        if (burning) {
            // In the water, and still smoking.
            if (++stepTicks > 20) letBurn();
            return;
        }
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
        int at = blame == null || route == null ? -1 : route.steps().indexOf(blame);
        if (at > 0) blamed.failed(route.steps().get(at - 1), blame);
        if (++retries > MAX_RETRIES) {
            end(State.FAILED, "kept getting stuck near " + mc.player.blockPosition().toShortString());
            return;
        }
        hands.stopDigging();
        replan();
    }

    private boolean isAt(Step step, Step before) {
        Vec3 at = mc.player.position();
        if ((int) Math.floor(at.x) != step.x() || (int) Math.floor(at.z) != step.z()) return false;
        double up = at.y - step.floorY();
        int cell = now.at(step.x(), step.y(), step.z());
        // Jumping in and beginning to swim both take one well below the surface, and on the way all the same. Not so at the top of a shaft.
        boolean on = before != null && (before.y() == step.y() || step.move() == Move.DROP) && (now.at(step.x(), step.y() + 1, step.z()) & Terrain.WATER) == 0;
        if ((cell & Terrain.WATER) != 0) return up > (on ? -1.8 : -0.4) && up < 1 && mc.player.isInWater();
        if ((cell & Terrain.CLIMB) != 0) return up > -0.1 && up < 0.9;
        // Leaning over an edge to build puts the player's middle over the next cell while their feet are not in it yet.
        return mc.player.onGround() && Math.abs(up) < 0.15 && stands(step.x(), step.y(), step.z());
    }

    /** Knocked off, washed away, or fallen past where the route went. */
    private boolean lost(Step from, Step to) {
        Vec3 at = mc.player.position();
        double x0 = from.x() + 0.5, z0 = from.z() + 0.5, dx = to.x() - from.x(), dz = to.z() - from.z(), length = dx * dx + dz * dz;
        double along = length == 0 ? 0 : Math.clamp(((at.x - x0) * dx + (at.z - z0) * dz) / length, 0, 1);
        double off = Math.hypot(at.x - x0 - dx * along, at.z - z0 - dz * along);
        if (off > 2.6 && !(cutsAcross && (mc.player.isInWater() || afloat()))) return true;
        boolean sinks = mc.player.isInWater() && (now.at(to.x(), to.y(), to.z()) & Terrain.WATER) != 0;
        return (mc.player.onGround() || mc.player.isInWater()) && at.y < Math.min(from.floorY(), to.floorY()) - (sinks ? 2.6 : 0.9);
    }

    private void walk(Step from, Step to) {
        if (!clear(to.x(), to.y(), to.z(), to.rise()) || !doors(from, to)) return;
        if (to.rise() == 0 && (now.at(to.x(), to.y(), to.z()) & Terrain.CLIMB) == 0 && !Terrain.floor(now.at(to.x(), to.y() - 1, to.z()))
                && !Terrain.searing(now.at(to.x(), to.y() - 1, to.z()))) { retry(to); return; }
        if (squeezesPast(from, to)) return;
        onward(to);
    }

    /**
     * Past the leaf of an open door. It takes a fifth of the way through, so whoever keeps to the middle has a hundredth of a block to spare and
     * catches on it sooner or later. True while that is what is being done.
     */
    private boolean squeezesPast(Step from, Step to) {
        int leaf = Terrain.SHUT_X | Terrain.SHUT_Z;
        Step door = (now.at(to.x(), to.y(), to.z()) & leaf) != 0 ? to : (now.at(from.x(), from.y(), from.z()) & leaf) != 0 ? from : null;
        boolean alongX = from.z() == to.z();
        if (door == null || !alongX && from.x() != to.x()) return false;
        List<Body.Box> boxes = new ArrayList<>();
        now.space(mc.player).solids(door.x(), door.y(), door.z(), boxes);
        double low = 0, high = 1;
        for (Body.Box box : boxes) {
            double a = alongX ? box.z0() - door.z() : box.x0() - door.x(), b = alongX ? box.z1() - door.z() : box.x1() - door.x();
            if (b < 0.5) low = Math.max(low, b); else if (a > 0.5) high = Math.min(high, a);
        }
        if (low == 0 && high == 1) return false;
        double middle = (low + high) / 2 + (alongX ? door.z() : door.x()), off = (alongX ? mc.player.getZ() : mc.player.getX()) - middle;
        double along = alongX ? mc.player.getX() - door.x() - 0.5 : mc.player.getZ() - door.z() - 0.5;
        // Lined up in front of it first. In it already, there is no going wrong any more.
        if (door == to && Math.abs(off) > 0.08 && Math.abs(along) > 0.75) { approach(alongX ? from.x() + 0.5 : middle, alongX ? middle : from.z() + 0.5, 0.07); return true; }
        double on = 0.4;
        steer(alongX ? to.x() + 0.5 + on * (to.x() - from.x()) : middle, alongX ? middle : to.z() + 0.5 + on * (to.z() - from.z()), false);
        return true;
    }

    /** How far ahead a step up or down is run at, and how much of the way is thought about for it, in blocks. */
    private static final double RUN_UP = 5, STRETCH = 16;
    /** Less than this is not worth a run. */
    private static final double SHORTEST_RUN = 3.5;
    /** Ticks after which a run that has not got past a step is not going to. */
    private static final int LONGEST_STEP = 40;

    /** The run being made, how much of it is done, and with which step of the route it began. */
    private List<Stride.Tick> run = List.of();
    private Stride stride;
    private int ran, runFrom, noRun;

    /** Runs over steps up and down without stopping for each, wherever {@link Stride} finds a way to. Returns whether that is what is being done. */
    private boolean strides() {
        if (noRun > 0) noRun--;
        Vec3 at = mc.player.position();
        if (mc.player.onGround() || mc.player.isInWater()) landing = null;
        if (ran < run.size() && ran > 0) {
            Stride.Tick was = run.get(ran - 1);
            boolean there = Math.abs(at.x - was.x()) + Math.abs(at.z - was.z()) < (mc.player.onGround() ? 0.1 : 0.6) && Math.abs(at.y - was.y()) < 0.1 && mc.player.onGround() == was.grounded();
            // Every landing is a place to think again, and so is every few ticks of running.
            if (!there || was.grounded() && ran > 3) {
                if (!mc.player.onGround()) landing = run.stream().skip(ran).filter(Stride.Tick::grounded).findFirst().orElse(null);
                run = List.of();
            }
        }
        if (stride != null && mc.player.onGround() && runFrom < route.steps().size()) {
            int passed = runFrom + stride.passed(at.x, at.z);
            if (passed >= index && passed < route.steps().size() && Math.abs(route.steps().get(passed).floorY() - at.y) < 1.1) reached(passed);
        }
        if (ran >= run.size()) {
            run = List.of();
            ran = 0;
            stride = null;
            if (landing != null && comesDown(landing)) return true;
            // Where it does not get on by running, it is done one step at a time.
            if (stepTicks > LONGEST_STEP) noRun = 40;
            if (noRun > 0 || !mc.player.onGround() || !preferences.sprint() || mc.player.isInWater() || mc.player.onClimbable() || mc.player.isShiftKeyDown() || mc.player.getFoodData().getFoodLevel() <= 6 || index >= route.steps().size()) return false;
            List<Step> stretch = stretch();
            if (stretch.isEmpty()) return false;
            // From standing still one faces the way first. A run is thought out for a view that comes round at an even pace, and beside a drop a tick or two of difference is a step to the side.
            Step first = stretch.get(1);
            double aheadX = first.x() + 0.5 - at.x, aheadZ = first.z() + 0.5 - at.z;
            if (mc.player.getDeltaMovement().horizontalDistanceSqr() < 0.0036 && Math.abs(hands.turn(Hands.yaw(aheadX, aheadZ))) > 20 && Math.hypot(aheadX, aheadZ) > 0.3 && brink(route.steps().get(index - 1), first)) {
                stepTicks++;
                if (!hands.looking()) hands.look(Hands.yaw(aheadX, aheadZ), downTheRoad(), 5, Gaze.Pace.BRISK);
                return true;
            }
            runFrom = index - 1;
            stride = new Stride(stretch, footing, whim);
            run = stride.length() < SHORTEST_RUN ? List.of() : stride.best(body(now), hands.facing(), hops());
            if (run.isEmpty()) { stride = null; noRun = 4; return false; }
        }
        Stride.Tick next = run.get(ran++);
        stepTicks++;
        face(next.aimX(), next.aimZ(), true);
        for (Key key : held(Stride.keys(body(now), hands.facing(), new double[] { next.aimX(), next.aimZ() }, next.jump(), next.ease()))) PlayerInputOverrides.hold(key);
        return true;
    }

    /** Where the jump was to come down that did not go as it was thought out, for as long as the player is in the air. */
    private Stride.Tick landing;

    /**
     * One tick of steering the rest of such a jump to where it does no harm to come down, as near as possible to where it was meant to. The next step of the way may be behind by
     * now, and to turn back for it in the air is how one comes down on the very thing one was jumping over. False when there is no such place.
     */
    private boolean comesDown(Stride.Tick there) {
        face(there.aimX(), there.aimZ(), true);
        Body from = body(now);
        Body.Keys best = null;
        double nearest = Double.MAX_VALUE;
        for (int forward = -1; forward <= 1; forward++) for (int left = -1; left <= 1; left++) {
            Body.Keys keys = new Body.Keys(hands.facing(), forward, left, false, false, forward > 0 && from.running);
            Body body = from.copy();
            for (int tick = 0; tick < 40 && !body.grounded; tick++) body.tick(keys);
            double off = Math.hypot(body.x - there.x(), body.z - there.z());
            if (off >= nearest || !body.grounded || body.hurt > from.hurt || body.wet || !bears(body)) continue;
            nearest = off;
            best = keys;
        }
        if (best == null) return false;
        stepTicks++;
        for (Key key : held(best)) PlayerInputOverrides.hold(key);
        return true;
    }

    /** Whether somebody may stand there with the whole of their body, and not only with the middle of it. */
    private boolean bears(Body body) {
        int y = (int) Math.floor(body.y + 0.01);
        return !Stride.touches(footing, body) && footing.welcome(body.footX, y, body.footZ) && footing.lands(body.footX, y, body.footZ);
    }

    /** What the ground beside the way is like for somebody who runs. */
    private final Stride.Ground footing = new Stride.Ground() {
        @Override public boolean welcome(int x, int y, int z) { return RouteSearch.stand(now, x, y, z) >= 0 && (now.at(x, y, z) & (Terrain.WATER | Terrain.CLIMB)) == 0 && now.danger(x, y, z) < 2; }
        @Override public boolean lands(int x, int y, int z) { return !now.field(x, y, z); }
        @Override public boolean touchy(int x, int y, int z) { return now.caution(x, y, z) > 0; }
    };

    /** The steps from here on that can be run, or none when there is no step up or down among the next of them. */
    private List<Step> stretch() {
        List<Step> steps = route.steps(), stretch = new ArrayList<>();
        stretch.add(steps.get(index - 1));
        double far = 0;
        boolean uneven = false;
        int i = index;
        for (; i < steps.size() && far < STRETCH; i++) {
            Step from = steps.get(i - 1), to = steps.get(i);
            if (!Stride.runs(from, to) || !bare(from, to)) break;
            far += Math.hypot(to.x() - from.x(), to.z() - from.z());
            if (far <= RUN_UP && Math.abs(to.floorY() - from.floorY()) > 0.1) uneven = true;
            stretch.add(to);
        }
        // On the level there is nothing to think out for whoever goes straight on. Whoever has a line of their own is held to it by this,
        // but not beside a drop: a hop round a bend went over the edge there once in sixty times, and walking on as before never.
        if (!uneven) {
            if (whim == Whim.NONE) return List.of();
            for (int one = 0; one < stretch.size(); one++) if (abyss(stretch.get(one))) {
                int safe = one - 2;
                return safe < 2 ? List.of() : stretch.subList(0, safe);
            }
        }
        // Whatever comes after it is done with care, and nobody does that at full speed.
        for (int spare = i == steps.size() && route.complete() || i < steps.size() && precise(steps.get(i).move()) ? 2 : i < steps.size() && far < STRETCH ? 1 : 0; spare > 0 && stretch.size() > 1; spare--) stretch.removeLast();
        return stretch.size() < 2 ? List.of() : stretch;
    }

    /** Whether a step can be made as it is: nothing in the way, no door, solid ground to come down on. */
    private boolean bare(Step from, Step to) {
        int feet = now.at(to.x(), to.y(), to.z()), odd = Terrain.OBSTACLE | Terrain.UNSAFE | Terrain.SHUT_X | Terrain.SHUT_Z | Terrain.WATER | Terrain.CLIMB;
        if ((feet & odd) != 0 || RouteSearch.stand(now, to.x(), to.y(), to.z()) < 0) return false;
        int top = Math.max(from.y(), to.y()) + 1;
        for (int y = to.y() + 1; y <= top; y++) if (!Terrain.open(now.at(to.x(), y, to.z())) || (now.at(to.x(), y, to.z()) & odd) != 0) return false;
        return to.move() != Move.JUMP || Terrain.open(now.at(from.x(), from.y() + 2, from.z()));
    }

    /** Along the floor, straight for the furthest cell of the route that nothing stands between. */
    private void onward(Step to) {
        List<Step> steps = route.steps();
        Vec3 at = mc.player.position();
        int far = index;
        // The way may go round something. A short cut may not bring the player any closer to it than the way does.
        double worst = now.danger(to.x(), to.y(), to.z());
        while (far + 1 < steps.size() && far - index < LONGEST_SHORTCUT && flat(steps.get(far + 1), to)) {
            Step next = steps.get(far + 1);
            worst = Math.max(worst, now.danger(next.x(), next.y(), next.z()));
            if (!sweep(at, next, worst + 2)) break;
            far++;
        }
        while (index < far && flat(steps.get(index), to) && nearer(steps.get(index + 1), steps.get(index))) reached(index);
        Step aim = steps.get(far);
        boolean last = index >= steps.size() - 1;
        boolean careful = last || precise(steps.get(Math.min(far + 1, steps.size() - 1)).move());
        if (careful && far == index && far + 1 >= steps.size()) { approach(aim.x() + 0.5, aim.z() + 0.5, 0.2); return; }
        boolean run = !careful || at.distanceTo(middle(aim)) > 2.5;
        double x = aim.x() + 0.5, z = aim.z() + 0.5, long_ = Math.hypot(x - at.x, z - at.z);
        // Over open ground nobody keeps to a line, or takes the same one twice.
        if (run && !careful && hands.natural() && long_ > OPEN && !abyss(to)) {
            double more = 1 + long_ / SLOWLY, east = whim.x(x, z) * more, south = whim.z(x, z) * more;
            double most = Math.min(1, Math.max(given, LEAST_GIVEN) + 0.05);
            given = 0;
            for (double share = most; share > LEAST_GIVEN; share -= 0.15) if (sweep(at, aim, x + east * share, z + south * share, worst + 2)) { given = share; break; }
            x += east * given;
            z += south * given;
        } else given = Math.max(0, given - 0.05);
        steer(x, z, run);
        if (run && !PlayerInputOverrides.asked().contains(Key.SNEAK)) hop(x, z, aim);
    }

    /**
     * Jumps along while there is nothing but flat ground ahead, as people do about half of the time they run.
     *
     * @param x where the player is running to, which may be a little beside the step
     */
    private void hop(double x, double z, Step aim) {
        double dx = x - mc.player.getX(), dz = z - mc.player.getZ(), clear = Math.hypot(dx, dz);
        if (!hops() || !preferences.sprint() || !mc.player.onGround() || !mc.player.isSprinting() || clear < RUNWAY) return;
        // On farmland it would leave nothing but dirt. Under a ceiling it is quicker still, and looks like a flea.
        if (aim.rise() != 0 || Math.abs(hands.turn(Hands.yaw(dx, dz))) > 12) return;
        dx /= clear;
        dz /= clear;
        for (int far = 0; far < RUNWAY; far++) if (!Terrain.open(now.at((int) Math.floor(mc.player.getX() + dx * far), aim.y() + 2, (int) Math.floor(mc.player.getZ() + dz * far)))) return;
        if (landsWell(dx, dz)) PlayerInputOverrides.hold(Key.JUMP);
    }

    /**
     * Whoever jumps along keeps the key down for most of the way up and over, and does not tap it. It makes no difference to where one comes down, as long as
     * it is up again by then: held on landing, the game would jump by itself, and not before ten ticks are over.
     */
    private void holdOn() {
        if (mc.player.onGround()) { leapt = PlayerInputOverrides.asked().contains(Key.JUMP); return; }
        if (leapt && mc.player.getDeltaMovement().y > -0.15 && !mc.player.isInWater() && !mc.player.onClimbable() && !mc.player.getAbilities().flying) PlayerInputOverrides.hold(Key.JUMP);
        else leapt = false;
    }
    private boolean leapt;

    /** Whether this is a stretch to hop along. Not for whoever is shot at: there is no stepping aside in the air. */
    private boolean hops() { return preferences.hop() && lively && hopping < running && mc.player.getFoodData().getFoodLevel() >= HUNGRY && !underFire() && !Threats.aimed(mc); }

    /** In the air there is no stopping, so a hop is tried out in thought first: down on the same level, near the line, and unhurt when it has come to rest. */
    private boolean landsWell(double dx, double dz) {
        Body body = body(now);
        double x = body.x, y = body.y, z = body.z;
        Body.Keys run = keys(PlayerInputOverrides.asked());
        body.tick(new Body.Keys(run.yaw(), run.forward(), run.left(), true, false, true));
        for (int i = 0; i < 20 && !body.grounded; i++) body.tick(run);
        if (!body.grounded || Stride.touches(footing, body) || Math.abs(body.y - y) > 0.01 || Math.abs((body.x - x) * dz - (body.z - z) * dx) > 0.35) return false;
        return body.coast(run.only(true), 10).hurt == 0 && Math.abs(body.y - y) < 0.01;
    }

    private boolean flat(Step step, Step like) { return step.move() == Move.WALK && step.y() == like.y() && step.rise() == like.rise(); }

    private boolean nearer(Step one, Step other) {
        Vec3 at = mc.player.position();
        return at.distanceToSqr(middle(one)) <= at.distanceToSqr(middle(other));
    }

    private static boolean precise(Move move) { return move == Move.BRIDGE || move == Move.LEDGE || move == Move.PILLAR || move == Move.DIG_DOWN || move == Move.LEAP; }

    /** Whether the player's whole width can walk a straight line to a cell with ground under it all the way. */
    private boolean sweep(Vec3 at, Step to, double risk) { return sweep(at, to, to.x() + 0.5, to.z() + 0.5, risk); }

    /** The same to any point as high as that cell. */
    private boolean sweep(Vec3 at, Step to, double toX, double toZ, double risk) {
        double dx = toX - at.x, dz = toZ - at.z;
        int points = (int) Math.ceil(Math.hypot(dx, dz) * 4);
        for (int i = 1; i <= points; i++) {
            double x = at.x + dx * i / points, z = at.z + dz * i / points;
            for (int corner = 0; corner < 4; corner++) {
                int cx = (int) Math.floor(x + ((corner & 1) == 0 ? -0.33 : 0.33)), cz = (int) Math.floor(z + ((corner & 2) == 0 ? -0.33 : 0.33));
                int feet = now.at(cx, to.y(), cz), head = now.at(cx, to.y() + 1, cz);
                if ((feet & (Terrain.OBSTACLE | Terrain.UNSAFE | Terrain.SHUT_X | Terrain.SHUT_Z | Terrain.WATER)) != 0 || Terrain.top(feet) != to.rise() || !Terrain.open(head)) return false;
                if (to.rise() == 0 && !Terrain.floor(now.at(cx, to.y() - 1, cz))) return false;
                if (to.rise() > 3 && !Terrain.open(now.at(cx, to.y() + 2, cz))) return false;
                if (now.danger(cx, to.y(), cz) > risk) return false;
            }
        }
        return true;
    }

    private void jump(Step from, Step to) {
        if (!clear(from.x(), from.y() + 2, from.z()) || !clear(to.x(), to.y(), to.z(), to.rise()) || !doors(from, to)) return;
        if (to.rise() == 0 && !Terrain.floor(now.at(to.x(), to.y() - 1, to.z())) && (now.at(to.x(), to.y(), to.z()) & Terrain.CLIMB) == 0) { retry(to); return; }
        double x = to.x() + 0.5, z = to.z() + 0.5;
        if (mc.player.isInWater() && mc.player.isSwimming() && stepTicks < 30) {
            // Right up to the bank and against it: that is what lifts a swimmer out. Jumping before it only loses the speed.
            ply(x, level(from) + 0.2, z);
            return;
        }
        if (mc.player.isInWater() || mc.player.onClimbable()) {
            steer(x, z, false);
            PlayerInputOverrides.hold(Key.JUMP);
            return;
        }
        Step after = after();
        // Straight on and up again: whoever comes down a little far is that much nearer to the next one.
        boolean goesOn = after != to && !precise(after.move()) && after.move() != Move.DROP && after.x() - to.x() == to.x() - from.x() && after.z() - to.z() == to.z() - from.z();
        if (!mc.player.onGround()) {
            // Forward until the feet are over the edge, and only then mind where they come down.
            if (mc.player.getY() < to.floorY() || goesOn) steer(x, z, goesOn);
            else glide(x, z, to.floorY());
            return;
        }
        boolean straight = from.x() == to.x() || from.z() == to.z();
        double across = from.x() == to.x() ? mc.player.getX() - x : mc.player.getZ() - z;
        if (straight && Math.abs(across) > 0.25 && !mc.player.horizontalCollision && tight(from, to, across)) { approach(from.x() + 0.5, from.z() + 0.5, 0.2); return; }
        // Keys go by eighths of a turn, and half of one to the side is enough to miss. Beside a drop one faces the step first.
        float way = Hands.yaw(x - mc.player.getX(), z - mc.player.getZ());
        if (Math.abs(hands.turn(way)) > 20 && brink(from, to)) { if (!hands.looking()) hands.look(way, 12, 5, Gaze.Pace.BRISK); PlayerInputOverrides.hold(Key.SNEAK); return; }
        steer(x, z, true);
        // Nobody jumps up stairs. Whatever can be walked up is walked up.
        if (walksUp(to)) return;
        double left = Math.max(Math.abs(mc.player.getX() - x), Math.abs(mc.player.getZ() - z));
        if (left < 1.45 && to.floorY() - mc.player.getY() > 0.55) PlayerInputOverrides.hold(Key.JUMP);
    }

    /** Whether one could fall and be hurt within two blocks of a step, which is as far as a line of one's own and a jump that goes wrong take one. */
    private boolean abyss(Step step) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int x = step.x() + dx, z = step.z() + dz, down = 0;
            while (down <= 4 && Terrain.open(now.at(x, step.y() - down, z)) && (now.at(x, step.y() - down, z) & Terrain.WATER) == 0) down++;
            if (down > 4 || (now.at(x, step.y() - down, z) & Terrain.LAVA) != 0) return true;
        }
        return false;
    }

    /** Whether there is a drop on any side of a step but the one that is gone to. */
    private boolean brink(Step from, Step to) {
        for (int[] side : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int x = from.x() + side[0], z = from.z() + side[1];
            if (x == to.x() && z == to.z() || !Terrain.open(now.at(x, from.y(), z)) || !Terrain.open(now.at(x, from.y() + 1, z))) continue;
            if (Terrain.open(now.at(x, from.y() - 1, z)) && Terrain.open(now.at(x, from.y() - 2, z))) return true;
        }
        return false;
    }

    /** Whether there is something beside this step that shoulders this far off its middle would catch on. */
    private boolean tight(Step from, Step to, double across) {
        if (Math.abs(across) > 0.45) return true;
        int side = across > 0 ? 1 : -1, dx = from.x() == to.x() ? side : 0, dz = from.x() == to.x() ? 0 : side;
        return !Terrain.open(now.at(to.x() + dx, to.y(), to.z() + dz)) || !Terrain.open(now.at(to.x() + dx, to.y() + 1, to.z() + dz)) || !Terrain.open(now.at(from.x() + dx, from.y() + 2, from.z() + dz));
    }

    /** Whether going straight at a step gets the player up it without a jump, as stairs, slabs and snow do. */
    private boolean walksUp(Step to) {
        double x = to.x() + 0.5, z = to.z() + 0.5;
        if (Math.hypot(x - mc.player.getX(), z - mc.player.getZ()) > 1.8) return false;
        Body body = body(now);
        for (int i = 0; i < 14; i++) {
            body.tick(new Body.Keys(Hands.yaw(x - body.x, z - body.z), 1, 0, false, false, mc.player.isSprinting()));
            if (body.y >= to.floorY() - 0.01 && body.grounded) return true;
            if (body.bumped && body.speed() < 0.02) return false;
        }
        return false;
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
        // Jesus sees to it that one stays on top, and has to let go for whoever is under water on purpose.
        boolean carried = afloat() && !mc.player.isUnderWater();
        if (afloat() && !carried) company.dive();
        if (!clear(to.x(), to.y(), to.z(), to.rise()) || !doors(from, to) || !carried && flatOut(from, to)) return;
        double y = mc.player.getY();
        boolean along = to.x() != from.x() || to.z() != from.z(), under = (now.at(to.x(), to.y() + 1, to.z()) & Terrain.WATER) != 0;
        if (carried && !under) {
            Step aim = farthestSwum(to, LEAST_ROOM);
            cutsAcross = aim != null;
            if (aim == null) aim = to;
            if (aim != to || !shoulders(from, to)) steer(aim.x() + 0.5, aim.z() + 0.5, preferences.sprint());
            return;
        }
        if (carried) company.dive();
        if (!along) approach(to.x() + 0.5, to.z() + 0.5, 0.2);
        else if (!shoulders(from, to)) steer(to.x() + 0.5, to.z() + 0.5, false);
        if (!mc.player.isInWater()) return;
        if (!under || y < to.y() + 0.1) PlayerInputOverrides.hold(Key.JUMP);
        // Sneaking slows down whoever swims, and against running water that is backwards. Sinking does it too.
        // Nor with something underfoot still: the edge of a shelf holds back whoever ducks on it.
        else if (y > to.y() + 0.6 && push() == Vec3.ZERO && !mc.player.onGround()) PlayerInputOverrides.hold(Key.SNEAK);
    }

    /**
     * Swims the way people in a hurry do: lying in the water, twice as fast as treading it. The game lets one begin only with
     * the eyes under water, so that takes some depth and somewhere to go; but it goes on in any water, however shallow, and with
     * the eyes out of it. That is where it swims, so there is never a stop for air. False when it is not the thing to do here.
     */
    private boolean flatOut(Step from, Step to) {
        if (!preferences.sprint() || !mc.player.isInWater() || mc.player.getFoodData().getFoodLevel() <= 6) return false;
        boolean swims = mc.player.isSwimming();
        if (!swims && !mc.player.isUnderWater() && (!deep() || !farToSwim() || mc.player.getAirSupply() < AIR_TO_BEGIN)) return false;
        Step aim = farthestSwum(to, ROOM);
        if (aim == null) aim = farthestSwum(to, LEAST_ROOM);
        cutsAcross = aim != null;
        // Straight up or down there is nothing to lie down for.
        if (aim == null && to.x() == from.x() && to.z() == from.z()) return false;
        offBanks = true;
        if (aim != null) ply(aim.x() + 0.5, level(aim), aim.z() + 0.5);
        else if (!shoulders(from, to)) ply(to.x() + 0.5, level(to), to.z() + 0.5);
        else if (swims) trim(level(to));
        offBanks = false;
        return true;
    }

    /** Whether the water here is deep enough to get the eyes under it, wherever in it the feet are just now. */
    private boolean deep() {
        BlockPos at = mc.player.blockPosition();
        int y = at.getY();
        while ((now.at(at.getX(), y + 1, at.getZ()) & Terrain.WATER) != 0) y++;
        return (now.at(at.getX(), y, at.getZ()) & now.at(at.getX(), y - 1, at.getZ()) & Terrain.WATER) != 0;
    }

    /** A step that is swum: into the next cell of water, or down into a lower one. */
    private boolean swum(Step step) { return step.move() == Move.SWIM || step.move() == Move.DROP && (now.at(step.x(), step.y(), step.z()) & Terrain.WATER) != 0; }

    private boolean farToSwim() {
        List<Step> steps = route.steps();
        for (int i = index; i < index + WORTH_SWIMMING; i++) if (i >= steps.size() || !swum(steps.get(i))) return false;
        return true;
    }

    /** Where the feet belong when swimming in the cell of a step: with the eyes out of the water if there is air above it. */
    private double level(Step step) {
        if ((now.at(step.x(), step.y() + 1, step.z()) & Terrain.WATER) != 0) return step.y() + 0.25;
        BlockPos pos = new BlockPos(step.x(), step.y(), step.z());
        return step.y() + Math.max(0, mc.level.getFluidState(pos).getHeight(mc.level, pos) - EYES_OUT);
    }

    /** The furthest step of the route that can be swum to in a straight line. The ones on the way are done with as they are passed. Null when there is none. */
    private Step farthestSwum(Step to, double room) {
        List<Step> steps = route.steps();
        Vec3 at = mc.player.position();
        double worst = now.danger(to.x(), to.y(), to.z());
        int wet = index;
        while (wet < steps.size() && wet - index <= FAR_AHEAD[0] && swum(steps.get(wet))) {
            Step next = steps.get(wet);
            // No going down any sooner than it has to. There is no air there.
            if (next.y() < to.y() && wet - index > 3) break;
            worst = Math.max(worst, now.danger(next.x(), next.y(), next.z()));
            wet++;
        }
        int far = -1;
        for (int ahead : FAR_AHEAD) if (far < 0 && index + ahead < wet && waterway(at, steps.get(index + ahead), room, worst + 2)) far = index + ahead;
        for (int i = Math.min(wet - 1, index + LONGEST_SHORTCUT); far < 0 && i >= index; i--) if (waterway(at, steps.get(i), room, worst + 2)) far = i;
        if (far < 0) return null;
        while (index < far && nearer(steps.get(index + 1), steps.get(index))) reached(index);
        return steps.get(far);
    }

    private boolean waterway(Vec3 at, Step to, double room, double risk) { return waterway(at, to.x() + 0.5, level(to), to.z() + 0.5, room, risk); }

    /** Whether somebody lying in the water can go straight to a point, and is in water all the way. */
    private boolean waterway(Vec3 at, double x, double y, double z, double room, double risk) {
        double dx = x - at.x, dy = y - at.y, dz = z - at.z, flat = Math.hypot(dx, dz);
        // Nobody gets up or down any steeper than this while getting on.
        if (Math.abs(dy) > flat * 0.6 + 0.1) return false;
        int points = (int) Math.ceil(flat * 4);
        for (int i = 1; i <= points; i++) {
            double px = at.x + dx * i / points, py = at.y + dy * i / points, pz = at.z + dz * i / points;
            int low = (int) Math.floor(py + 0.02), high = (int) Math.floor(py + 0.6);
            // Whoever is close to a bank already gets away from it first.
            double side = Math.min(room, LEAST_ROOM + 0.1 * flat * i / points);
            for (int corner = 0; corner < 4; corner++) {
                int cx = (int) Math.floor(px + ((corner & 1) == 0 ? -side : side)), cz = (int) Math.floor(pz + ((corner & 2) == 0 ? -side : side));
                if ((now.at(cx, low, cz) & Terrain.WATER) == 0 || now.danger(cx, low, cz) > risk) return false;
                for (int cy = low; cy <= high; cy++) {
                    int cell = now.at(cx, cy, cz);
                    if (!Terrain.open(cell) || (cell & (Terrain.SHUT_X | Terrain.SHUT_Z)) != 0) return false;
                }
            }
        }
        return true;
    }

    /** Swims towards a point, flat out: up or down first when there is room for it, and otherwise along the straight line. */
    private void ply(double x, double y, double z) {
        Vec3 at = mc.player.position(), motion = mc.player.getDeltaMovement();
        double dx = x - at.x, dz = z - at.z, flat = Math.hypot(dx, dz);
        if (flat < 1e-3) return;
        double height = y, soon = Math.max(2.5, Math.abs(y - at.y) * 1.8);
        if (flat > soon && Math.abs(y - at.y) > 0.3 && !waterway(at, at.x + dx * soon / flat, y, at.z + dz * soon / flat, LEAST_ROOM, Double.MAX_VALUE)) height = at.y + (y - at.y) * 1.5 / flat;
        // Water lets go of a swimmer slowly. What speed there is to the side is turned against, or every corner ends at the far bank.
        double aside = Math.clamp((motion.x * dz - motion.z * dx) / flat * 6, -0.7, 0.7);
        float yaw = push() == Vec3.ZERO ? Hands.yaw(dx - aside * dz, dz + aside * dx) : heading(dx, dz);
        hands.look(yaw, (float) Math.clamp(-Math.toDegrees(Math.atan2(height - at.y, 1.5)), -40, 40), 4, Math.abs(hands.turn(yaw)) > 40 ? Gaze.Pace.BRISK : Gaze.Pace.CALM);
        if (!mc.player.isSwimming()) {
            // Down until the eyes are under and it has begun. On the edge of a shelf under the water it is off it first: whoever ducks there is held back, as on any edge, and stands still.
            press(yaw, true);
            if (!mc.player.onGround()) PlayerInputOverrides.hold(Key.SNEAK);
            return;
        }
        kick(offBanks ? awayFromBanks(yaw) : yaw);
        trim(height);
    }
    private boolean offBanks;

    /**
     * The same way, but for a bank the swimmer is about to touch. To help whoever wants to get out there the game lifts them up against it, and out of the water that is the end of the
     * swimming: to begin again costs 14 ticks. It took no more than brushing the far side of a corner.
     */
    private float awayFromBanks(float yaw) {
        Vec3 at = mc.player.position(), motion = mc.player.getDeltaMovement();
        double east = -Math.sin(Math.toRadians(yaw)), south = Math.cos(Math.toRadians(yaw));
        int y = Mth.floor(at.y + 0.01), x = Mth.floor(at.x), z = Mth.floor(at.z);
        int beyond = Mth.floor(at.x + Math.signum(motion.x) * 0.3 + motion.x * SOON), past = Mth.floor(at.z + Math.signum(motion.z) * 0.3 + motion.z * SOON);
        if (beyond != x && !Terrain.open(now.at(beyond, y, z))) east -= Math.signum(motion.x) * 0.8;
        if (past != z && !Terrain.open(now.at(x, y, past))) south -= Math.signum(motion.z) * 0.8;
        return Math.hypot(east, south) < 0.1 ? yaw : Hands.yaw(east, south);
    }
    /** In so many ticks a swimmer gets rid of what speed there is to the side. */
    private static final int SOON = 4;

    /** Presses the keys for a direction. Without the one for forward, a swimmer stops swimming, unless the one for sneaking is down. */
    private void kick(float yaw) {
        float turn = Mth.wrapDegrees(yaw - hands.facing());
        PlayerInputOverrides.hold(Math.abs(turn) < 112 ? Key.FORWARD : Key.SNEAK);
        PlayerInputOverrides.hold(Key.SPRINT);
        if (Math.abs(turn) > 22 && Math.abs(turn) < 158) PlayerInputOverrides.hold(turn > 0 ? Key.RIGHT : Key.LEFT);
    }

    /** Keeps a swimmer's feet at a height. What speed there is up or down carries on for four times as far as it goes in a tick. */
    private void trim(double height) {
        double off = height - mc.player.getY() - 4 * mc.player.getDeltaMovement().y;
        if (off > 0.05) PlayerInputOverrides.hold(Key.JUMP);
        else if (off < -0.25) PlayerInputOverrides.hold(Key.SNEAK);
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

    /** Leans over the edge as for a bridge, only that the block goes against the wall further down. */
    private void ledge(Step from, Step to) {
        if (!mc.player.onGround()) { glide(to.x() + 0.5, to.z() + 0.5, to.floorY()); return; }
        // The ledge before this one may be in the way of the head.
        for (int y = from.y() + 1; y >= to.y(); y--) if (!clear(to.x(), y, to.z())) return;
        BlockPos floor = new BlockPos(to.x(), to.y() - 1, to.z());
        if (Terrain.floor(now.at(floor.getX(), floor.getY(), floor.getZ()))) { steer(to.x() + 0.5, to.z() + 0.5, false); return; }
        PlayerInputOverrides.hold(Key.SNEAK);
        if (tools.spareBlocks() == 0) { retry(null); return; }
        if (hands.place(floor) == Hands.Place.CANNOT_SEE) creep(from.x() + 0.5 + (to.x() - from.x()) * 0.76, from.z() + 0.5 + (to.z() - from.z()) * 0.76);
    }

    private void pillar(Step from, Step to) {
        if (!clear(from.x(), from.y() + 2, from.z())) return;
        if (tools.spareBlocks() == 0) { retry(null); return; }
        if (mc.player.onGround() && !approach(from.x() + 0.5, from.z() + 0.5, 0.18)) return;
        boolean ready = tools.readyToBuild();
        hands.look(mc.player.getYRot(), 90, 4, Gaze.Pace.BRISK);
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
        double gone = (mc.player.getX() - from.x() - 0.5) * dx + (mc.player.getZ() - from.z() - 0.5) * dz;
        // Slowing down before the edge is behind one ends up back on it.
        if (!mc.player.onGround()) { if (gone > CLEAR) glide(x, z, to.floorY()); else press(Hands.yaw(dx, dz), far > 2 || to.y() > from.y()); return; }
        double along = (mc.player.getX() - from.x() - 0.5) * dx + (mc.player.getZ() - from.z() - 0.5) * dz;
        double across = Math.abs((mc.player.getX() - from.x() - 0.5) * dz) + Math.abs((mc.player.getZ() - from.z() - 0.5) * dx);
        if (!linedUp) {
            // Back to the near edge for a run at the long ones, and facing the right way for all of them.
            boolean wall = !Terrain.open(now.at(from.x() - dx, from.y(), from.z() - dz)) || !Terrain.open(now.at(from.x() - dx, from.y() + 1, from.z() - dz));
            double back = runUp(far, to.y() > from.y(), wall);
            boolean there = approach(from.x() + 0.5 - dx * back, from.z() + 0.5 - dz * back, 0.14);
            float turn = hands.turn(Hands.yaw(dx, dz));
            hands.look(Hands.yaw(dx, dz), 12, 2, Gaze.Pace.BRISK);
            linedUp = there && Math.abs(turn) < 3;
            if (!linedUp) return;
        }
        if (across > 0.3) { linedUp = false; return; }
        hands.look(Hands.yaw(dx, dz), 12, 2, Gaze.Pace.BRISK);
        // A step up at the end leaves less time in the air, and takes the speed of a run.
        press(Hands.yaw(dx, dz), far > 2 || to.y() > from.y());
        if (along > takeOff(far)) PlayerInputOverrides.hold(Key.JUMP);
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
        // To stay up. Where one can stand with the head out it only got in the way: nobody digs at more than a fifth of the speed with no ground under the feet.
        if (mc.player.isInWater() && deep()) PlayerInputOverrides.hold(Key.JUMP);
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
        float yaw = face(x, z, sprint);
        // Nobody sets off backwards. Turn round first, and then go.
        if (hands.natural() && Math.abs(Mth.wrapDegrees(yaw - hands.facing())) > 100 && mc.player.onGround() && !mc.player.isInWater()) return;
        press(yaw, sprint);
    }

    /** Turns the view to where one is going. Returns which way that is. */
    private float face(double x, double z, boolean sprint) {
        double dx = x - mc.player.getX(), dz = z - mc.player.getZ();
        float yaw = heading(dx, dz);
        if (!hands.looking()) {
            // Out in the open the view is put right now and then. Where every step counts it stays on it.
            boolean open = sprint && Math.hypot(dx, dz) > 2;
            hands.look(yaw, downTheRoad(), hands.natural() ? open ? 5 : 2.5F : 0, Math.abs(hands.turn(yaw)) > 60 ? Gaze.Pace.BRISK : Gaze.Pace.CALM);
        }
        return yaw;
    }

    /** How far down to look on the way: at the ground five or six blocks on, uphill or down. */
    private float downTheRoad() {
        if (route == null || !hands.natural()) return 12;
        List<Step> steps = route.steps();
        Vec3 at = mc.player.position();
        Step there = steps.get(Math.min(index, steps.size() - 1));
        for (int i = index; i < steps.size() && i < index + 8; i++) {
            there = steps.get(i);
            if (Math.hypot(there.x() + 0.5 - at.x, there.z() + 0.5 - at.z) > 5.5) break;
        }
        double far = Math.max(3.5, Math.hypot(there.x() + 0.5 - at.x, there.z() + 0.5 - at.z));
        return (float) Math.clamp(Math.toDegrees(Math.atan2(mc.player.getEyeY() - there.floorY(), far)), -20, 38);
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
        int way = push(far, (motion.x * dx + motion.z * dz) / far, mc.player.getY() - floor, motion.y);
        float yaw = Hands.yaw(dx, dz);
        if (way > 0) press(yaw, mc.player.isSprinting());
        else if (way < 0) press(yaw + 180, false);
    }

    /**
     * Whether to push on in the air to come down on a point, 1, or to pull back, -1.
     *
     * @param far     how far off it still is
     * @param towards the speed there is towards it
     * @param above   how far below the feet it is
     * @param rising  the speed upwards
     */
    static int push(double far, double towards, double above, double rising) {
        int left = 0;
        for (double y = above, speed = rising; left < 60 && (y > 0 || speed > 0); left++) { y += speed; speed = (speed - 0.08) * 0.98; }
        double carry = towards * (1 - Math.pow(0.91, left)) / 0.09;
        return carry < far - 0.1 ? 1 : carry > far + 0.15 ? -1 : 0;
    }

    /** Where to start a leap from, seen from the middle of the block, and from where on to jump. */
    static double runUp(int far, boolean up, boolean wall) { return far == 2 && !up ? 0 : wall ? 0.1 : 0.35; }
    /** How far from the middle of a block its edge is no longer under the feet. */
    static final double CLEAR = 0.82;
    static double takeOff(int far) { return far == 2 ? 0.45 : 0.55; }

    /**
     * Holds whichever movement keys go closest to a direction, given where the view is pointing now.
     * Walking does not wait for the view that way, and still works while something else has it.
     */
    private void press(float yaw, boolean sprint) {
        int eighth = Math.floorMod(Math.round(Mth.wrapDegrees(yaw - hands.facing()) / 45), 8);
        if (eighth == 0 || eighth == 1 || eighth == 7) PlayerInputOverrides.hold(Key.FORWARD);
        if (eighth >= 1 && eighth <= 3) PlayerInputOverrides.hold(Key.RIGHT);
        if (eighth >= 3 && eighth <= 5) PlayerInputOverrides.hold(Key.BACKWARD);
        if (eighth >= 5) PlayerInputOverrides.hold(Key.LEFT);
        if (sprint && (eighth == 0 || eighth == 1 || eighth == 7) && preferences.sprint()) PlayerInputOverrides.hold(Key.SPRINT);
    }
}
