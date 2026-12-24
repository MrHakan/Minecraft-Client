package me.mrhakan.agalarhack.ui.components;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class UiComponentsTest {
    @Test void steppingThroughAChoiceWrapsBothWays() {
        List<String> choices = List.of("Name", "Category", "Recent");
        assertEquals("Category", UiChoice.step(choices, "Name", 1));
        assertEquals("Name", UiChoice.step(choices, "recent", 1));
        assertEquals("Recent", UiChoice.step(choices, "Name", -1));
        // A value from an older version that is no longer offered still leads somewhere.
        assertEquals("Category", UiChoice.step(choices, "gone", 1));
        assertEquals("only", UiChoice.step(List.of(), "only", 1));
    }

    @Test void aSliderOffersThePrecisionItsRangeIsWorth() {
        assertEquals(37, NumberSlider.round(37.4183, 360));
        assertEquals(37.4, NumberSlider.round(37.4183, 100));
        assertEquals(4.21, NumberSlider.round(4.2083, 6));
        assertEquals(0.0312, NumberSlider.round(0.03124, 0.5));
        assertEquals("4.2", NumberSlider.format(4.20));
        assertEquals("360", NumberSlider.format(360));
    }
}
