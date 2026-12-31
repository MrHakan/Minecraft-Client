package me.mrhakan.agalarhack.services;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The mapping from real item ids onto the names the planner counts, and the book it plans against. */
class GrindBookTest {

    @Test void everyWoodVariantCountsAsTheSameLog() {
        for (String id : List.of("minecraft:oak_log", "minecraft:birch_log", "spruce_log",
                "minecraft:stripped_acacia_log", "minecraft:crimson_stem", "minecraft:warped_hyphae",
                "minecraft:oak_wood")) {
            assertEquals(GrindBook.LOG, GrindBook.generic(id), id + " did not count as a log");
        }
    }

    @Test void everyPlankVariantCountsAsPlanks() {
        for (String id : List.of("minecraft:oak_planks", "jungle_planks", "minecraft:bamboo_planks")) {
            assertEquals(GrindBook.PLANKS, GrindBook.generic(id), id + " did not count as planks");
        }
    }

    @Test void charcoalBurnsLikeCoal() {
        assertEquals(GrindBook.COAL, GrindBook.generic("minecraft:charcoal"));
        assertEquals(GrindBook.COAL, GrindBook.generic("minecraft:coal"));
    }

    @Test void toolsAndFurnacesAreMadeOfBlackstoneToo() {
        assertEquals(GrindBook.COBBLESTONE, GrindBook.generic("minecraft:blackstone"));
        assertEquals("polished_blackstone", GrindBook.generic("minecraft:polished_blackstone"));
    }

    @Test void nobodyLooksForDiamondsInTheNether() {
        for (String raw : List.of("diamond", "raw_iron", "coal", "obsidian", "beef", "wheat", "lapis_lazuli", "raw_gold", "oak_log")) {
            assertEquals(GrindBook.Realm.OVERWORLD, GrindBook.whereFor(raw, GrindBook.Realm.NETHER, false), raw);
            assertNull(GrindBook.whereFor(raw, GrindBook.Realm.OVERWORLD, false), raw);
        }
        for (String raw : List.of("ancient_debris", "netherrack", "netherite_upgrade_smithing_template")) {
            assertEquals(GrindBook.Realm.NETHER, GrindBook.whereFor(raw, GrindBook.Realm.OVERWORLD, true), raw);
            assertNull(GrindBook.whereFor(raw, GrindBook.Realm.NETHER, true), raw);
        }
    }

    /** There are stems, gravel and blackstone there. Whoever has a way home is quicker with trees and stone all the same. */
    @Test void woodAndStoneAreFoundInTheNetherByThoseWhoHaveTo() {
        for (String raw : List.of(GrindBook.LOG, GrindBook.COBBLESTONE, "flint")) {
            assertNull(GrindBook.whereFor(raw, GrindBook.Realm.NETHER, false), raw);
            assertEquals(GrindBook.Realm.OVERWORLD, GrindBook.whereFor(raw, GrindBook.Realm.NETHER, true), raw);
        }
    }

    @Test void inAWorldNobodyKnowsThereMayBeAnything() {
        assertNull(GrindBook.whereFor("diamond", GrindBook.Realm.OTHER, true));
        assertNull(GrindBook.whereFor("ancient_debris", GrindBook.Realm.OTHER, true));
    }

    @Test void deepslateCobbleStillCountsAsCobblestone() {
        assertEquals(GrindBook.COBBLESTONE, GrindBook.generic("minecraft:cobbled_deepslate"));
    }

    /** An id the book has never heard of keeps its own name rather than being silently reclassified. */
    @Test void anUnknownItemKeepsItsOwnName() {
        assertEquals("diamond", GrindBook.generic("minecraft:diamond"));
        assertEquals("", GrindBook.generic(null));
    }

    @Test void aStonePickaxeResolvesToWoodAndStone() {
        var steps = CraftingPlan.plan(GrindBook.STONE_PICKAXE, 1, Map.of(), GrindBook.recipes());
        assertEquals(List.of(GrindBook.COBBLESTONE, GrindBook.LOG), CraftingPlan.gathered(steps));
        assertEquals(GrindBook.STONE_PICKAXE, steps.get(steps.size() - 1).item());
        assertTrue(steps.get(steps.size() - 1).needsTable(), "a pickaxe needs a crafting table");
    }

    /** The whole early game in one goal, which is the shape a real run asks for. */
    @Test void anIronPickaxeNeedsWoodStoneOreAndFuel() {
        var steps = CraftingPlan.plan(GrindBook.IRON_PICKAXE, 1, Map.of(), GrindBook.recipes());
        // Order follows the deterministic name ordering: the ingot's own ingredients (coal, raw
        // iron) resolve before the sticks, and the sticks pull in the wood.
        assertEquals(List.of(GrindBook.COAL, GrindBook.RAW_IRON, GrindBook.LOG),
                CraftingPlan.gathered(steps));
        assertEquals(GrindBook.IRON_PICKAXE, steps.get(steps.size() - 1).item());
    }

    @Test void woodAlreadyCarriedIsNotGatheredAgain() {
        var steps = CraftingPlan.plan(GrindBook.CRAFTING_TABLE, 1, Map.of(GrindBook.PLANKS, 4),
                GrindBook.recipes());
        assertEquals(List.of(), CraftingPlan.gathered(steps), "it already had the planks");
        assertEquals(1, steps.size());
    }

    /**
     * Fuel is charged per furnace load, not per ingot.
     *
     * <p>One coal burns for eight smelts. The book used to spend a coal on every ingot, which is
     * wrong by a factor of eight and gets worse the larger the goal: kitting out with iron asked for
     * over a stack of coal to smelt what an eighth of it covers. The scale is what makes it worth a
     * test - a single pickaxe hides the error inside a rounding-up, and only a real goal exposes it.
     */
    @Test void coalIsSpentPerFurnaceLoadNotPerIngot() {
        var steps = CraftingPlan.plan(GrindBook.IRON_INGOT, 64, Map.of(), GrindBook.recipes());
        var coal = steps.stream().filter(s -> s.item().equals(GrindBook.COAL)).findFirst().orElseThrow();
        assertEquals(8, coal.count(), "sixty-four ingots is eight furnace loads, so eight coal");
        var ore = steps.stream().filter(s -> s.item().equals(GrindBook.RAW_IRON)).findFirst().orElseThrow();
        assertEquals(64, ore.count(), "the ore is still one for one");
    }

    @Test void theBookRecognisesWhatItCanBeAskedFor() {
        assertTrue(GrindBook.knows(GrindBook.IRON_PICKAXE));
        assertTrue(GrindBook.knows(GrindBook.LOG), "a raw material is a legitimate goal on its own");
        assertFalse(GrindBook.knows("elytra"));
        assertFalse(GrindBook.knows(null));
    }
}
