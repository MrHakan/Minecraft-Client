package me.mrhakan.agalarhack.services;

import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GrindStoragePolicyTest {
    @Test void aToolIsOutclassedByABetterOneOfItsKind() {
        Set<String> pack = Set.of("iron_pickaxe", "stone_pickaxe", "stone_axe", "cobblestone");
        assertTrue(GrindStoragePolicy.outclassed("wooden_pickaxe", pack));
        assertTrue(GrindStoragePolicy.outclassed("stone_pickaxe", pack));
        assertFalse(GrindStoragePolicy.outclassed("iron_pickaxe", pack));
        assertFalse(GrindStoragePolicy.outclassed("stone_axe", pack), "a better pickaxe is no better axe");
    }

    @Test void onlyToolsAreCompared() {
        Set<String> pack = Set.of("iron_pickaxe", "iron_ingot", "diamond_helmet");
        for (String item : new String[] { "stone", "iron_helmet", "iron_ingot", "wooden_slab", "stone_bricks", "crafting_table", "dirt" }) {
            assertFalse(GrindStoragePolicy.outclassed(item, pack), item);
        }
    }

    @Test void copperIsNotKeptForBeingAnOre() {
        assertTrue(GrindStoragePolicy.worthless("raw_copper"));
        assertFalse(GrindStoragePolicy.worthless("raw_iron"));
    }
}
