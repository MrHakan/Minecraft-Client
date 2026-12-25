package me.mrhakan.agalarhack.services;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * Where a table or a furnace can go when there is no place for it right beside the player: into a
 * niche in the wall, as in a tunnel, or onto the nearest ground there is, as from up a tree.
 */
final class StationSpots {
    private static final int NICHES = 3, GROUNDS = 8;

    private final GrindExecutor g;
    private final Set<BlockPos> tried = new HashSet<>();
    private int niches;

    StationSpots(GrindExecutor g) { this.g = g; }

    /** Leaves a spot out from now on. */
    void giveUp(BlockPos pos) { tried.add(pos.immutable()); }

    boolean givenUp(BlockPos pos) { return tried.contains(pos); }

    /** Looks at all of them again, for when whatever was wrong with them may have passed. */
    void forget() { tried.clear(); niches = 0; }

    /** Takes a natural block out of the wall. True while there is one to take. */
    boolean makesRoom() {
        BlockPos wall = niches < NICHES ? roomInTheWall() : null;
        if (wall == null) return false;
        if (g.travel.clear(List.of(wall))) niches++;
        return true;
    }

    /** A natural block beside the player with something to stand on under it, or null. */
    private BlockPos roomInTheWall() {
        if (!g.autoTravel) return null;
        BlockPos feet = g.client.player.blockPosition();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pos = feet.relative(side);
            var state = g.client.level.getBlockState(pos);
            if (!state.canBeReplaced() && !g.protectedBlock(pos) && Navigator.isNatural(state)
                    && !g.client.level.getBlockState(pos.below()).getCollisionShape(g.client.level, pos.below()).isEmpty()) return pos;
        }
        return null;
    }

    /** The nearest open cell on solid ground that has not been given up, or null. */
    BlockPos ground() {
        if (!g.autoTravel || tried.size() >= GROUNDS) return null;
        BlockPos feet = g.client.player.blockPosition(), best = null;
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-7, -9, -7), feet.offset(7, 3, 7))) {
            if (best != null && pos.distSqr(feet) >= best.distSqr(feet) || tried.contains(pos) || !g.loaded(pos)) continue;
            var under = g.client.level.getBlockState(pos.below());
            if (!g.client.level.getBlockState(pos).isAir() || !g.client.level.getBlockState(pos.above()).isAir() || !vacant(pos)
                    || !under.isCollisionShapeFullBlock(g.client.level, pos.below()) || under.is(BlockTags.LEAVES)) continue;
            best = pos.immutable();
        }
        return best;
    }

    /** Nothing alive is in the cell, not even the elbow of a player standing at the edge of the next one. */
    boolean vacant(BlockPos pos) { return g.client.level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty(); }
}
