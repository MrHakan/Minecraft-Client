package me.mrhakan.agalarhack.services;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

/** Three single chests: building materials, minerals, and other surplus. Keep usable supplies carried. */
public final class GrindStoragePolicy {
    private GrindStoragePolicy() { }
    public static int category(String item) {
        if (item.equals("log") || item.equals("planks") || item.equals("cobblestone") || item.equals("netherrack")) return 0;
        if (item.contains("ingot") || item.contains("scrap") || item.equals("diamond") || item.equals("coal")
                || item.startsWith("raw_") || item.equals("lapis_lazuli") || item.equals("ancient_debris")) return 1;
        return 2;
    }
    /** Things a campaign never needs, so the first to go when there is no room. */
    static boolean worthless(String item) {
        return Set.of("dirt", "coarse_dirt", "gravel", "sand", "red_sand", "andesite", "diorite", "granite", "tuff", "calcite", "clay_ball",
                "rotten_flesh", "spider_eye", "bone", "string", "gunpowder", "wheat_seeds", "beetroot_seeds", "stick", "feather", "white_wool",
                "poisonous_potato", "bowl", "glass_bottle", "arrow", "raw_copper", "redstone", "leaf_litter", "moss_block", "pointed_dripstone", "dripstone_block", "mud").contains(item)
                || item.endsWith("_sapling") || item.endsWith("_wool") || item.endsWith("_dye") || item.endsWith("_leaves");
    }
    private static final java.util.List<String> METALS = java.util.List.of("wooden", "stone", "iron", "diamond", "netherite");

    /** A tool of which there is a better one in the same pack. */
    static boolean outclassed(String item, Set<String> carried) {
        int cut = item.indexOf('_');
        int metal = cut < 0 ? -1 : METALS.indexOf(item.substring(0, cut));
        if (metal < 0 || !Set.of("_pickaxe", "_axe", "_shovel", "_sword", "_hoe").contains(item.substring(cut))) return false;
        return METALS.subList(metal + 1, METALS.size()).stream().anyMatch(better -> carried.contains(better + item.substring(cut)));
    }

    /** What is worn or worked with, and lasts. */
    static boolean equipment(String item) {
        return item.endsWith("_pickaxe") || item.endsWith("_axe") || item.endsWith("_shovel") || item.endsWith("_sword")
                || item.endsWith("_helmet") || item.endsWith("_chestplate") || item.endsWith("_leggings") || item.endsWith("_boots")
                || item.equals("shield") || item.equals("flint_and_steel");
    }

    public static int reserve(String item) {
        if (equipment(item) || item.contains("bucket") || item.contains("template")) return Integer.MAX_VALUE;
        if (GrindBook.food(item)) return 24;
        return switch (item) {
            case "log", "planks", "cobblestone", "torch" -> 32;
            case "coal", "iron_ingot", "diamond", "lapis_lazuli" -> 16;
            case "crafting_table", "furnace", "chest" -> 1;
            default -> 8;
        };
    }
    /** How many blocks these are worth walking back for rather than getting new ones. A diamond takes longer to find than a piece of iron. */
    static int worthWalking(Map<String, Integer> items) {
        int blocks = 0;
        for (var entry : items.entrySet()) blocks += entry.getValue() * switch (entry.getKey()) {
            case "netherite_ingot" -> 256;
            case "ancient_debris", "netherite_scrap", "diamond", "obsidian", "gold_ingot", "raw_gold" -> 32;
            case "bookshelf", "book", "leather", "lapis_lazuli", "iron_ingot", "raw_iron" -> 8;
            default -> 0;
        };
        return Math.min(blocks, 1000);
    }
    /** Retain the current goal's recipe chain during an inventory-pressure trip. */
    public static Map<String, Integer> reservesFor(String item, int count) {
        Map<String, Integer> result = new LinkedHashMap<>();
        retain(item, count, result, new HashSet<>());
        return Map.copyOf(result);
    }
    /** Completed milestones may have consumed their stock; they must not reserve it again. */
    public static Map<String, Integer> remainingReserves(java.util.List<SurvivalProgression.Goal> taskGoals,
            int completed, java.util.function.Predicate<SurvivalProgression.Goal> satisfied) {
        Map<String, Integer> result = new LinkedHashMap<>();
        var remaining = taskGoals.subList(Math.min(completed, taskGoals.size()), taskGoals.size());
        for (var goal : new java.util.LinkedHashSet<>(remaining)) {
            if (goal.kind() != SurvivalProgression.Kind.ITEM || satisfied.test(goal)) continue;
            reservesFor(goal.item(), goal.count()).forEach((item, count) -> result.merge(item, count, Integer::sum));
        }
        return result;
    }
    private static void retain(String item, int count, Map<String, Integer> result, Set<String> visiting) {
        result.merge(item, count, Integer::sum);
        var recipe = GrindBook.recipes().get(item);
        if (recipe == null || !visiting.add(item)) return;
        int batches = (count + recipe.yield() - 1) / recipe.yield();
        recipe.ingredients().forEach((ingredient, amount) -> retain(ingredient, amount * batches, result, visiting));
        visiting.remove(item);
    }
}
