package me.mrhakan.agalarhack.services.nav;

import java.util.List;
import me.mrhakan.agalarhack.services.nav.Route.Move;
import me.mrhakan.agalarhack.services.nav.Route.Step;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MoveTimesTest {
    private static final List<Step> STEPS = List.of(new Step(Move.START, 0, 64, 0, 0, 0), new Step(Move.WALK, 1, 64, 0, 0, 3.6), new Step(Move.WALK, 2, 64, 1, 0, 5), new Step(Move.JUMP, 3, 65, 1, 0, 6),
            new Step(Move.DROP, 4, 64, 1, 0, 8.6), new Step(Move.WALK, 5, 64, 1, 8, 3.6), new Step(Move.WALK, 6, 64, 1, 0, 30));

    @Test void tellsTheMovesApart() {
        List<String> kinds = java.util.stream.IntStream.range(1, STEPS.size()).mapToObj(i -> MoveTimes.kind(STEPS.get(i - 1), STEPS.get(i))).toList();
        assertEquals(List.of("level", "corner", "up", "down 1", "stairs up", "stairs down, with work"), kinds);
    }

    @Test void addsUpAndPutsFirstWhatMattersMost() {
        MoveTimes times = new MoveTimes();
        times.passed(STEPS, 1, 1, 4);
        times.passed(STEPS, 3, 3, 16);
        times.passed(STEPS, 4, 4, 5);
        assertEquals(List.of("up", "down 1", "level"), times.worst().stream().map(MoveTimes.Tally::kind).toList());
        assertEquals(10, times.worst().getFirst().off(), 1e-9);
        assertEquals(25, times.taken(), 1e-9);
        assertEquals(18.2, times.priced(), 1e-9);
        times.clear();
        assertEquals(0, times.taken());
    }

    @Test void stepsPassedAtOnceShareTheTime() {
        MoveTimes times = new MoveTimes();
        times.passed(STEPS, 3, 4, 7);
        assertEquals(7, times.taken(), 1e-9);
        double up = times.worst().stream().filter(tally -> tally.kind().equals("up")).findFirst().orElseThrow().taken();
        assertEquals(7 * 6 / 14.6, up, 1e-9);
    }
}
