package me.mrhakan.agalarhack.services.combat;

import me.mrhakan.agalarhack.services.BlockPresence;
import me.mrhakan.agalarhack.services.scanning.HoleDetector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Tells what kind of hole a cell is, from the blocks around it. */
public final class Holes {
    private Holes() { }

    /** Vanilla obsidian is 1200; anything at or above this survives a crystal. */
    private static final float RESISTANT_THRESHOLD = 600f;

    public static HoleDetector.Hole at(BlockGetter level, int x, int y, int z) {
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        HoleDetector.Material[] sides = {
                material(level, probe.set(x + 1, y, z)), material(level, probe.set(x - 1, y, z)),
                material(level, probe.set(x, y, z + 1)), material(level, probe.set(x, y, z - 1))
        };
        return HoleDetector.classify(material(level, probe.set(x, y - 1, z)), sides,
                material(level, probe.set(x, y, z)) == HoleDetector.Material.OPEN, material(level, probe.set(x, y + 1, z)) == HoleDetector.Material.OPEN);
    }

    private static HoleDetector.Material material(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || BlockPresence.isPassable(state)) return HoleDetector.Material.OPEN;
        return state.getBlock().getExplosionResistance() >= RESISTANT_THRESHOLD ? HoleDetector.Material.RESISTANT : HoleDetector.Material.WEAK;
    }
}
