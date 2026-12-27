package me.mrhakan.agalarhack.services.nav;

import java.util.List;
import me.mrhakan.agalarhack.services.nav.Route.Move;
import me.mrhakan.agalarhack.services.nav.Route.Step;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimingTest {
    private static Step step(Move move, int x, int y, int z, double cost) { return new Step(move, x, y, z, 0, cost); }

    @Test void whatCostsTheMostTimeComesFirst() {
        Timing timing = new Timing();
        for (int i = 0; i < 10; i++) timing.made(List.of(step(Move.WALK, 0, 1, 0, 0), step(Move.WALK, 1, 1, 0, 4)), 4);
        for (int i = 0; i < 3; i++) timing.made(List.of(step(Move.WALK, 0, 1, 0, 0), step(Move.JUMP, 1, 2, 0, 6)), 10);
        timing.made(List.of(step(Move.WALK, 0, 2, 0, 0), step(Move.DROP, 1, 1, 0, 9)), 5);
        List<Timing.Line> lines = timing.lines();
        assertEquals(List.of("JUMP", "DROP 1", "WALK"), lines.stream().map(Timing.Line::kind).toList());
        assertEquals(12, lines.get(0).lost(), 1e-9);
        assertEquals(-4, lines.get(1).lost(), 1e-9);
        assertEquals(10, lines.get(2).times());
    }

    @Test void stepsPassedAtOnceShareTheTimeByPrice() {
        Timing timing = new Timing();
        timing.made(List.of(step(Move.WALK, 0, 2, 0, 0), step(Move.WALK, 1, 2, 0, 4), step(Move.DROP, 2, 1, 1, 12)), 8);
        timing.lines().forEach(line -> assertEquals(0.5, line.taken() / line.planned(), 1e-9, line.toString()));
        assertEquals("DROP 1 aslant", timing.lines().getFirst().kind());
    }

    @Test void whatWasDisturbedIsOnlyCounted() {
        Timing timing = new Timing();
        timing.leftOut(3);
        assertTrue(timing.lines().isEmpty());
        assertEquals(3, timing.leftOut());
        timing.forget();
        assertEquals(0, timing.leftOut());
    }
}
