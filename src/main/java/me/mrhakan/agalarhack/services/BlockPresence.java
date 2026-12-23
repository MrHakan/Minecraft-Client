package me.mrhakan.agalarhack.services;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The one place this client asks whether a block stops a body from moving through it.
 *
 * <p>Three modules need that question answered - SpawnESP for whether a mob could stand somewhere,
 * HoleESP for whether a space is open, Parkour for whether there is ground beyond the edge - and all
 * three had their own call to the same method.
 *
 * <p>Up to 26.2 the answer was {@code BlockState.blocksMotion()}. 26.4 removed it in favour of the
 * {@code blocks_motion} block tag, which vanilla fills with the same blocks: everything solid except
 * the cobweb and bamboo sapling the old method excluded by name. The obvious alternatives are not
 * equivalent - {@code isCollisionShapeFullBlock} is false for a slab or a fence that plainly does stop
 * a body - so the tag is the one to use. Being a tag, it also follows a server's data packs.
 */
public final class BlockPresence {
    private BlockPresence() { }

    /**
     * @return true when this state would stop a body moving into it
     */
    public static boolean blocksMotion(BlockState state) {
        return state != null && state.is(BlockTags.BLOCKS_MOTION);
    }

    /** The opposite, for the readers that want it that way round: air, or anything passable. */
    public static boolean isPassable(BlockState state) {
        return !blocksMotion(state);
    }
}
