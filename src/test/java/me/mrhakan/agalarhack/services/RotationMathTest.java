package me.mrhakan.agalarhack.services;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RotationMathTest {
    @Test void aTurnIsWorthLessTheMoreOneLooksDown() {
        assertEquals(10, RotationMath.apart(0, 0, 10, 0), 1e-6);
        assertEquals(10, RotationMath.apart(175, 0, -175, 0), 1e-6);
        assertEquals(30, RotationMath.apart(40, 50, 40, 80), 1e-6);
        assertTrue(RotationMath.apart(0, 80, 10, 80) < 1.8);
        assertEquals(0, RotationMath.apart(12, 34, 12, 34), 1e-5);
    }

    @Test void yawTakesShortestPathAndPitchCannotFlip() {
        assertEquals(181, RotationMath.stepYaw(179, -179, 10));
        assertEquals(5, RotationMath.stepYaw(0, 90, 5));
        assertEquals(90, RotationMath.stepPitch(89, 200, 20));
        assertEquals(0, RotationMath.stepYaw(0, Float.NaN, 10));
        assertEquals(0, RotationMath.stepYaw(0, 90, -1));
    }
}
