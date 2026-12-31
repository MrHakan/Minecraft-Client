package me.mrhakan.agalarhack.services;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SurvivalProgressionTest {
    @Test void everyItemMilestoneHasAnExecutablePrerequisiteChain() {
        for (SurvivalProgression.Tier tier : SurvivalProgression.Tier.values())
            for (var goal : SurvivalProgression.goals(tier)) if (goal.kind() == SurvivalProgression.Kind.ITEM) {
                assertTrue(GrindBook.knows(goal.item()), goal.item());
                assertDoesNotThrow(() -> GrindExecutionPlan.plan(goal.item(), goal.count(), Map.of(), false, false), goal.item());
            }
    }
    @Test void progressionStopsAtTheSelectedTierAndPlacesShelterBeforeDiamondAndNether() {
        List<SurvivalProgression.Goal> iron = SurvivalProgression.goals(SurvivalProgression.Tier.IRON);
        assertTrue(iron.stream().noneMatch(g -> g.item().startsWith("diamond") || g.item().startsWith("netherite")));
        List<SurvivalProgression.Goal> diamond = SurvivalProgression.goals(SurvivalProgression.Tier.DIAMOND);
        int house = find(diamond, "starter house"), pick = find(diamond, "diamond_pickaxe");
        assertTrue(house > 0 && house < pick);
        assertTrue(diamond.stream().noneMatch(g -> g.kind() == SurvivalProgression.Kind.NETHER));
        var max = SurvivalProgression.goals(SurvivalProgression.Tier.MAX);
        assertTrue(find(max, "diamond_pickaxe") < find(max, "Nether portal"));
        assertTrue(find(max, "enter Nether") < find(max, "ancient_debris"));
        assertTrue(find(max, "return home") < find(max, "netherite_helmet"));
    }
    @Test void diamondRequiresIronAndObsidianRequiresDiamondBeforeGathering() {
        for (String resource : List.of("diamond", "obsidian", "ancient_debris")) {
            var plan = GrindExecutionPlan.plan(resource, 1, Map.of(), false, false);
            String tool = resource.equals("diamond") ? "iron_pickaxe" : "diamond_pickaxe";
            int craft = -1, gather = -1;
            for (int i = 0; i < plan.size(); i++) {
                if (plan.get(i).item().equals(tool) && plan.get(i).action() == GrindExecutionPlan.Action.CRAFT) craft = i;
                if (plan.get(i).item().equals(resource) && plan.get(i).action() == GrindExecutionPlan.Action.GATHER) gather = i;
            }
            assertTrue(craft >= 0 && craft < gather, plan.toString());
        }
        assertEquals(3, GrindExecutionPlan.pickaxeTier("iron_pickaxe"));
        assertEquals(4, GrindExecutionPlan.pickaxeTier("diamond_pickaxe"));
    }
    @Test void netheriteUsesASmithingActionAfterItsIngredientsAndStation() {
        var plan = GrindExecutionPlan.plan("netherite_helmet", 1,
                Map.of("diamond_helmet", 1, "netherite_ingot", 1, "netherite_upgrade_smithing_template", 1), true, true);
        assertEquals(GrindExecutionPlan.Action.SMITH, plan.getLast().action());
        assertTrue(plan.stream().anyMatch(s -> s.item().equals("smithing_table")));
        assertTrue(plan.stream().noneMatch(s -> s.action() == GrindExecutionPlan.Action.CRAFT && s.item().equals("netherite_helmet")));
    }
    @Test void houseHasNoOverlappingPlacementsAndKeepsTheDoorAndChestLidsClear() {
        for (boolean expanded : List.of(false, true)) {
            var blueprint = SurvivalBlueprint.house(expanded);
            HashSet<String> occupied = new HashSet<>();
            for (var p : blueprint) assertTrue(occupied.add(p.x() + ":" + p.y() + ":" + p.z()), p.toString());
            var door = blueprint.stream().filter(p -> p.item().equals("oak_door")).findFirst().orElseThrow();
            assertFalse(occupied.contains(door.x() + ":2:" + door.z()));
            for (var p : blueprint) if (p.item().equals("chest")) assertFalse(occupied.contains(p.x() + ":2:" + p.z()));
            assertEquals(blueprint.size(), SurvivalBlueprint.materials(expanded).values().stream().mapToInt(Integer::intValue).sum());
            assertEquals(expanded ? 3 : 1, blueprint.stream().filter(p -> p.item().equals("chest")).count());
        }
    }
    @Test void portalHasContinuousSupportsAndEmptyInterior() {
        var portal = SurvivalBlueprint.portal();
        assertEquals(14, portal.size());
        HashSet<String> placed = new HashSet<>();
        for (var p : portal) {
            assertTrue(p.y() == 0 || placed.contains((p.x()-1) + ":" + p.y())
                    || placed.contains(p.x() + ":" + (p.y()-1)), p.toString());
            assertFalse((p.x() == 1 || p.x() == 2) && p.y() > 0 && p.y() < 4);
            placed.add(p.x() + ":" + p.y());
        }
    }
    @Test void storageKeepsEquipmentTemplatesFoodAndUsefulBuildingSupplies() {
        assertEquals(Integer.MAX_VALUE, GrindStoragePolicy.reserve("netherite_pickaxe"));
        assertEquals(Integer.MAX_VALUE, GrindStoragePolicy.reserve("netherite_upgrade_smithing_template"));
        assertEquals(24, GrindStoragePolicy.reserve("cooked_beef"));
        assertEquals(32, GrindStoragePolicy.reserve("cobblestone"));
        assertEquals(0, GrindStoragePolicy.category("planks"));
        assertEquals(1, GrindStoragePolicy.category("diamond"));
        assertEquals(2, GrindStoragePolicy.category("leather"));
    }
    @Test void extendedStationLayoutsMapEveryPlayerSlotExactlyOnce() {
        for (var layout : List.of(InventoryTransfers.PlayerMenuLayout.CHEST,
                InventoryTransfers.PlayerMenuLayout.SMITHING, InventoryTransfers.PlayerMenuLayout.ENCHANTING)) {
            HashSet<Integer> slots = new HashSet<>();
            int start = switch(layout) { case CHEST -> 27; case SMITHING -> 4; default -> 2; };
            for (int i = 0; i < 36; i++) {
                int slot = InventoryTransfers.menuSlot(i, layout);
                assertTrue(slot >= start && slot < start + 36);
                assertTrue(slots.add(slot));
            }
        }
    }
    @Test void pressureStoragePreservesLargeGoalsAndTheirSharedIngredients() {
        var templates = GrindStoragePolicy.reservesFor("netherite_upgrade_smithing_template", 8);
        assertEquals(8, templates.get("netherite_upgrade_smithing_template"));
        var shelves = GrindStoragePolicy.reservesFor("bookshelf", 15);
        assertEquals(15, shelves.get("bookshelf"));
        assertEquals(45, shelves.get("book"));
        assertEquals(90, shelves.get("planks"));
        assertEquals(135, shelves.get("sugar_cane"));
        assertEquals(49, GrindStoragePolicy.reservesFor("diamond", 49).get("diamond"));
    }
    @Test void pressureReservesReleaseConsumedMilestonesAndCountEquipCompanionsOnce() {
        var debris = new SurvivalProgression.Goal(SurvivalProgression.Kind.ITEM, "ancient_debris", 32);
        var boots = new SurvivalProgression.Goal(SurvivalProgression.Kind.ITEM, "netherite_boots", 1);
        var pickaxe = new SurvivalProgression.Goal(SurvivalProgression.Kind.ITEM, "netherite_pickaxe", 1);
        var tasks = List.of(debris, debris, boots, boots, pickaxe, pickaxe);
        // Each individual recipe reserves an eight-item furnace batch, including its leftovers.
        assertEquals(16, GrindStoragePolicy.remainingReserves(tasks, 2, goal -> false).get("ancient_debris"));
        assertEquals(8, GrindStoragePolicy.remainingReserves(tasks, 2, goal -> goal.equals(boots)).get("ancient_debris"));
        assertTrue(GrindStoragePolicy.remainingReserves(tasks, 6, goal -> false).isEmpty());
    }
    // ---------------------------------------------------------------- what is left of a campaign

    /** A campaign somewhere along the way: what is carried, what lies in its chests, and what it has built. */
    private static class Along implements SurvivalProgression.Progress {
        final Map<String, Integer> carried = new java.util.HashMap<>(), stored = new java.util.HashMap<>();
        final java.util.Set<SurvivalProgression.Kind> standing = java.util.EnumSet.noneOf(SurvivalProgression.Kind.class);
        final java.util.Set<SurvivalProgression.Goal> reached = new HashSet<>();
        int enchanted;

        Along with(String item, int count) { carried.merge(item, count, Integer::sum); return this; }
        Along gear(String material, String... pieces) { for (String piece : pieces) with(material + "_" + piece, 1); return this; }
        /** Everything up to this goal has been done once. */
        Along after(List<SurvivalProgression.Goal> goals, String item) {
            for (var goal : goals.subList(0, find(goals, item) + 1)) { reached.add(goal); standing.add(goal.kind()); }
            return this;
        }
        @Override public int carried(String item) { return carried.getOrDefault(item, 0); }
        @Override public int stored(String item) { return stored.getOrDefault(item, 0); }
        @Override public int meals() { return carried("bread"); }
        @Override public boolean has(SurvivalProgression.Goal gear) {
            int cut = gear.item().indexOf('_');
            List<String> metals = List.of("wooden", "stone", "iron", "diamond", "netherite");
            int metal = cut < 0 ? -1 : metals.indexOf(gear.item().substring(0, cut));
            return carried(gear.item()) > 0 || metal >= 0 && metals.subList(metal + 1, metals.size()).stream().anyMatch(better -> carried(better + gear.item().substring(cut)) > 0);
        }
        @Override public int enchanted() { return enchanted; }
        @Override public boolean reached(SurvivalProgression.Goal goal) { return reached.contains(goal); }
        @Override public boolean lit() { return standing.contains(SurvivalProgression.Kind.PORTAL); }
        @Override public Map<String, Integer> lacking(SurvivalProgression.Goal building) {
            if (reached.contains(building)) return Map.of();
            return switch (building.kind()) {
                case HOUSE -> SurvivalBlueprint.materials(building.count() > 1);
                case PORTAL -> Map.of("obsidian", 14);
                default -> Map.of("enchanting_table", 1, "bookshelf", 15);
            };
        }
    }

    private static final List<SurvivalProgression.Goal> MAX = SurvivalProgression.goals(SurvivalProgression.Tier.MAX);
    private static final String[] PIECES = { "helmet", "chestplate", "leggings", "boots", "sword", "axe", "shovel", "pickaxe" };

    private static Map<String, Integer> left(Along along) {
        Map<String, Integer> left = new java.util.LinkedHashMap<>();
        for (var goal : SurvivalProgression.left(MAX, along)) if (goal.count() > 0) left.merge(goal.item(), goal.count(), Integer::sum);
        return left;
    }

    @Test void aCampaignThatBeginsHasEverythingLeft() {
        assertEquals(MAX, SurvivalProgression.left(MAX, new Along()));
        for (var tier : SurvivalProgression.Tier.values()) assertEquals(SurvivalProgression.goals(tier), SurvivalProgression.left(SurvivalProgression.goals(tier), new Along()));
    }

    /** Killed in the Nether and with everything got back: nothing is left to do at home before the work goes on here. */
    @Test void afterADeathInTheNetherItGoesOnInTheNether() {
        Along along = new Along().after(MAX, "enter Nether").gear("diamond", PIECES).with("shield", 1).with("diamond", 49).with("bread", 9).with("ancient_debris", 5);
        var left = left(along);
        assertEquals(List.of("diamond", "enter Nether", "ancient_debris", "netherite_upgrade_smithing_template", "return home"), List.copyOf(left.keySet()).subList(0, 5));
        assertEquals(32, left.get("ancient_debris"));
    }

    /** The bucket, the torches and the food are not worth a way home, but armour and the diamonds for the templates are. */
    @Test void whatWasLostForGoodIsMadeAgainAndNothingElse() {
        Along along = new Along().after(MAX, "enter Nether").gear("diamond", "helmet", "leggings", "boots", "sword", "axe", "shovel", "pickaxe").with("bread", 2);
        var left = left(along);
        assertEquals(1, left.get("diamond_chestplate"));
        assertEquals(1, left.get("shield"));
        assertEquals(49, left.get("diamond"));
        for (String done : List.of("bucket", "torch", "food reserve", "starter house", "storage annex", "sorted storage", "obsidian", "flint_and_steel", "Nether portal", "diamond_helmet"))
            assertFalse(left.containsKey(done), done);
        // With nothing to eat at all it is time for more.
        along.carried.remove("bread");
        assertTrue(left(along).containsKey("food reserve"));
    }

    @Test void whatHasGoneIntoTheGearIsNotDugUpAgain() {
        Along along = new Along().after(MAX, "sorted storage").gear("netherite", "helmet", "chestplate", "leggings").gear("diamond", "boots", "sword", "axe", "shovel", "pickaxe").with("shield", 1);
        var left = left(along);
        assertEquals(24, left.get("ancient_debris"), "five pieces take twenty, and a furnace takes them by eights");
        assertEquals(24, left.get("raw_gold"));
        assertEquals(5, left.get("netherite_upgrade_smithing_template"));
        assertEquals(28, left.get("diamond"), "four copies of the first one");
        // Scrap and ingots were debris once, and so was what lies in the chests.
        along.with("netherite_scrap", 4).with("netherite_ingot", 2);
        along.stored.put("ancient_debris", 8);
        assertFalse(left(along).containsKey("ancient_debris"));
        assertEquals(16, left(along).get("raw_gold"));
        along.with("netherite_upgrade_smithing_template", 5);
        assertFalse(left(along).containsKey("diamond"));
        assertFalse(left(along).containsKey("enter Nether"), "with the templates and the debris at home there is nothing to go there for");
        assertFalse(left(along).containsKey("Nether portal"));
    }

    @Test void inFullNetheriteThereIsOnlyTheEnchantingLeft() {
        Along along = new Along().after(MAX, "sorted storage").gear("netherite", PIECES).with("shield", 1).with("bread", 3);
        along.enchanted = 3;
        var left = left(along);
        assertEquals(List.of("return home", "enchanting_table", "bookshelf", "lapis_lazuli", "level 30 equipment enchants"), List.copyOf(left.keySet()));
        assertEquals(15, left.get("lapis_lazuli"));
        along.enchanted = 8;
        along.after(MAX, "level 30 equipment enchants");
        assertEquals(java.util.Set.of("return home"), left(along).keySet());
    }

    /** What a portal is there for counts, and not that it is on the list. With part of the frame standing the rest is enough. */
    @Test void thePortalIsBuiltFromWhatIsMissing() {
        Along along = new Along() {
            @Override public Map<String, Integer> lacking(SurvivalProgression.Goal building) { return building.kind() == SurvivalProgression.Kind.PORTAL ? Map.of("obsidian", 5) : super.lacking(building); }
        }.after(MAX, "sorted storage").gear("diamond", PIECES);
        assertEquals(9, left(along).get("obsidian"), "five for the frame and four for the table");
        along.standing.add(SurvivalProgression.Kind.PORTAL);
        assertFalse(left(along).containsKey("flint_and_steel"));
        assertFalse(left(along).containsKey("obsidian"));
    }

    @Test void aStageWithNothingLeftInItNeedsNoSupplies() {
        Along along = new Along().after(MAX, "sorted storage").gear("diamond", PIECES).with("shield", 1).with("bread", 5);
        assertTrue(left(along).keySet().stream().noneMatch(item -> item.startsWith("the ") || item.equals("stone tools")), () -> left(along).toString());
        along.carried.remove("diamond_boots");
        assertTrue(left(along).containsKey("the diamond age"));
    }

    @Test void whatIsHardToFindIsWorthALongWayBack() {
        assertEquals(0, GrindStoragePolicy.worthWalking(Map.of("cobblestone", 64)));
        assertTrue(GrindStoragePolicy.worthWalking(Map.of("diamond", 16)) >= 500);
    }

    private static int find(List<SurvivalProgression.Goal> goals, String item) {
        for (int i = 0; i < goals.size(); i++) if (goals.get(i).item().equals(item)) return i;
        return -1;
    }
}
