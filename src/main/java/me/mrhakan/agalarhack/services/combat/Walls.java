package me.mrhakan.agalarhack.services.combat;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Which cells to fill to wall somebody in. */
public final class Walls {
    private Walls() { }

    /**
     * The cells around a pair of feet. Somebody at the edge of a block stands in two at once, or in
     * four, and all of them are walled in together.
     */
    public static List<BlockPos> aroundFeet(double minX, double maxX, double y, double minZ, double maxZ, boolean floor) {
        int level = (int) Math.floor(y + 0.2);
        Set<BlockPos> under = new LinkedHashSet<>();
        for (double x : new double[] { minX + 0.01, maxX - 0.01 }) for (double z : new double[] { minZ + 0.01, maxZ - 0.01 })
            under.add(new BlockPos((int) Math.floor(x), level, (int) Math.floor(z)));
        Set<BlockPos> around = new LinkedHashSet<>();
        if (floor) for (BlockPos cell : under) around.add(cell.below());
        for (BlockPos cell : under) for (Direction side : Direction.Plane.HORIZONTAL) if (!under.contains(cell.relative(side))) around.add(cell.relative(side));
        return new ArrayList<>(around);
    }

    /**
     * A box around a target.
     *
     * @param tall  how many cells high the target is
     * @param shape head for around and above the head, full for the feet as well, lid for above only
     */
    public static List<BlockPos> box(BlockPos feet, int tall, String shape) {
        List<BlockPos> cells = new ArrayList<>();
        for (int y = shape.equals("full") ? 0 : tall - 1; y < tall && !shape.equals("lid"); y++)
            for (Direction side : Direction.Plane.HORIZONTAL) cells.add(feet.above(y).relative(side));
        cells.add(feet.above(tall));
        return cells;
    }
}
