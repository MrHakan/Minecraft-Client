package me.mrhakan.agalarhack.services.nav;

import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OreNamesTest {
    private static final Set<String> ALL = Set.of("diamond_ore", "deepslate_diamond_ore", "diamond_block", "iron_ore", "deepslate_iron_ore",
            "oak_log", "birch_log", "stripped_oak_log", "warped_stem", "stone", "deepslate", "nether_quartz_ore", "ancient_debris", "lapis_ore", "deepslate_lapis_ore");

    @Test void anOreIsFoundByWhatItGives() {
        assertEquals(Set.of("diamond_ore", "deepslate_diamond_ore"), OreNames.blocks("diamond", ALL));
        assertEquals(Set.of("iron_ore", "deepslate_iron_ore"), OreNames.blocks("raw_iron", ALL));
        assertEquals(Set.of("nether_quartz_ore"), OreNames.blocks("quartz", ALL));
        assertEquals(Set.of("lapis_ore", "deepslate_lapis_ore"), OreNames.blocks("lapis_lazuli", ALL));
    }

    @Test void anExactNameMeansThatBlock() {
        assertEquals(Set.of("diamond_block"), OreNames.blocks("minecraft:diamond_block", ALL));
        assertEquals(Set.of("stone"), OreNames.blocks("Stone", ALL));
        assertEquals(Set.of("ancient_debris"), OreNames.blocks("debris", ALL));
    }

    @Test void logMeansEveryTreeButNothingStripped() {
        assertEquals(Set.of("oak_log", "birch_log", "warped_stem"), OreNames.blocks("wood", ALL));
    }

    @Test void anUnknownNameIsNothing() { assertTrue(OreNames.blocks("dimond", ALL).isEmpty()); }

    @Test void dropsCoverBothTheBlockAndWhatItIsDugFor() {
        assertEquals(Set.of("deepslate_diamond_ore", "diamond"), OreNames.drops("deepslate_diamond_ore"));
        assertEquals(Set.of("deepslate", "cobbled_deepslate"), OreNames.drops("deepslate"));
        assertEquals(Set.of("oak_log"), OreNames.drops("oak_log"));
    }
}
