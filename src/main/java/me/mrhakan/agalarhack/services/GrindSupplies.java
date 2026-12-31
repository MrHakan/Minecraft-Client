package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One shopping list for a whole stage.
 *
 * <p>Working through a stage item by item means a trip to the trees for every stick. Counted together,
 * the same goals come to so many logs, so much stone and so much ore, and that is one trip each. The
 * counting is {@link CraftingPlan}'s own, over a recipe that asks for everything at once, so spare planks
 * from one craft still go into the next.
 */
final class GrindSupplies {
    private GrindSupplies() { }

    private static final String STAGE = "a whole stage";
    /** Gathered in this order: what the next one is dug with comes first. */
    private static final List<String> ORDER = List.of(GrindBook.LOG, GrindBook.COBBLESTONE, GrindBook.COAL, GrindBook.RAW_IRON, "raw_gold", "lapis_lazuli", "diamond", "obsidian");

    /**
     * What is still to be gathered for all of these goals.
     *
     * @param tier the best pickaxe there is to gather with; what needs a better one is left for later
     * @return raw item to how many more are needed, in the order to get them
     */
    static Map<String, Integer> missing(Map<String, Integer> goals, Map<String, Integer> have, int tier) {
        if (goals.isEmpty()) return Map.of();
        Map<String, CraftingPlan.Recipe> book = new LinkedHashMap<>(GrindBook.recipes());
        book.put(STAGE, new CraftingPlan.Recipe(STAGE, 1, goals, false));
        List<Map.Entry<String, Integer>> raw = new ArrayList<>();
        for (CraftingPlan.Step step : CraftingPlan.plan(STAGE, 1, have, book)) {
            if (step.kind() == CraftingPlan.Kind.GATHER && gatherable(step.item(), tier)) raw.add(Map.entry(step.item(), step.count()));
        }
        raw.sort(Comparator.comparingInt(entry -> ORDER.indexOf(entry.getKey())));
        Map<String, Integer> result = new LinkedHashMap<>();
        raw.forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return result;
    }

    /** Meat, leather and loot are not dug up; their own goals see to them. */
    private static boolean gatherable(String item, int tier) { return ORDER.contains(item) && GrindExecutionPlan.toolTierFor(item) <= tier; }

    /** The items a run of goals asks for, buildings counted as what they are built of. */
    static Map<String, Integer> asked(List<SurvivalProgression.Goal> goals) { return asked(goals, house -> SurvivalBlueprint.materials(house.count() > 1)); }

    /** @param lacking what a house still has to be built of */
    static Map<String, Integer> asked(List<SurvivalProgression.Goal> goals, java.util.function.Function<SurvivalProgression.Goal, Map<String, Integer>> lacking) {
        Map<String, Integer> asked = new LinkedHashMap<>();
        for (SurvivalProgression.Goal goal : goals) {
            if (goal.kind() == SurvivalProgression.Kind.ITEM) asked.merge(goal.item(), goal.count(), Integer::sum);
            if (goal.kind() == SurvivalProgression.Kind.HOUSE) lacking.apply(goal).forEach((item, count) -> {
                // Which wood the door is of is settled when it is made, by what there is.
                if (item.endsWith("_door")) asked.merge(GrindBook.PLANKS, 8, Integer::sum);
                else asked.merge(item, count, Integer::sum);
            });
        }
        // No recipe asks for the stations its things are made at, and making things on the road needs them along.
        if (!asked.isEmpty()) asked.merge(GrindBook.CRAFTING_TABLE, 1, Math::max);
        if (asked.keySet().stream().anyMatch(item -> GrindStoragePolicy.reservesFor(item, 1).containsKey(GrindBook.IRON_INGOT))) asked.merge(GrindBook.FURNACE, 1, Math::max);
        return asked;
    }
}
