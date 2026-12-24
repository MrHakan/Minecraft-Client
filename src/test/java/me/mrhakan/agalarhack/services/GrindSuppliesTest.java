package me.mrhakan.agalarhack.services;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GrindSuppliesTest {
    private static SurvivalProgression.Goal item(String name, int count) { return new SurvivalProgression.Goal(SurvivalProgression.Kind.ITEM, name, count); }

    @Test void oneTripCoversEverythingAStageIsMadeOf() {
        Map<String, Integer> asked = GrindSupplies.asked(List.of(item("iron_pickaxe", 1), item("iron_sword", 1), item("iron_helmet", 1), item("torch", 8)));
        Map<String, Integer> missing = GrindSupplies.missing(asked, Map.of(), 2);
        // Ten ingots are two furnace loads. Two loads and eight torches take four coal.
        assertEquals(16, missing.get("raw_iron"));
        assertEquals(4, missing.get("coal"));
        assertEquals(8, missing.get("cobblestone"), "the furnace");
        assertEquals(List.of("log", "cobblestone", "coal", "raw_iron"), List.copyOf(missing.keySet()));
    }

    @Test void theTableItIsAllMadeAtIsCountedIn() {
        Map<String, Integer> asked = GrindSupplies.asked(List.of(item("wooden_pickaxe", 1)));
        // Three planks and two sticks, and four for the table: nine planks.
        assertEquals(Map.of("log", 3), GrindSupplies.missing(asked, Map.of(), 0));
    }

    @Test void whatIsCarriedIsNotFetchedAgain() {
        Map<String, Integer> asked = GrindSupplies.asked(List.of(item("iron_pickaxe", 1)));
        assertFalse(GrindSupplies.missing(asked, Map.of("iron_ingot", 3), 2).containsKey("raw_iron"));
    }

    @Test void nothingIsAskedForThatTheToolsCannotDig() {
        Map<String, Integer> asked = GrindSupplies.asked(List.of(item("diamond_pickaxe", 1), item("iron_pickaxe", 1)));
        assertEquals(java.util.Set.of("log"), GrindSupplies.missing(asked, Map.of(), 0).keySet());
        assertFalse(GrindSupplies.missing(asked, Map.of(), 2).containsKey("diamond"));
        assertTrue(GrindSupplies.missing(asked, Map.of(), 3).containsKey("diamond"));
    }

    @Test void aHouseIsCountedAsWhatItIsBuiltOf() {
        Map<String, Integer> asked = GrindSupplies.asked(List.of(new SurvivalProgression.Goal(SurvivalProgression.Kind.HOUSE, "starter house", 1)));
        assertEquals(SurvivalBlueprint.materials(false).get("cobblestone"), asked.get("cobblestone"));
        assertTrue(asked.keySet().stream().noneMatch(item -> item.endsWith("_door")), "which wood the door is of is not known yet");
    }

    @Test void everyStageOfACampaignCoversOnlyGoalsAfterIt() {
        for (SurvivalProgression.Tier tier : SurvivalProgression.Tier.values()) {
            List<SurvivalProgression.Goal> goals = SurvivalProgression.goals(tier);
            for (int i = 0; i < goals.size(); i++) {
                if (goals.get(i).kind() != SurvivalProgression.Kind.SUPPLY) continue;
                List<SurvivalProgression.Goal> covered = goals.subList(i + 1, i + 1 + goals.get(i).count());
                assertFalse(covered.isEmpty());
                assertDoesNotThrow(() -> GrindSupplies.missing(GrindSupplies.asked(covered), Map.of(), 4));
            }
        }
    }

    @Test void theScreenListsEveryGoalOnceAndByName() {
        List<String> all = GrindBook.all();
        assertEquals(all.size(), all.stream().distinct().count());
        assertTrue(all.containsAll(GrindBook.recipes().keySet()));
        assertTrue(all.stream().allMatch(GrindBook::knows));
        assertEquals("Iron pickaxe", GrindBook.title("iron_pickaxe"));
    }
}
