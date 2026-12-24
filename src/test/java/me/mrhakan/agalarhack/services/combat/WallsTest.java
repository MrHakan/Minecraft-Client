package me.mrhakan.agalarhack.services.combat;

import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WallsTest {
    @Test void fourSidesInTheMiddleOfABlock() {
        List<BlockPos> cells = Walls.aroundFeet(0.2, 0.8, 64, 0.2, 0.8, false);
        assertEquals(new HashSet<>(List.of(new BlockPos(1, 64, 0), new BlockPos(-1, 64, 0), new BlockPos(0, 64, 1), new BlockPos(0, 64, -1))), new HashSet<>(cells));
        assertTrue(Walls.aroundFeet(0.2, 0.8, 64, 0.2, 0.8, true).contains(new BlockPos(0, 63, 0)));
    }

    @Test void sixAroundTwoBlocksAndEightAroundFour() {
        assertEquals(6, Walls.aroundFeet(0.7, 1.3, 64, 0.2, 0.8, false).size());
        assertEquals(8, Walls.aroundFeet(0.7, 1.3, 64, 0.7, 1.3, false).size());
        assertFalse(Walls.aroundFeet(0.7, 1.3, 64, 0.2, 0.8, false).contains(new BlockPos(1, 64, 0)), "walled in its own feet");
    }

    @Test void onASlabTheFeetAreStillInTheirOwnCell() { assertTrue(Walls.aroundFeet(0.2, 0.8, 63.9375, 0.2, 0.8, false).contains(new BlockPos(1, 64, 0))); }

    @Test void theShapesOfABox() {
        BlockPos feet = new BlockPos(5, 64, 5);
        assertEquals(List.of(feet.above(2)), Walls.box(feet, 2, "lid"));
        assertEquals(5, Walls.box(feet, 2, "head").size());
        assertEquals(9, Walls.box(feet, 2, "full").size());
        assertTrue(Walls.box(feet, 2, "full").contains(feet.north()));
        assertFalse(Walls.box(feet, 2, "head").contains(feet.north()));
    }
}
