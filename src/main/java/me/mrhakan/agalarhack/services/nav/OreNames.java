package me.mrhakan.agalarhack.services.nav;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** What a player means by the name of something to dig, and what comes out of it. Works on registry names alone. */
public final class OreNames {
    private OreNames() { }

    private static final Map<String, String> DROPS = Map.ofEntries(
            Map.entry("coal_ore", "coal"), Map.entry("iron_ore", "raw_iron"), Map.entry("copper_ore", "raw_copper"),
            Map.entry("gold_ore", "raw_gold"), Map.entry("diamond_ore", "diamond"), Map.entry("emerald_ore", "emerald"),
            Map.entry("lapis_ore", "lapis_lazuli"), Map.entry("redstone_ore", "redstone"), Map.entry("nether_quartz_ore", "quartz"),
            Map.entry("nether_gold_ore", "gold_nugget"), Map.entry("stone", "cobblestone"), Map.entry("deepslate", "cobbled_deepslate"),
            Map.entry("grass_block", "dirt"), Map.entry("clay", "clay_ball"), Map.entry("glowstone", "glowstone_dust"),
            Map.entry("gravel", "flint"), Map.entry("amethyst_cluster", "amethyst_shard"), Map.entry("melon", "melon_slice"),
            Map.entry("snow_block", "snowball"));
    private static final Map<String, String> NICKNAMES = Map.of("lapis_lazuli", "lapis", "quartz", "nether_quartz", "raw_iron", "iron",
            "raw_gold", "gold", "raw_copper", "copper", "debris", "ancient_debris", "wood", "log", "logs", "log");

    /** Every block a name stands for, out of all the blocks there are. Empty when it stands for none. */
    public static Set<String> blocks(String name, Set<String> all) {
        String wanted = name.toLowerCase(java.util.Locale.ROOT).replace("minecraft:", "");
        wanted = NICKNAMES.getOrDefault(wanted, wanted);
        Set<String> found = new LinkedHashSet<>();
        for (String candidate : new String[] { wanted, wanted + "_ore" }) {
            if (all.contains(candidate)) found.add(candidate);
            if (all.contains("deepslate_" + candidate) && candidate.endsWith("_ore")) found.add("deepslate_" + candidate);
        }
        if (wanted.equals("log")) for (String block : all) if (block.endsWith("_log") && !block.startsWith("stripped_") || block.equals("crimson_stem") || block.equals("warped_stem")) found.add(block);
        return found;
    }

    /** The items a block may leave behind: itself, or what it is usually dug for. */
    public static Set<String> drops(String block) {
        String plain = block.startsWith("deepslate_") ? block.substring("deepslate_".length()) : block;
        String drop = DROPS.get(plain);
        return drop == null ? Set.of(block) : Set.of(block, drop);
    }
}
