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

    private final GrindExecutor g;
    private boolean fighting, resting;
    private int rested, hurtAgo = 1000;
    private float lastHealth = 20;
    private String doing;
    /** Where the column stands that is climbed to be out of reach, and for how many ticks not to try that again. */
    private BlockPos perch;
    private int climbs, onTheGround, upThere;

    GrindGuard(GrindExecutor g) { this.g = g; }

    /** What it is doing instead of the work, or null while there is no need. */
    String doing() { return doing; }

    void reset() {
        if (fighting || resting) g.travel.cancelMovement();
        fighting = resting = false;
        rested = climbs = onTheGround = 0;
        perch = null;
        hurtAgo = 1000;
        doing = null;
    }

    /** @return true when this tick was spent on staying alive and the work has to wait */
    boolean tick() {
        var player = g.client.player;
        float health = player.getHealth();
        hurtAgo = health < lastHealth - 0.01f ? 0 : Math.min(1000, hurtAgo + 1);
        lastHealth = health;
        // Before anything else. It leaves a few seconds, whatever one wears.
        if (player.isInLava()) {
            begin("getting out of the lava");
            g.travel.cancelMovement();
            g.navigator.outOfLava();
            return true;
        }
        if (g.client.gui.screen() != null && !g.stations.ownsMenu()) return false;

        LivingEntity threat = threat();
        if (health <= HURT && !resting) { resting = true; rested = 0; }
        if (threat instanceof Creeper creeper && creeper.getSwellDir() > 0 && player.distanceTo(creeper) < 4) {
            begin("stepping back from a creeper");
            g.navigator.backAway(creeper.position());
            return true;
        }
        if (threat != null && (player.distanceTo(threat) <= CLOSE || !resting)) { fight(threat); return true; }
        if (onTheGround > 0) onTheGround--;
        if (fighting) { fighting = false; perch = null; climbs = 0; g.travel.cancelMovement(); g.rotations.release(GrindExecutor.OWNER); g.inventory.release(GrindExecutor.OWNER); }
        if (resting) return rest(health);
        if (player.isUnderWater() && player.getAirSupply() < 120 && !g.navigator.active() && !g.harvester.active()) {
            doing = "coming up for air";
            g.navigator.ashore(GrindExecutor.OWNER);
            return true;
        }
        doing = null;
        return false;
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
        String who = threat.getType().getDescription().getString().toLowerCase(java.util.Locale.ROOT);
        begin("fighting off " + who);
        if (perch != null || stronger(threat)) {
            if (climb()) { doing = "getting out of reach of " + who; return; }
            if (perch != null) { fromAbove(threat); return; }
        }
        boolean near = player.distanceTo(threat) <= REACH && player.hasLineOfSight(threat);
        // Melee mobs come by themselves. An archer backs off while it shoots, and has to be run down.
        if (threat instanceof RangedAttackMob && player.distanceTo(threat) > 1.8) {
            boolean running = player.hasLineOfSight(threat) && g.navigator.closeIn(threat.position());
            if (running) g.travel.cancelMovement();
            else if (!near) { g.travel.moveNear(threat.blockPosition()); return; }
        } else g.travel.cancelMovement();
        if (!near) { g.reach.aimAt(threat.getBoundingBox().getCenter()); return; }
        int weapon = g.inventory.findBestWeapon(InventoryService.familyOf(threat), 0.5, 1);
        if (weapon >= 0 && !g.inventory.select(GrindExecutor.OWNER, GrindExecutor.PRIORITY, weapon, false, true)) return;
        Vec3 middle = threat.getBoundingBox().getCenter();
        g.reach.aimAt(middle);
        if (g.reach.aimedAt(middle) && player.getAttackStrengthScale(0.5f) >= 0.95f) MeleeSwing.attack(g.client, threat);
    }

    /** What wins against somebody standing on the same floor, good armour or not. None of them can reach up. */
    private static boolean stronger(LivingEntity mob) {
        return mob instanceof PiglinBrute || mob instanceof Hoglin || mob instanceof Zoglin || mob instanceof Ravager || mob instanceof Vindicator;
    }

    /** Puts a few blocks under the player's feet. True while that is going on; afterwards {@link #perch} says whether it worked. */
    private boolean climb() {
        var player = g.client.player;
        if (perch != null) {
            if (player.getBlockX() == perch.getX() && player.getBlockZ() == perch.getZ() && player.getBlockY() >= perch.getY() + UP) return false;
            if (g.navigator.active() && g.navigator.owns(GrindExecutor.OWNER)) return true;
            // Knocked off, or it would not go. A few times, and then it has to be fought where it stands.
            perch = null;
            if (++climbs > 3) onTheGround = 200;
        }
        if (onTheGround > 0 || !g.autoTravel || !player.onGround() || g.navigator.spareBlocks() < UP) return false;
        BlockPos feet = player.blockPosition();
        for (int up = 2; up <= UP + 1; up++) if (!g.client.level.getBlockState(feet.above(up)).getCollisionShape(g.client.level, feet.above(up)).isEmpty()) return false;
        g.travel.cancelAutomation();
        if (!g.navigator.go(GrindExecutor.OWNER, Goal.at(feet.getX(), feet.getY() + UP, feet.getZ()))) return false;
        perch = feet;
        upThere = 0;
        return true;
    }

    private void fromAbove(LivingEntity threat) {
        var player = g.client.player;
        // It cannot get at the player and may just stand about somewhere. Not for ever.
        if (++upThere > 900) { perch = null; onTheGround = 600; return; }
        if (player.getHealth() < 12 && player.getFoodData().needsFood() && g.eat(20)) return;
        var box = threat.getBoundingBox();
        Vec3 eye = player.getEyePosition(), nearest = new Vec3(Math.clamp(eye.x, box.minX, box.maxX), Math.clamp(eye.y, box.minY, box.maxY) - 0.1, Math.clamp(eye.z, box.minZ, box.maxZ));
        g.reach.aimAt(nearest);
        if (!player.isWithinEntityInteractionRange(threat, 0) || !player.hasLineOfSight(threat)) return;
        int weapon = g.inventory.findBestWeapon(InventoryService.familyOf(threat), 0.5, 1);
        if (weapon >= 0 && !g.inventory.select(GrindExecutor.OWNER, GrindExecutor.PRIORITY, weapon, false, true)) return;
        if (g.reach.aimedAt(nearest) && player.getAttackStrengthScale(0.5f) >= 0.95f) MeleeSwing.attack(g.client, threat);
    }

    /** Whatever is close and means harm, is stronger and on its way, or shoots from further off and has just hit. */
    private LivingEntity threat() {
        var player = g.client.player;
        return StreamSupport.stream(g.client.level.entitiesForRendering().spliterator(), false)
                .filter(entity -> entity instanceof Enemy && entity instanceof LivingEntity living && living.isAlive())
                .map(LivingEntity.class::cast)
                .filter(mob -> !(mob instanceof NeutralMob) || mob instanceof Mob angry && angry.isAggressive())
                // Piglins mind their own business until somebody hits one, and then all of them come.
                .filter(mob -> !(mob instanceof Piglin piglin) || piglin.isAggressive() || hurtAgo < 60)
                .filter(mob -> {
                    double far = player.distanceTo(mob);
                    return (far <= CLOSE || stronger(mob) && far <= SEEN || mob instanceof RangedAttackMob && far <= ARCHER && hurtAgo < 100) && player.hasLineOfSight(mob);
                })
                .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    private LivingEntity nearestEnemy() {
        var player = g.client.player;
        return StreamSupport.stream(g.client.level.entitiesForRendering().spliterator(), false)
                .filter(entity -> entity instanceof Enemy && entity instanceof LivingEntity living && living.isAlive() && player.distanceTo(entity) < SAFE)
                .map(LivingEntity.class::cast).min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    private boolean rest(float health) {
        var player = g.client.player;
        boolean starving = !player.getFoodData().needsFood() ? false : player.getFoodData().getFoodLevel() < 18 && !g.canEat();
        // Without food nothing heals. Better to get on with finding some than to stand and wait.
        if (health >= HEALED || starving && health > 3 || ++rested > LONGEST_REST) {
            resting = false;
            rested = 0;
            doing = null;
            g.travel.cancelMovement();
            return false;
        }
        if (rested == 1) { g.travel.cancelAutomation(); g.stations.closeOwnedStationMenu(); }
        LivingEntity enemy = nearestEnemy();
        if (player.isOnFire() || enemy != null) {
            doing = "getting away to recover";
            Vec3 from = enemy == null ? player.position() : enemy.position();
            Vec3 way = player.position().subtract(from);
            double length = Math.hypot(way.x, way.z);
            BlockPos to = length < 0.1 ? player.blockPosition().offset(24, 0, 0)
                    : BlockPos.containing(player.getX() + way.x / length * 24, player.getY(), player.getZ() + way.z / length * 24);
            if (!g.navigator.active()) g.navigator.go(GrindExecutor.OWNER, Goal.column(to.getX(), to.getZ()));
            return true;
        }
        if (player.isInWater()) {
            doing = "getting out of the water to recover";
            PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP);
            // Where there is no shore to get to, floating has to do.
            if (!g.navigator.active() && rested % 100 == 1) g.navigator.ashore(GrindExecutor.OWNER);
            return true;
        }
        doing = "recovering, " + Math.round(health) + " of " + Math.round(player.getMaxHealth()) + " health";
        if (g.navigator.active() && g.navigator.owns(GrindExecutor.OWNER)) g.navigator.cancel(GrindExecutor.OWNER);
        g.eat(20);
        return true;
    }
}
