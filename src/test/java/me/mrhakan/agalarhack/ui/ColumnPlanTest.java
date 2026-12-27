package me.mrhakan.agalarhack.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ColumnPlanTest {
    private static final int TITLE = 15, LINE = 13, GAP = 6;
    /** As many as there are modules in each category. */
    private static final List<Integer> MODULES = List.of(14, 23, 17, 31, 13, 8);

    private static List<ColumnPlan.Spot> stack(int columns, int height) { return ColumnPlan.stack(MODULES, columns, height, TITLE, LINE, GAP); }

    @Test void withRoomForAllEveryOneHasAColumnAndAllItsLines() {
        List<ColumnPlan.Spot> spots = stack(6, 700);
        for (int i = 0; i < 6; i++) assertEquals(new ColumnPlan.Spot(i, 0, MODULES.get(i)), spots.get(i));
        assertEquals(spots, stack(9, 700), "more columns than panels");
    }

    @Test void inEveryWindowTheyStayInsideAndDoNotCoverEachOther() {
        for (int columns = 1; columns <= 6; columns++) {
            for (int height = 180; height <= 700; height += 7) {
                List<ColumnPlan.Spot> spots = stack(columns, height);
                int[] end = new int[6];
                for (int i = 0; i < spots.size(); i++) {
                    ColumnPlan.Spot spot = spots.get(i);
                    int bottom = spot.y() + TITLE + spot.rows() * LINE;
                    assertTrue(spot.rows() >= 1 && spot.rows() <= MODULES.get(i), columns + " columns, " + height + " high: " + spots);
                    assertTrue(bottom <= height || columns == 1, columns + " columns, " + height + " high: " + spots);
                    for (int j = 0; j < i; j++) {
                        ColumnPlan.Spot other = spots.get(j);
                        assertTrue(other.column() != spot.column() || spot.y() >= other.y() + TITLE + other.rows() * LINE + GAP, "over each other: " + spots);
                    }
                    end[spot.column()] = Math.max(end[spot.column()], bottom);
                }
            }
        }
    }

    /** It is what the plan is for: no half-empty screen beside a list that has to be scrolled. */
    @Test void wherePartOfAListIsHiddenItsColumnIsFull() {
        List<ColumnPlan.Spot> spots = stack(4, 230);
        for (int column = 0; column < 4; column++) {
            int at = column;
            List<Integer> inside = IntStream.range(0, 6).filter(i -> spots.get(i).column() == at).boxed().toList();
            int bottom = inside.stream().mapToInt(i -> spots.get(i).y() + TITLE + spots.get(i).rows() * LINE).max().orElseThrow();
            assertTrue(inside.stream().allMatch(i -> spots.get(i).rows() == MODULES.get(i)) || bottom > 230 - LINE, "column " + column + " ends at " + bottom);
        }
        assertEquals(0, spots.getFirst().column(), "the first category belongs in the first column");
    }

    @Test void roomIsSharedByLengthAndNobodyGetsMoreThanItNeeds() {
        assertArrayEquals(new int[] { 4, 2 }, ColumnPlan.share(new int[] { 4, 2 }, 10));
        assertArrayEquals(new int[] { 10, 5 }, ColumnPlan.share(new int[] { 20, 10 }, 15));
        assertArrayEquals(new int[] { 9, 3 }, ColumnPlan.share(new int[] { 100, 4 }, 12));
        for (int room = 2; room < 40; room++) assertEquals(Math.min(room, 38), IntStream.of(ColumnPlan.share(new int[] { 30, 8 }, room)).sum());
    }
}
