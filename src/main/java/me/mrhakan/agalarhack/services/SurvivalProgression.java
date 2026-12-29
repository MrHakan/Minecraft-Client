package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Milestones are ordered, but each item goal is recompiled from live inventory at execution time. */
public final class SurvivalProgression {
    private SurvivalProgression() { }
    public enum Tier { IRON, DIAMOND, MAX;
        public static Tier parse(String value) { return valueOf(value.toUpperCase(Locale.ROOT)); }
    }
    public enum Kind {
        ITEM,
        /** Gather, in one go, the raw materials for the next {@code count} goals. */
        SUPPLY,
        FOOD, HOUSE, STORAGE, PORTAL, NETHER, OVERWORLD, ENCHANT }
    public record Goal(Kind kind, String item, int count) { }
    public static List<Goal> goals(Tier tier) {
        List<Goal> result = new ArrayList<>();
        int stage = begin(result, "the first tools");
        item(result, "wooden_pickaxe", 1);
        // Stone needs that pickaxe, so its trip comes after it, inside the first one.
        int stone = begin(result, "stone tools");
        item(result, "stone_pickaxe", 1); item(result, "stone_axe", 1); item(result, "stone_sword", 1);
        end(result, stone);
        end(result, stage);
        result.add(new Goal(Kind.FOOD, "food reserve", 8));
        // First of all, because a stone one is worn out before the iron for the rest is dug.
        item(result, "iron_pickaxe", 1);
        stage = begin(result, "the iron age");
        item(result, "shield", 1);
        gear(result, "iron"); item(result, "bucket", 1); item(result, "torch", 32);
        result.add(new Goal(Kind.HOUSE, "starter house", 1));
        end(result, stage);
        result.add(new Goal(Kind.STORAGE, "starter storage", 1));
        if (tier == Tier.IRON) return List.copyOf(result);
        stage = begin(result, "the diamond age");
        item(result, "diamond_pickaxe", 1); gear(result, "diamond");
        end(result, stage);
        result.add(new Goal(Kind.FOOD, "food reserve", 16));
        result.add(new Goal(Kind.HOUSE, "storage annex", 2));
        result.add(new Goal(Kind.STORAGE, "sorted storage", 3));
        if (tier == Tier.DIAMOND) return List.copyOf(result);
        item(result, "diamond", 49); // Seven copies of the first looted template, seven diamonds each.
        item(result, "obsidian", 18); item(result, "flint_and_steel", 1);
        result.add(new Goal(Kind.PORTAL, "Nether portal", 1));
        result.add(new Goal(Kind.NETHER, "enter Nether", 1));
        item(result, "ancient_debris", 32);
        // The first template is loot; subsequent copies use the vanilla duplication recipe.
        item(result, "netherite_upgrade_smithing_template", 8);
        result.add(new Goal(Kind.OVERWORLD, "return home", 1));
        item(result, "raw_gold", 32); gear(result, "netherite"); item(result, "netherite_pickaxe", 1);
        item(result, "enchanting_table", 1); item(result, "bookshelf", 15); item(result, "lapis_lazuli", 24);
        result.add(new Goal(Kind.ENCHANT, "level 30 equipment enchants", 1));
        return List.copyOf(result);
    }
    /** What a campaign has come to, as far as that says what is still to be done. */
    interface Progress {
        /** How many of an item are on the player, worn ones included, and how many lie in the campaign's own chests. */
        int carried(String item);
        int stored(String item);
        /** How many meals are carried. */
        int meals();
        /** Whether this piece of equipment is on the player, or a better one. */
        boolean has(Goal gear);
        /** Netherite pieces on the player that are enchanted already. */
        int enchanted();
        /** Whether this was done before, at this base. */
        boolean reached(Goal goal);
        /** What still has to be put down of a house, the portal or the enchanting area. Nothing once it stands. */
        java.util.Map<String, Integer> lacking(Goal building);
        /** Whether the portal is lit. */
        boolean lit();
    }

    private static final List<String> TEMPLATE_AND_DEBRIS = List.of("netherite_upgrade_smithing_template", "ancient_debris");

    /**
     * What is left of these goals, one for one, with a count of 0 where there is nothing left to do. A pile of diamonds is not
     * a goal in itself: what has gone into the gear it was for is not dug up a second time, and neither is a portal built for
     * debris that nobody needs any more. So this goes from the end to the beginning.
     */
    static List<Goal> left(List<Goal> goals, Progress at) {
        List<Goal> left = new ArrayList<>(goals);
        for (int i = goals.size() - 1; i >= 0; i--) {
            Goal goal = goals.get(i);
            int wanted = Math.min(goal.count(), wanted(goal, goals, i, left, at));
            if (wanted < goal.count()) left.set(i, new Goal(goal.kind(), goal.item(), Math.max(0, wanted)));
        }
        return List.copyOf(left);
    }

    private static int wanted(Goal goal, List<Goal> goals, int index, List<Goal> left, Progress at) {
        List<Goal> after = goals.subList(index + 1, goals.size()), open = left.subList(index + 1, left.size()).stream().filter(one -> one.count() > 0).toList();
        return switch (goal.kind()) {
            case SUPPLY -> left.subList(index + 1, index + 1 + goal.count()).stream().allMatch(one -> one.count() == 0) ? 0 : goal.count();
            // It is there to be eaten. Only when nothing is left of it is it time for another.
            case FOOD -> at.reached(goal) && at.meals() > 0 ? 0 : goal.count();
            case HOUSE -> at.lacking(goal).isEmpty() ? 0 : goal.count();
            case STORAGE -> at.reached(goal) ? 0 : goal.count();
            case PORTAL -> !throughThePortal(after, open, at) || at.lit() ? 0 : goal.count();
            case NETHER -> throughThePortal(after, open, at) ? goal.count() : 0;
            case OVERWORLD -> goal.count();
            case ENCHANT -> at.lacking(goal).isEmpty() && at.enchanted() >= netherite(goals).size() ? 0 : goal.count();
            case ITEM -> item(goal, goals, after, open, at);
        };
    }

    /** Whether anything is still wanted from the other side, or never was and the portal is there for its own sake. */
    private static boolean throughThePortal(List<Goal> after, List<Goal> open, Progress at) {
        return after.stream().noneMatch(one -> TEMPLATE_AND_DEBRIS.contains(one.item()))
                || open.stream().anyMatch(one -> TEMPLATE_AND_DEBRIS.contains(one.item()) && at.carried(one.item()) < one.count());
    }

    private static int item(Goal goal, List<Goal> goals, List<Goal> after, List<Goal> open, Progress at) {
        if (GrindStoragePolicy.equipment(goal.item())) {
            if (at.has(goal)) return 0;
            // For lighting the portal, and for nothing else.
            return goal.item().equals("flint_and_steel") && after.stream().anyMatch(one -> one.kind() == Kind.PORTAL) && open.stream().noneMatch(one -> one.kind() == Kind.PORTAL) ? 0 : goal.count();
        }
        List<Goal> pieces = netherite(after), unmade = netherite(open);
        Goal template = find(after, Kind.ITEM, "netherite_upgrade_smithing_template"), portal = find(after, Kind.PORTAL, null), enchanting = find(after, Kind.ENCHANT, null);
        int scrap = held(at, "netherite_scrap") + 4 * held(at, "netherite_ingot");
        switch (goal.item()) {
            // Four of each go into a piece, and a furnace takes no less than eight.
            case "ancient_debris" -> { if (!pieces.isEmpty()) return load(4 * unmade.size() - scrap) - at.stored(goal.item()); }
            case "raw_gold" -> { if (!pieces.isEmpty()) return load(4 * unmade.size() - held(at, "gold_ingot") - 4 * held(at, "netherite_ingot")); }
            case "netherite_upgrade_smithing_template" -> { if (!pieces.isEmpty()) return unmade.isEmpty() ? 0 : goal.count() - pieces.size() + unmade.size(); }
            // Seven for every copy of the template. The first one is found.
            case "diamond" -> { if (template != null) return 7 * (count(open, template) - Math.max(1, held(at, template.item()))); }
            case "obsidian" -> {
                if (portal != null) return count(open, portal) == 0 ? 0 : at.lacking(portal).getOrDefault("obsidian", 0)
                        + 4 * Math.max(0, count(open, find(after, Kind.ITEM, "enchanting_table")) - held(at, "enchanting_table"));
            }
            case "enchanting_table", "bookshelf" -> { if (enchanting != null) return at.lacking(enchanting).getOrDefault(goal.item(), 0); }
            case "lapis_lazuli" -> { if (enchanting != null && !netherite(goals).isEmpty()) return 3 * (netherite(goals).size() - at.enchanted()); }
            default -> { }
        }
        return at.reached(goal) ? 0 : goal.count();
    }

    private static List<Goal> netherite(List<Goal> goals) {
        return goals.stream().filter(goal -> goal.kind() == Kind.ITEM && goal.item().startsWith("netherite_") && GrindStoragePolicy.equipment(goal.item()) && !goal.item().contains("template")).toList();
    }
    private static Goal find(List<Goal> goals, Kind kind, String item) {
        return goals.stream().filter(goal -> goal.kind() == kind && (item == null || goal.item().equals(item))).findFirst().orElse(null);
    }
    /** How many are still wanted of a goal that comes later. */
    private static int count(List<Goal> open, Goal goal) { return goal == null ? 0 : open.stream().filter(one -> one.kind() == goal.kind() && one.item().equals(goal.item())).mapToInt(Goal::count).findFirst().orElse(0); }
    private static int held(Progress at, String item) { return at.carried(item) + at.stored(item); }
    private static int load(int wanted) { return Math.ceilDiv(Math.max(0, wanted), 8) * 8; }

    /** What a goal is called on screen. */
    static String title(Goal goal) {
        return switch (goal.kind()) {
            case SUPPLY -> "Supplies for " + goal.item();
            case FOOD -> "Food, " + goal.count();
            case ITEM -> GrindBook.title(goal.item()) + (goal.count() > 1 ? ", " + goal.count() : "");
            default -> Character.toUpperCase(goal.item().charAt(0)) + goal.item().substring(1);
        };
    }
    private static int begin(List<Goal> result, String stage) { result.add(new Goal(Kind.SUPPLY, stage, 0)); return result.size() - 1; }
    private static void end(List<Goal> result, int stage) { result.set(stage, new Goal(Kind.SUPPLY, result.get(stage).item(), result.size() - stage - 1)); }
    private static void item(List<Goal> result, String item, int count) { result.add(new Goal(Kind.ITEM, item, count)); }
    private static void gear(List<Goal> result, String material) {
        for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots", "sword", "axe", "shovel"})
            item(result, material + "_" + piece, 1);
    }
}
