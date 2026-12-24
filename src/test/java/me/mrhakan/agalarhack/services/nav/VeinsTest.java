package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VeinsTest {
    private record Ore(int x, int y, int z) implements Veins.At { }

    private static double far(Ore ore) { return Math.abs(ore.x) + Math.abs(ore.y) + Math.abs(ore.z); }

    private static List<Ore> vein(int x, int size) {
        List<Ore> ores = new ArrayList<>();
        for (int i = 0; i < size; i++) ores.add(new Ore(x + i % 2, i / 4, i / 2 % 2));
        return ores;
    }

    @Test void aBigVeinIsWorthALongerWay() {
        List<Ore> all = new ArrayList<>(vein(8, 1));
        all.addAll(vein(30, 8));
        assertTrue(Veins.best(all, VeinsTest::far).stream().allMatch(ore -> ore.x >= 30));
    }

    @Test void butNotAnyWay() {
        List<Ore> all = new ArrayList<>(vein(3, 2));
        all.addAll(vein(90, 8));
        assertTrue(Veins.best(all, VeinsTest::far).stream().allMatch(ore -> ore.x < 10));
    }

    @Test void veinsAboutAsGoodAreLeftToTheRouteSearch() {
        List<Ore> all = new ArrayList<>(vein(12, 4));
        all.addAll(vein(-14, 4));
        assertEquals(8, Veins.best(all, VeinsTest::far).size());
    }

    @Test void oneBlockIsAVeinToo() {
        assertEquals(vein(5, 1), Veins.best(vein(5, 1), VeinsTest::far));
        assertTrue(Veins.best(List.<Ore>of(), VeinsTest::far).isEmpty());
    }
}
