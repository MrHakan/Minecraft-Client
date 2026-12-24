package me.mrhakan.agalarhack.services.combat;

import java.util.Set;
import me.mrhakan.agalarhack.services.InventoryService;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Works out what an explosion would do to somebody standing in the world the client sees. */
public final class Blasts {
    private Blasts() { }

    private static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

    /**
     * @param moved how far the target is expected to have moved by then
     * @param gone  blocks that will not be there any more, such as the bed that blows up
     */
    public static float damage(LivingEntity entity, Vec3 moved, Vec3 center, float power, Set<BlockPos> gone) {
        double distance = entity.position().add(moved).distanceTo(center);
        // Without anything in the way, the most it could be. Most candidates end here, before the expensive part.
        if (BlastMath.raw(distance, power, 1) <= 0) return 0;
        return BlastMath.taken(BlastMath.raw(distance, power, exposure(entity, moved, center, gone)), body(entity));
    }

    /** The most an explosion at this distance could do, whatever stands in between. */
    public static float atMost(LivingEntity entity, Vec3 moved, Vec3 center, float power) {
        return BlastMath.taken(BlastMath.raw(entity.position().add(moved).distanceTo(center), power, 1), body(entity));
    }

    /** The share of the body the explosion can see, over the same grid of points vanilla uses. */
    private static float exposure(LivingEntity entity, Vec3 moved, Vec3 center, Set<BlockPos> gone) {
        AABB box = entity.getBoundingBox().move(moved);
        double xs = 1 / (box.getXsize() * 2 + 1), ys = 1 / (box.getYsize() * 2 + 1), zs = 1 / (box.getZsize() * 2 + 1);
        double dx = (1 - Math.floor(1 / xs) * xs) / 2, dz = (1 - Math.floor(1 / zs) * zs) / 2;
        Level level = entity.level();
        CollisionContext context = CollisionContext.of(entity);
        int seen = 0, all = 0;
        for (double x = 0; x <= 1; x += xs) for (double y = 0; y <= 1; y += ys) for (double z = 0; z <= 1; z += zs) {
            Vec3 from = new Vec3(Mth.lerp(x, box.minX, box.maxX) + dx, Mth.lerp(y, box.minY, box.maxY), Mth.lerp(z, box.minZ, box.maxZ) + dz);
            if (!blocked(level, from, center, gone, context)) seen++;
            all++;
        }
        return all == 0 ? 0 : (float) seen / all;
    }

    private static boolean blocked(Level level, Vec3 from, Vec3 to, Set<BlockPos> gone, CollisionContext context) {
        return BlockGetter.traverseBlocks(from, to, level, (world, pos) -> {
            BlockState state = world.getBlockState(pos);
            if (state.isAir() || gone.contains(pos)) return null;
            return state.getCollisionShape(world, pos, context).clip(from, to, pos) == null ? null : Boolean.TRUE;
        }, world -> Boolean.FALSE);
    }

    /** What the client knows of somebody's defences. The effects of others are not sent to it. */
    public static BlastMath.Body body(LivingEntity entity) {
        int protection = 0;
        for (EquipmentSlot slot : ARMOR) protection += InventoryService.blastProtection(entity.getItemBySlot(slot));
        var resistance = entity.getEffect(MobEffects.RESISTANCE);
        return new BlastMath.Body(entity.getArmorValue(), (float) entity.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
                resistance == null ? 0 : resistance.getAmplifier() + 1, protection,
                entity instanceof Player ? BlastMath.Difficulty.valueOf(entity.level().getDifficulty().name()) : null);
    }

    /** Health and absorption together, which is what has to go before somebody dies. */
    public static float health(LivingEntity entity) { return entity.getHealth() + entity.getAbsorptionAmount(); }
}
