package me.mrhakan.agalarhack.skin;

import me.mrhakan.agalarhack.skin.HudFigures.Condition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HudFiguresTest {
    @Test void saysHowMuchIsLeftOfHowMuch() {
        assertEquals("13/20", HudFigures.of(13, 20, 0));
        assertEquals("20+4", HudFigures.of(20, 20, 4));
        assertEquals("1024", HudFigures.of(1024, 1024, 0), "longer than its half of the hotbar");
    }

    @Test void healthTurnsRedWhileThereIsTimeToDoSomethingAboutIt() {
        assertEquals(HudFigures.GREEN, HudFigures.health(13, 20, Condition.WELL));
        assertEquals(HudFigures.RED, HudFigures.health(6, 20, Condition.WELL));
        assertEquals(HudFigures.RED, HudFigures.health(12, 40, Condition.WELL));
        assertEquals(HudFigures.GREEN, HudFigures.health(13, 40, Condition.WELL));
    }

    /** Poison and withering are worth knowing about at any health. */
    @Test void whatHurtsShowsBeforeHowMuchItDid() {
        for (int health : new int[] { 1, 20 }) {
            assertEquals(HudFigures.SICK, HudFigures.health(health, 20, Condition.POISONED));
            assertEquals(HudFigures.GREY, HudFigures.health(health, 20, Condition.WITHERED));
            assertEquals(HudFigures.CYAN, HudFigures.health(health, 20, Condition.FROZEN));
        }
    }

    @Test void hungerIsRedFromWhereThePlayerCannotSprintAnyMore() {
        assertEquals(HudFigures.ORANGE, HudFigures.food(7, false));
        assertEquals(HudFigures.RED, HudFigures.food(6, false));
        assertEquals(HudFigures.SICK, HudFigures.food(20, true));
    }

    @Test void airIsCountedInTheBubblesOfTheGame() {
        assertEquals(10, HudFigures.air(300, 300));
        assertEquals(1, HudFigures.air(1, 300));
        assertEquals(0, HudFigures.air(0, 300));
        assertEquals(0, HudFigures.air(-20, 300));
        assertEquals(0, HudFigures.air(5, 0));
    }
}
