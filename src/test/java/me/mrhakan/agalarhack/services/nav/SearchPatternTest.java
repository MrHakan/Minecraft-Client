package me.mrhakan.agalarhack.services.nav;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SearchPatternTest {
    /** Whether a point comes within half a spacing of the way, going from corner to corner. */
    private static boolean seen(double px, double pz, double radius, double spacing) {
        double x = 0, z = 0;
        for (var corner : SearchPattern.spiral(0, 0, radius, spacing)) {
            double nx = Math.clamp(px, Math.min(x, corner.x()), Math.max(x, corner.x())), nz = Math.clamp(pz, Math.min(z, corner.z()), Math.max(z, corner.z()));
            if (Math.max(Math.abs(nx - px), Math.abs(nz - pz)) <= spacing / 2 + 1e-6) return true;
            x = corner.x(); z = corner.z();
        }
        return false;
    }

    @Test void nothingWithinTheRadiusIsMissed() {
        for (double spacing : new double[] { 100, 160, 330 }) for (int px = -1000; px <= 1000; px += 50) for (int pz = -1000; pz <= 1000; pz += 50)
            assertTrue(seen(px, pz, 1000, spacing), px + " " + pz + " at " + spacing);
    }

    @Test void itIsNotMuchLongerThanItHasToBe() {
        double way = 0, x = 0, z = 0;
        for (var corner : SearchPattern.spiral(0, 0, 2000, 200)) { way += Math.abs(corner.x() - x) + Math.abs(corner.z() - z); x = corner.x(); z = corner.z(); }
        // An area of four thousand by four thousand in strips of two hundred is eighty thousand blocks.
        assertTrue(way < 100_000, "flies " + way);
    }

    @Test void theNearPartsComeFirst() {
        var corners = SearchPattern.spiral(0, 0, 3000, 200);
        assertTrue(Math.hypot(corners.get(2).x(), corners.get(2).z()) < Math.hypot(corners.getLast().x(), corners.getLast().z()));
        assertThrows(IllegalArgumentException.class, () -> SearchPattern.spiral(0, 0, 0, 10));
    }
}
