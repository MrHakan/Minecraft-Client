package me.mrhakan.agalarhack.ui;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ModuleSearchTest {
    @Test void combinesWordsAndSupportsAbbreviations() {
        assertTrue(ModuleSearch.matches("food hunger","AutoEat chooses food at hunger threshold"));
        assertTrue(ModuleSearch.matches("ateat","AutoEat"));
        assertFalse(ModuleSearch.matches("food teleport","AutoEat food hunger"));
        assertTrue(ModuleSearch.matches("","anything"));
    }

    @Test void preparedSearchIsCaseInsensitiveAndWhitespaceTolerant() {
        String prepared = ModuleSearch.prepare("AutoWalk Movement pauseWhenHungry hunger threshold");
        assertTrue(ModuleSearch.matchesPrepared("  AWALK   HUNGRY ", prepared));
        assertTrue(ModuleSearch.matchesPrepared("movement threshold", prepared));
        assertFalse(ModuleSearch.matchesPrepared("movement elytra", prepared));
    }

    @Test void anAbbreviationMustBeOfOneWord() {
        // Every letter of "coord" is in here, in order, and none of it is about coordinates.
        assertFalse(ModuleSearch.matches("coord", "AutoEat chooses food or refuses when health drops"));
        assertTrue(ModuleSearch.matches("coord", "Shows your coordinates"));
        assertTrue(ModuleSearch.matches("crdnts", "Shows your coordinates"));
    }

    @Test void preparedQueryCanBeReusedAcrossCatalogueEntries() {
        String query = ModuleSearch.prepareQuery("  MOVEMENT   HUNGER ");
        assertEquals("movement   hunger", query);
        assertTrue(ModuleSearch.matchesPreparedQuery(query, ModuleSearch.prepare("AutoWalk movement hunger threshold")));
        assertFalse(ModuleSearch.matchesPreparedQuery(query, ModuleSearch.prepare("Sprint movement speed")));
    }
}
