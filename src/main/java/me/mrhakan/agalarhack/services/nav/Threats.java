package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import me.mrhakan.agalarhack.services.projectile.ProjectilePhysics;
import me.mrhakan.agalarhack.services.projectile.ProjectileSimulator;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.hoglin.HoglinBase;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What moves about and does harm: how far to keep from it, and what is just about to happen. */
final class Threats {
    private Threats() { }

    private static final int MOST = 32;
    private static final double RANGE = 40;
    /** Ticks ahead for which a mob is taken to go on the way it is going. */
    private static final int AHEAD = 12;
    /** How far a creeper and lit dynamite reach: twice their strength, as every blast does. */
    static final double CREEPER = 6, DYNAMITE = 8;
    /** Ticks before it hits that a projectile is worth getting out of the way of. */
    static final int SIGHT = 20;

    /**
     * Something to keep away from.
     *
     * @param dx     where it will have got to shortly, seen from where it is
     * @param reach  distance from which on it does not matter any more
     * @param weight ticks of detour one block closer than that is worth
     */
    record Threat(double x, double y, double z, double dx, double dz, double reach, double weight) {
        /** What it costs to be this close to it, or to where it is going. */
        double cost(double px, double py, double pz) {
            double length = dx * dx + dz * dz;
            double along = length < 1e-6 ? 0 : Math.clamp(((px - x) * dx + (pz - z) * dz) / length, 0, 1);
            double ox = px - x - dx * along, oy = py - y, oz = pz - z - dz * along;
            double far = Math.sqrt(ox * ox + oy * oy + oz * oz);
            return far >= reach ? 0 : weight * (reach - far);
        }
    }

    /** Everything around the player to plan a way round of. */
    static List<Threat> around(Minecraft mc, boolean mobs) {
        List<Threat> found = new ArrayList<>();
        // With little left, every one of them matters more.
        double nerves = Math.clamp(20 / Math.max(1, mc.player.getHealth()), 1, 3);
        List<Entity> near = new ArrayList<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || !entity.isAlive() || entity.distanceToSqr(mc.player) > RANGE * RANGE) continue;
            if (entity instanceof PrimedTnt || entity instanceof AreaEffectCloud || mobs && entity instanceof Enemy && entity instanceof LivingEntity) near.add(entity);
        }
        near.sort(Comparator.comparingDouble(mc.player::distanceToSqr));
        for (Entity entity : near.subList(0, Math.min(MOST, near.size()))) {
            double reach, weight;
            if (entity instanceof PrimedTnt) { reach = DYNAMITE + 1; weight = 30; }
            else if (entity instanceof AreaEffectCloud cloud) { reach = cloud.getRadius() + 1; weight = 20; }
            else if (entity instanceof Warden) { reach = 18; weight = 12; }
            else if (entity instanceof Creeper) { reach = CREEPER + 1.5; weight = 10; }
            else if (stronger(entity)) { reach = 9; weight = 9; }
            else if (minds(entity)) { reach = 2.5; weight = 3; }
            else if (shoots(entity)) { reach = 8; weight = 4; }
            // It comes along wherever one goes, so passing it takes more room than its arms are long.
            else if (entity instanceof Mob mob && mob.isAggressive()) { reach = 6 + entity.getBbWidth() / 2; weight = 9; }
            else { reach = 4 + entity.getBbWidth() / 2; weight = 6; }
            Vec3 way = entity.position().subtract(entity.oldPosition());
            // A leap or a teleport is no direction to be going in.
            boolean walks = way.horizontalDistanceSqr() < 1;
            found.add(new Threat(entity.getX(), entity.getY(), entity.getZ(), walks ? way.x * AHEAD : 0, walks ? way.z * AHEAD : 0, reach, weight * nerves));
        }
        return found;
    }

    /** What wins against somebody on foot, good armour or not. */
    private static boolean stronger(Entity mob) {
        return mob instanceof PiglinBrute || mob instanceof HoglinBase || mob instanceof Ravager || mob instanceof Vindicator || mob instanceof WitherSkeleton;
    }

    /** Minds its own business until somebody gives it a reason. */
    private static boolean minds(Entity mob) { return mob instanceof Mob one && !one.isAggressive() && (mob instanceof NeutralMob || mob instanceof Piglin); }

    private static boolean shoots(Entity mob) { return mob instanceof RangedAttackMob || mob instanceof Blaze || mob instanceof Ghast; }

    /** Where something is about to go off that would reach the player, or null. */
    static Vec3 blast(Minecraft mc) {
        Vec3 nearest = null;
        for (Entity entity : mc.level.entitiesForRendering()) {
            double reach = entity instanceof Creeper creeper && creeper.isAlive() && (creeper.getSwellDir() > 0 || creeper.isIgnited()) ? CREEPER * (creeper.isPowered() ? 2 : 1)
                    : entity instanceof PrimedTnt ? DYNAMITE : 0;
            if (reach == 0 || entity.distanceTo(mc.player) > reach) continue;
            // Behind a wall it does next to nothing.
            if (!mc.player.hasLineOfSight(entity) && entity.distanceTo(mc.player) > 2) continue;
            if (nearest == null || entity.distanceToSqr(mc.player) < nearest.distanceToSqr(mc.player.position())) nearest = entity.position();
        }
        return nearest;
    }

    /** Whether something that shoots has its eye on the player, or on somebody. */
    static boolean aimed(Minecraft mc) {
        for (Entity entity : mc.level.entitiesForRendering())
            if (shoots(entity) && entity instanceof Mob mob && mob.isAlive() && mob.isAggressive() && mob.distanceToSqr(mc.player) < RANGE * RANGE && mc.player.hasLineOfSight(mob)) return true;
        return false;
    }

    /** A projectile on its way to the player: where it is, how it flies, and in how many ticks it hits. */
    record Shot(ProjectileSimulator.State state, ProjectilePhysics physics, int ticks) { }

    /** The one that hits first, or null while none does. */
    static Shot shot(Minecraft mc) {
        Shot first = null;
        Vec3 at = mc.player.position(), going = mc.player.getDeltaMovement();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof Projectile projectile) || projectile.getOwner() == mc.player || !hurts(entity)) continue;
            Vec3 motion = entity.getDeltaMovement();
            if (motion.lengthSqr() < 0.04 || entity.distanceToSqr(mc.player) > RANGE * RANGE) continue;
            var state = new ProjectileSimulator.State(entity.getX(), entity.getY() + entity.getBbHeight() / 2, entity.getZ(), motion.x, motion.y, motion.z);
            var physics = entity instanceof AbstractHurtingProjectile ? new ProjectilePhysics(1, 0, 1, 0, false)
                    : new ProjectilePhysics(1, entity instanceof ThrowableProjectile ? entity.getGravity() : 0.05, 0.99, 0, entity instanceof ThrowableProjectile);
            int ticks = hits(state, physics, at.x, at.y, at.z, going.x, going.z, mc.player.getBbHeight(), SIGHT);
            if (ticks < 0 || first != null && ticks >= first.ticks()) continue;
            var wall = mc.level.clip(new ClipContext(entity.position(), mc.player.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
            if (wall.getType() == HitResult.Type.BLOCK) continue;
            first = new Shot(state, physics, ticks);
        }
        return first;
    }

    private static boolean hurts(Entity entity) { return entity instanceof AbstractArrow || entity instanceof AbstractHurtingProjectile || entity instanceof AbstractThrownPotion; }

    /**
     * In how many ticks a projectile runs into a body that moves on evenly, or -1 when it does not. Looks along
     * the whole way it flies in a tick, because an arrow covers three blocks in one.
     */
    static int hits(ProjectileSimulator.State shot, ProjectilePhysics physics, double x, double y, double z, double vx, double vz, double height, int ticks) {
        // An arrow counts as three tenths of a block wider all round than it looks.
        double wide = 0.3 + 0.35;
        for (int tick = 1; tick <= ticks; tick++) {
            var next = ProjectileSimulator.advance(shot, physics);
            double bx = x + vx * tick, bz = z + vz * tick;
            if (crosses(shot, next, bx - wide, y - 0.35, bz - wide, bx + wide, y + height + 0.35, bz + wide)) return tick;
            shot = next;
        }
        return -1;
    }

    private static boolean crosses(ProjectileSimulator.State from, ProjectileSimulator.State to, double x0, double y0, double z0, double x1, double y1, double z1) {
        double[] start = { from.x(), from.y(), from.z() }, way = { to.x() - from.x(), to.y() - from.y(), to.z() - from.z() }, low = { x0, y0, z0 }, high = { x1, y1, z1 };
        double enter = 0, leave = 1;
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(way[axis]) < 1e-9) { if (start[axis] < low[axis] || start[axis] > high[axis]) return false; continue; }
            double a = (low[axis] - start[axis]) / way[axis], b = (high[axis] - start[axis]) / way[axis];
            enter = Math.max(enter, Math.min(a, b));
            leave = Math.min(leave, Math.max(a, b));
        }
        return enter <= leave;
    }
}
