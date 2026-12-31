package me.mrhakan.agalarhack.services;

import java.util.Comparator;
import java.util.stream.StreamSupport;
import me.mrhakan.agalarhack.services.nav.Goal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps the player alive while AutoGrind works: fights off what comes close, steps back from a creeper
 * about to blow, and once badly hurt gets away and waits until it has healed.
 *
 * <p>It only ever answers a danger that is there. It does not go looking for a fight, and leaves alone
 * whatever is not hostile until it is.
 */
final class GrindGuard {
    /** Close enough to hit, close enough to be a danger, and how near an archer is worth charging. */
    static final double REACH = 3.0, CLOSE = 4.5, ARCHER = 12;
    /** From how far off to get ready for something that is stronger, and how many blocks to stand above it. */
    private static final double SEEN = 14;
    private static final int UP = 3;
    /** Below this many health points it stops working, and it goes back to work above the other. */
    static final float HURT = 7, HEALED = 15;
    private static final double SAFE = 16;
    /** A minute and a half. Healing from hurt with a full stomach takes well under a minute. */
    private static final int LONGEST_REST = 1800;
    /** After a rest that came to nothing, for how long not to try another, and how long nothing has to heal with a full stomach to know that nothing will. */
    private static final int NO_REST = 1200, HEALS_BY = 400;
    /**
     * Ticks to wait for something that does not come any nearer, and how long it is left alone after that.
     * Next to something stronger there is no going back to work until it has been tried from above once more.
     */
    private static final int STANDOFF = 100, STANDOFF_STRONGER = 1000, LET_BE = 600;

    private final GrindExecutor g;
    private boolean fighting, resting;
    private int rested, hurtAgo = 1000;
    /** Until when not to rest, for how long nothing has healed that should have, and whether that is how it is in this world. */
    private int noRest, unhealed;
    private boolean neverHeals;
    /** On the way out of sight of a monster, and until when there is no such way. */
    private boolean fleeing;
    private int cornered;
    private float lastHealth = 20;
    private int sinceLava = 1000;
    private String doing;
    /** Where the column stands that is climbed to be out of reach, and for how many ticks not to try that again. */
    private BlockPos perch;
    private int climbs, climbing, onTheGround, upThere, calm;
    private int clock, standoff;
    /** For how long it has been getting out of the water, 0 when it is not, how long it swam at an open furnace, and until when to put up with the water. */
    private int ashore, afloat, noShore;
    /** At the surface one bobs out of the water and back in. It is over only with something underfoot. */
    private boolean swimming;
    private static final int LONGEST_SWIM = 600, AFLOAT = 20, NO_SHORE = 1200;
    /** What sees one and cannot get here, by its id, and until when it is no concern. */
    private final java.util.Map<Integer, Integer> letBe = new java.util.HashMap<>();

    GrindGuard(GrindExecutor g) { this.g = g; }

    /** What it is doing instead of the work, or null while there is no need. */
    String doing() { return doing; }

    void reset() {
        if (fighting || resting) g.travel.cancelMovement();
        fighting = resting = false;
        rested = climbs = onTheGround = standoff = ashore = afloat = noShore = noRest = unhealed = cornered = 0;
        swimming = neverHeals = fleeing = false;
        letBe.clear();
        perch = null;
        hurtAgo = sinceLava = 1000;
        doing = null;
    }

    /** @return true when this tick was spent on staying alive and the work has to wait */
    boolean tick() { return tick(false); }

    /** @param reflexes whether to do only what leaves no time to ask whose controls these are: getting out of lava, and away from a creeper about to blow */
    boolean tick(boolean reflexes) {
        var player = g.client.player;
        float health = player.getHealth();
        hurtAgo = health < lastHealth - 0.01f ? 0 : Math.min(1000, hurtAgo + 1);
        if (health > lastHealth + 0.01f) { neverHeals = false; unhealed = 0; }
        lastHealth = health;
        if (onTheGround > 0) onTheGround--;
        clock++;
        swimming = player.isInWater() && (!player.onGround() || player.isUnderWater()) || swimming && !player.onGround() && !player.onClimbable();
        letBe.values().removeIf(until -> until <= clock);
        // Before anything else. It leaves a few seconds, whatever one wears.
        // At its surface one bobs up out of it and down again. Out is on the ground.
        sinceLava = player.isInLava() ? 0 : player.onGround() || player.isInWater() ? 1000 : sinceLava + 1;
        if (sinceLava < 30 || g.navigator.flies()) {
            begin("getting out of the lava");
            g.travel.cancelMovement();
            g.navigator.outOfLava();
            return true;
        }
        // A chest the player opened is theirs, and they are looking at it.
        boolean container = OpenScreens.containerOpen(g.client);
        if (container && !g.stations.ownsMenu()) return false;

        LivingEntity threat = threat();
        // While something is being cooked it is not eaten one piece at a time out of the furnace: that is taken for getting lost on the way.
        if (!reflexes && health <= HURT && !resting && clock >= noRest && g.foraging == null && heals()) { resting = true; rested = unhealed = 0; }
        if (threat instanceof Creeper creeper && creeper.getSwellDir() > 0 && player.distanceTo(creeper) < 4) {
            begin("stepping back from a creeper");
            g.navigator.backAway(creeper.position());
            return true;
        }
        if (reflexes) return false;
        if (threat != null && (player.distanceTo(threat) <= CLOSE || !resting || perch != null || stronger(threat))) { fight(threat); return true; }
        // Not down again the moment nothing is in sight. What was after one is around some corner.
        if (perch != null && ++calm < 80) { doing = "keeping watch from above"; if (health < HEALED) g.eat(20); return true; }
        if (fighting) { fighting = false; perch = null; climbs = standoff = 0; g.travel.cancelMovement(); g.rotations.release(GrindExecutor.OWNER); g.inventory.release(GrindExecutor.OWNER); }
        if (resting) return rest(health);
        // Nobody swims with a furnace open. One sinks, and stays down there until the last of it is smelted.
        afloat = container && swimming ? afloat + 1 : 0;
        if (afloat > 0 && player.isInWater()) PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP);
        if (afloat > AFLOAT) ashoreFirst();
        if (player.isUnderWater() && player.getAirSupply() < 120 && !g.navigator.active() && !g.harvester.active()) ashoreFirst();
        if (ashore > 0 && getsAshore()) return true;
        doing = null;
        return false;
    }

    /** Whether the player swims, rather than stands in water up to the knees, and there may be a shore to get to first. */
    boolean swims() { return g.autoTravel && clock >= noShore && swimming; }

    /** Has the player on dry ground before anything is done that takes standing still. True while they have yet to get there. */
    boolean ashoreFirst() {
        if (!swims()) return false;
        if (ashore == 0) {
            g.travel.cancelAutomation();
            g.stations.closeOwnedStationMenu();
            ashore = 1;
        }
        return true;
    }

    private boolean getsAshore() {
        var player = g.client.player;
        boolean there = !player.isInWater() && player.onGround();
        boolean none = ashore > 1 && !g.navigator.active() && g.navigator.state() == me.mrhakan.agalarhack.services.nav.Navigator.State.FAILED || ++ashore > LONGEST_SWIM;
        if (there || none) {
            // Out at sea. Then it has to be done afloat, and is tried again after a while.
            if (!there) noShore = clock + NO_SHORE;
            ashore = 0;
            g.navigator.cancel(GrindExecutor.OWNER);
            return false;
        }
        doing = "getting out of the water";
        if (player.isInWater()) PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP);
        if (!g.navigator.active()) g.navigator.ashore(GrindExecutor.OWNER);
        return true;
    }

    private void begin(String what) {
        if (!fighting) {
            g.travel.cancelAutomation();
            g.stations.closeOwnedStationMenu();
        }
        fighting = true;
        doing = what;
    }

    private void fight(LivingEntity threat) {
        var player = g.client.player;
        calm = 0;
        String who = threat.getType().getDescription().getString().toLowerCase(java.util.Locale.ROOT);
        begin("fighting off " + who);
        if (perch != null || stronger(threat) || badOdds(threat)) {
            if (climb()) { doing = "getting out of reach of " + who; return; }
            if (perch != null) { fromAbove(threat); return; }
        }
        boolean near = player.distanceTo(threat) <= REACH && player.hasLineOfSight(threat);
        // Melee mobs come by themselves. An archer backs off while it shoots, and has to be run down.
        if (shoots(threat) && player.distanceTo(threat) > 1.8) {
            boolean running = player.hasLineOfSight(threat) && g.navigator.closeIn(threat.position());
            if (running) g.travel.cancelMovement();
            else if (!near) { g.travel.moveNear(threat.blockPosition()); return; }
        } else g.travel.cancelMovement();
        if (!near) {
            g.reach.aimAt(threat.getBoundingBox().getCenter(), Gaze.Pace.URGENT);
            // Down a pit, over a gap or behind bars it does not come, and both would stand there for ever.
            if (++standoff > (stronger(threat) ? STANDOFF_STRONGER : STANDOFF)) { letBe.put(threat.getId(), clock + LET_BE); standoff = 0; }
            return;
        }
        standoff = 0;
        int weapon = g.inventory.findBestWeapon(InventoryService.familyOf(threat), 0.5, 1);
        if (weapon >= 0 && !g.inventory.select(GrindExecutor.OWNER, GrindExecutor.PRIORITY, weapon, false, true)) return;
        Vec3 middle = threat.getBoundingBox().getCenter();
        g.reach.aimAt(middle, Gaze.Pace.URGENT);
        if (g.reach.aimedAt(threat) && player.getAttackStrengthScale(0.5f) >= 0.95f) MeleeSwing.attack(g.client, threat);
    }

    /** What wins against somebody standing on the same floor, good armour or not. None of them can reach up. */
    private static boolean stronger(LivingEntity mob) {
        return mob instanceof PiglinBrute || mob instanceof Hoglin || mob instanceof Zoglin || mob instanceof Ravager || mob instanceof Vindicator || mob instanceof WitherSkeleton;
    }

    /** Hurt already, or with more than one of them at once, an ordinary fight is a bad idea as well. Not against arrows, which reach anywhere. */
    private boolean badOdds(LivingEntity threat) {
        var player = g.client.player;
        // With it at one's throat already, there is no time left to build. Hit back.
        if (shoots(threat) || player.distanceTo(threat) < 3.5) return false;
        if (player.getHealth() < 11) return true;
        int near = 0;
        for (var entity : g.client.level.entitiesForRendering())
            if (entity instanceof Enemy && entity instanceof Mob mob && mob.isAlive() && mob.isAggressive() && !shoots(mob) && player.distanceTo(mob) < 7) near++;
        return near >= 2;
    }

    /** A wither skeleton is one of the archers by its class and carries a sword. */
    private static boolean shoots(LivingEntity mob) { return mob instanceof RangedAttackMob && !(mob instanceof WitherSkeleton) && !(mob instanceof Piglin piglin && !piglin.isHolding(net.minecraft.world.item.Items.CROSSBOW)); }

    /** Puts a few blocks under the player's feet. True while that is going on; afterwards {@link #perch} says whether it worked. */
    private boolean climb() {
        var player = g.client.player;
        if (perch != null) {
            if (player.getBlockX() == perch.getX() && player.getBlockZ() == perch.getZ() && player.getBlockY() >= perch.getY() + UP) return false;
            if (g.navigator.active() && g.navigator.owns(GrindExecutor.OWNER) && ++climbing < 60) return true;
            // Knocked off, or it would not go. Then it has to be fought where it stands, for a while at least.
            g.travel.cancelMovement();
            g.navigator.cancel(GrindExecutor.OWNER);
            perch = null;
            onTheGround = ++climbs > 3 ? 400 : 60;
        }
        if (onTheGround > 0 || !g.autoTravel || !player.onGround() || g.navigator.spareBlocks() < UP) return false;
        BlockPos feet = player.blockPosition();
        upThere = 0;
        // Up on a column already, from the last time or for another reason.
        boolean column = true;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int down = 1; down <= UP - 1 && column; down++)
            column = g.client.level.getBlockState(feet.relative(side).below(down)).getCollisionShape(g.client.level, feet.relative(side).below(down)).isEmpty();
        if (column) { perch = feet.below(UP); return false; }
        for (int up = 2; up <= UP + 1; up++) if (!g.client.level.getBlockState(feet.above(up)).getCollisionShape(g.client.level, feet.above(up)).isEmpty()) return false;
        // Down on the floor what hits also pushes. Up there only an arrow does, and at a cliff that is one too many.
        if (!softLanding(feet) && underFire()) return false;
        g.travel.cancelAutomation();
        if (!g.navigator.go(GrindExecutor.OWNER, Goal.at(feet.getX(), feet.getY() + UP, feet.getZ()))) return false;
        perch = feet;
        climbing = 0;
        return true;
    }

    private boolean underFire() {
        var player = g.client.player;
        for (var entity : g.client.level.entitiesForRendering())
            if (entity instanceof Enemy && entity instanceof LivingEntity mob && mob.isAlive() && player.distanceTo(mob) < 20 && player.hasLineOfSight(mob)
                    && (shoots(mob) || mob instanceof net.minecraft.world.entity.monster.Ghast || mob instanceof net.minecraft.world.entity.monster.Blaze)) return true;
        return false;
    }

    /** Whether being knocked off a column here ends on the ground it stands on, and not down a cliff or in lava. */
    private boolean softLanding(BlockPos feet) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            if (Math.abs(x) + Math.abs(z) > 4) continue;
            int down = -1;
            BlockPos pos = feet.offset(x, down, z);
            while (down > -5 && g.client.level.getBlockState(pos).getCollisionShape(g.client.level, pos).isEmpty() && g.client.level.getFluidState(pos).isEmpty()) pos = feet.offset(x, --down, z);
            if (down <= -5 || g.client.level.getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA)) return false;
        }
        return true;
    }

    private void fromAbove(LivingEntity threat) {
        var player = g.client.player;
        // It may just stand about somewhere, or see no way over here. The work does not wait for that.
        if (++upThere > 160) { perch = null; onTheGround = 600; return; }
        if (player.getHealth() < 12 && player.getFoodData().needsFood() && g.eat(20)) return;
        // The nearest of it, and a little further in: right at its edge, next to it would be as good.
        var box = threat.getBoundingBox().deflate(threat.getBbWidth() / 4, 0.1, threat.getBbWidth() / 4);
        Vec3 eye = player.getEyePosition(), nearest = new Vec3(Math.clamp(eye.x, box.minX, box.maxX), Math.clamp(eye.y, box.minY, box.maxY) - 0.1, Math.clamp(eye.z, box.minZ, box.maxZ));
        g.reach.aimAt(nearest, Gaze.Pace.URGENT);
        if (!player.isWithinEntityInteractionRange(threat, 0)) return;
        int weapon = g.inventory.findBestWeapon(InventoryService.familyOf(threat), 0.5, 1);
        if (weapon >= 0 && !g.inventory.select(GrindExecutor.OWNER, GrindExecutor.PRIORITY, weapon, false, true)) return;
        upThere = standoff = 0;
        if ((g.reach.aimedAt(threat) || g.reach.aimedAt(nearest)) && player.getAttackStrengthScale(0.5f) >= 0.95f) MeleeSwing.attack(g.client, threat);
    }

    /** Whatever is close and means harm, is stronger and on its way, or shoots from further off and has just done so. */
    private LivingEntity threat() {
        var player = g.client.player;
        return StreamSupport.stream(g.client.level.entitiesForRendering().spliterator(), false)
                .filter(entity -> entity instanceof Enemy && entity instanceof LivingEntity living && living.isAlive())
                .map(LivingEntity.class::cast)
                .filter(this::concerns)
                .filter(mob -> {
                    double far = player.distanceTo(mob);
                    // Right below one's own feet it is out of sight, and no less there for that.
                    if (perch != null && far < 6 && mob instanceof Mob one && (one.isAggressive() || stronger(mob))) return true;
                    return (far <= CLOSE || onTheGround == 0 && stronger(mob) && far <= (mob instanceof Mob one && one.isAggressive() ? SEEN : 7) && Math.abs(mob.getY() - player.getY()) < 7 || shoots(mob) && far <= ARCHER && (hurtAgo < 100 || g.navigator.underFire())) && player.hasLineOfSight(mob);
                })
                .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    /** Leaves out what cannot get here, and what is after nobody. */
    private boolean concerns(LivingEntity mob) {
        if (letBe.containsKey(mob.getId()) && g.client.player.distanceTo(mob) > REACH) return false;
        // Piglins mind their own business until somebody hits one, and then all of them come.
        if (mob instanceof Piglin piglin) return piglin.isAggressive() || hurtAgo < 60;
        return !(mob instanceof NeutralMob) || mob instanceof Mob angry && angry.isAggressive();
    }

    /** The nearest one in sight. One behind a wall is no reason to go hungry. */
    private LivingEntity nearestEnemy() {
        var player = g.client.player;
        return StreamSupport.stream(g.client.level.entitiesForRendering().spliterator(), false)
                .filter(entity -> entity instanceof Enemy && entity instanceof LivingEntity living && living.isAlive() && player.distanceTo(entity) < SAFE)
                .map(LivingEntity.class::cast).filter(this::concerns).filter(player::hasLineOfSight)
                .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    /** Whether waiting does any good: it takes a full stomach, or something to fill it with. In a peaceful world it does so by itself. */
    private boolean heals() { return !neverHeals && (fed() || g.canEat()); }

    private boolean fed() { return g.client.player.getFoodData().getFoodLevel() >= 18 || g.client.level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL; }

    /** Badly hurt, and nothing is going to change that but something to eat. However little health is left, waiting does not bring any. */
    boolean needsFood() { return g.client.player.getHealth() <= HURT && !neverHeals && !heals(); }

    /** Whether somebody with so little health left can go after an animal: by day, and with no monster looking on. From down in a mine too, for there is nothing to eat there. */
    boolean safeToHunt() {
        var level = g.client.level;
        LivingEntity enemy = nearestEnemy();
        return !level.isDarkOutside() && enemy == null;
    }

    /** Whether a monster stands so near to it that whoever goes there has both to deal with. */
    boolean watched(LivingEntity animal) {
        for (var entity : g.client.level.entitiesForRendering())
            if (entity instanceof Enemy && entity instanceof LivingEntity mob && mob.isAlive() && mob.distanceTo(animal) < 10 && mob.hasLineOfSight(animal)) return true;
        return false;
    }

    private boolean rest(float health) {
        var player = g.client.player;
        // The game does not tell a client whether the world lets anybody heal. One can only see that it does not.
        if (unhealed > HEALS_BY) {
            neverHeals = true;
            GrindExecutor.tell(NotificationService.Type.WARNING, "Nothing heals here, so AutoGrind goes on with " + Math.round(health) + " health");
        }
        if (++rested > LONGEST_REST) noRest = clock + NO_REST;
        // Without food nothing heals. Better to get on with finding some than to stand and wait.
        if (health >= HEALED || !heals() || clock < noRest) {
            resting = false;
            rested = 0;
            doing = null;
            g.travel.cancelMovement();
            return false;
        }
        if (rested == 1) { g.travel.cancelAutomation(); g.stations.closeOwnedStationMenu(); }
        LivingEntity enemy = nearestEnemy();
        if ((player.isOnFire() || enemy != null) && clock >= cornered) {
            doing = "getting away to recover";
            Vec3 from = enemy == null ? player.position() : enemy.position();
            Vec3 way = player.position().subtract(from);
            double length = Math.hypot(way.x, way.z);
            BlockPos to = length < 0.1 ? player.blockPosition().offset(24, 0, 0)
                    : BlockPos.containing(player.getX() + way.x / length * 24, player.getY(), player.getZ() + way.z / length * 24);
            // Nowhere to go, as in a room with one looking in through the bars. Then it is better to eat than to look for a way out for ever.
            if (fleeing && !g.navigator.active() && g.navigator.state() == me.mrhakan.agalarhack.services.nav.Navigator.State.FAILED) { cornered = clock + 200; fleeing = false; }
            else if (!g.navigator.active()) fleeing = g.navigator.go(GrindExecutor.OWNER, Goal.column(to.getX(), to.getZ()));
            return true;
        }
        fleeing = false;
        if (player.isInWater()) {
            doing = "getting out of the water to recover";
            PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP);
            // Where there is no shore to get to, floating has to do.
            if (!g.navigator.active() && rested % 100 == 1) g.navigator.ashore(GrindExecutor.OWNER);
            return true;
        }
        if (fed()) unhealed++;
        doing = "recovering, " + Math.round(health) + " of " + Math.round(player.getMaxHealth()) + " health";
        if (g.navigator.active() && g.navigator.owns(GrindExecutor.OWNER)) g.navigator.cancel(GrindExecutor.OWNER);
        g.eat(20);
        return true;
    }
}
