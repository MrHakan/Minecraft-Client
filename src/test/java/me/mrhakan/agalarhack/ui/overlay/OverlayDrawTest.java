package me.mrhakan.agalarhack.ui.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;
import java.util.Random;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

/** ESP labels stopped using {@code String.format} in 2.0.09; the text must be exactly what it was. */
class OverlayDrawTest {
    private static void assertTenths(double value) {
        assertEquals(String.format(Locale.ROOT, "%.1f", value),
                OverlayDraw.appendTenths(new StringBuilder(), value).toString(), "value " + value);
    }

    /** Wherever one looks, however wide the view is and however much a walk sways it, the place is seen where it was asked for. */
    @Test
    void aPlaceOnTheScreenIsSeenThere() {
        Random random = new Random(28);
        for (int i = 0; i < 2000; i++) {
            // Near and far swapped, as the game does it to be exact far away, and the other way round.
            float fov = (float) Math.toRadians(30 + random.nextInt(80)), near = i % 2 == 0 ? 0.05f : 1000, far = i % 2 == 0 ? 1000 : 0.05f;
            Matrix4f plain = new Matrix4f().setPerspective(fov, 1.78f, near, far, true);
            Matrix4f swaying = new Matrix4f(plain).translate(random.nextFloat() * 0.1f - 0.05f, random.nextFloat() * -0.1f, 0).rotateZ(random.nextFloat() * 0.01f);
            Matrix4f view = new Matrix4f().rotationXYZ(random.nextFloat() * 3 - 1.5f, random.nextFloat() * 6, 0);
            double right = random.nextDouble() * 2 - 1, up = random.nextDouble() * 2 - 1;
            double away = i % 3 == 0 ? 0.2 : 1 + random.nextDouble() * 200;
            var from = OverlayDraw.Screen.of(swaying, plain, view).at(right, up, away);
            Vector4f seen = new Matrix4f(swaying).mul(view).transform(new Vector4f((float) from.x, (float) from.y, (float) from.z, 1));
            assertEquals(right, seen.x / seen.w, 0.002);
            assertEquals(up, seen.y / seen.w, 0.002);
            assertEquals(away, seen.w, away * 0.02 + 0.01);
        }
    }

    @Test
    void tenthsAreWhatStringFormatWrites() {
        for (double value : new double[] { 0.0, -0.0, 0.04, 0.05, 0.15, 0.25, 0.35, 0.95, 1.0, 2.25, 9.95, 9.96,
                63.99, 64.0, 99.95, 123.45, 999999.95, 1.0E6, 5.0E7, -1.0, -0.04, Double.NaN,
                Double.POSITIVE_INFINITY, Double.MIN_VALUE }) {
            assertTenths(value);
        }
        Random random = new Random(209);
        for (int index = 0; index < 100_000; index++) {
            // Distances and health both arrive as floats widened to double.
            assertTenths((float) (random.nextDouble() * 300.0));
            assertTenths(random.nextInt(4000) / 20.0f);
        }
        for (int tenths = 0; tenths < 20_000; tenths++) {
            assertTenths(tenths / 10.0);
            assertTenths(tenths / 10.0 + 0.05);
            assertTenths((float) (tenths / 10.0 + 0.05));
        }
    }
}
