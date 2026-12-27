package me.mrhakan.agalarhack.skin;

import me.mrhakan.agalarhack.skin.Relief.Grain;

/** The world of the ELDEN RING theme: pale weathered stone, grass gone olive, trees that have turned gold, dark iron and old gilding. */
final class EldenWorld {
    private static final int[] STONE = { 0x17150F, 0x4A4538, 0x847B66, 0xB5AA8C, 0xE6DCBC }, SLATE = { 0x0D0D10, 0x2B2B2D, 0x4F4D4A, 0x7A7362, 0xB4A98C },
            EARTH = { 0x15100A, 0x3E2F1D, 0x6B5333, 0x97794D, 0xCBB080 }, WOOD = { 0x120C07, 0x3B2A1A, 0x6A4F31, 0x99784C, 0xCDB282 }, SAND = { 0x3A3020, 0x7D6C49, 0xB8A374, 0xDCCB9C, 0xF4E9C6 },
            STEEL = { 0x12110E, 0x45443F, 0x82807A, 0xBAB6A8, 0xF4EEDA }, GILT = { 0x1F1404, 0x5D4010, 0xA87A26, 0xDCB45A, 0xFFF0B8 }, OLIVE = { 0x1A1D10, 0x40451F, 0x727538, 0xA39C54, 0xD6CB8C },
            GOLD_LEAF = { 0x2E1E09, 0x744F18, 0xB98227, 0xE2AC40, 0xFBDF8C }, PALE_LEAF = { 0x1E1A12, 0x6E6650, 0xBAAC84, 0xF2E1AC, 0xFFF4CE }, BONE = { 0x120F0B, 0x40382B, 0x7C705A, 0xB6A98A, 0xE8DDBF },
            BLOOD = { 0x140403, 0x470F0B, 0x7F1E16, 0xB04A36, 0xE0A888 };

    static final WorldPaint PAINT = new WorldPaint(new Tone(OLIVE, 0.6f, 0.60f, 0.72f, 0.96f, 0), new Tone(GOLD_LEAF, 0.7f, 0.90f, 0.9f, 1.28f, 0),
            new Tone(new int[] { 0x0E1A1C, 0x24434A, 0x3F6A6C, 0x6E9890, 0xBFD0B8 }, 0.5f, 0.55f, 0.75f, 0.95f, 0), 0xFFEAB548, 0xFFB08F3C)
            // What tells the player something by its colour alone, and what is light rather than a thing.
            // And what others are painted with: the colours of trims are looked up by their exact numbers.
            .leave("^(font|gui|map|misc|mob_effect|palettes|effect|trims|environment)/|^entity/conduit/wind|^block/(debug|destroy_stage|structure_block|jigsaw|command_block|chain_command|repeating_command|barrier|light)|^item/(barrier|light|structure_void|debug|spawn_egg)|_spawn_egg|enchant")
            .rule("^particle/", Grain.SMOOTH, 0, 0, new Tone(PALE_LEAF, 0.3f, 0.25f, 0.95f, 1, 0))
            .rule("^painting/", Grain.CLOTH, 0.35f, 0.5f, new Tone(WOOD, 0.35f, 0.25f, 0.8f, 0.92f, 0.3f))
            // Water and fire flow; there is nothing on them for a light to catch.
            .rule("^block/(water|bubble)", Grain.SMOOTH, 0, 0, new Tone(PALE_LEAF, 0.25f, 0.25f, 0.8f, 0.92f, 0))
            .rule("^block/(lava|fire|campfire_fire|nether_portal|end_portal|end_gateway|magma)", Grain.SMOOTH, 0.25f, 0, new Tone(GILT, 0.3f, 0.35f, 1, 1, 0.1f))
            .rule("^block/soul_(fire|campfire_fire)", Grain.SMOOTH, 0, 0, new Tone(STEEL, 0.2f, 0.1f, 0.9f, 1, 0.1f))
            // Growing things.
            .rule("^block/grass_block_(top|side_overlay)$", Grain.LEAF, 0.45f, 0.5f, new Tone(PALE_LEAF, 0.4f, 0.3f, 0.8f, 1.04f, 0))
            .rule("^block/(grass_block_side|podzol|mycelium|dirt_path|farmland|crimson_nylium|warped_nylium)", Grain.EARTH, 0.75f, 0.8f, new Tone(EARTH, 0.6f, 0.5f, 0.85f, 1, 0.15f))
            .rule("^block/(cherry|flowering_azalea|azalea)_leaves|^block/(pink_petals|cherry_sapling)", Grain.LEAF, 0.7f, 0.8f, new Tone(GOLD_LEAF, 0.85f, 0.8f, 0.9f, 0.92f, 0.15f))
            .rule("^block/(birch|spruce)_leaves", Grain.LEAF, 0.7f, 0.8f, new Tone(PALE_LEAF, 0.6f, 0.5f, 1, 1.15f, 0.2f))
            .rule("leaves|vine|moss|azalea|leaf_litter", Grain.LEAF, 0.7f, 0.8f, new Tone(PALE_LEAF, 0.45f, 0.35f, 0.8f, 1.08f, 0.2f))
            .rule("^block/(short_grass|tall_grass|fern|large_fern|bush|short_dry_grass|tall_dry_grass|sugar_cane|seagrass|tall_seagrass|kelp|bamboo)", Grain.PLANT, 0.45f, 0.6f, new Tone(PALE_LEAF, 0.45f, 0.35f, 0.75f, 1.02f, 0.2f))
            .rule("dandelion|sunflower|wildflower|glow_berries|glow_lichen|torchflower", Grain.PLANT, 0.45f, 0.4f, new Tone(GOLD_LEAF, 0.4f, 0.35f, 1, 1.05f, 0.1f))
            .rule("poppy|rose|tulip|allium|orchid|bluet|daisy|cornflower|lily|peony|lilac|sapling|propagule|flower|petals|crop|wheat|carrot|potato|beetroot|stem_|stage|roots|sprouts|mushroom$|fungus|wart|cactus|dead_bush|berry|cocoa|pitcher|spore|eyeblossom|dripleaf",
                    Grain.PLANT, 0.45f, 0.5f, new Tone(OLIVE, 0.4f, 0.28f, 0.82f, 0.98f, 0.15f))
            // Metal and stones of worth, before the walls they are in.
            .rule("_ore$|ancient_debris|gilded_blackstone", Grain.STONE, 0.85f, 0.7f, new Tone(STONE, 0.72f, 0.08f, 1.08f, 1, 0.15f))
            .rule("gold|bell|clock|raw_copper|blaze|glowstone|honey|shroomlight|froglight|sea_lantern|redstone_lamp|lantern|torch|candle|beacon|totem|trial_key|sun", Grain.METAL, 0.7f, 0.5f, new Tone(GILT, 0.55f, 0.55f, 0.9f, 0.96f, 0.25f))
            .rule("diamond|emerald|lapis|amethyst|prismarine|echo|sculk|quartz_crystal|ender_pearl|ender_eye|experience|nautilus|heart_of", Grain.GEM, 0.75f, 0.6f, new Tone(STEEL, 0.35f, 0.18f, 0.88f, 0.98f, 0.25f))
            .rule("redstone|nether_wart|crimson|red_nether", Grain.WOOD, 0.7f, 0.6f, new Tone(BLOOD, 0.5f, 0.4f, 0.9f, 0.98f, 0.2f))
            .rule("copper|lightning_rod", Grain.METAL, 0.7f, 0.6f, new Tone(EARTH, 0.35f, 0.25f, 0.78f, 0.95f, 0.2f))
            .rule("iron|anvil|chain|hopper|cauldron|rail|netherite|minecart|bucket|shears|flint|compass|spyglass|mace|shield|heavy_core|trial_spawner|vault|crafter|piston|dispenser|dropper|observer|smithing|stonecutter|lodestone|spawner",
                    Grain.METAL, 0.8f, 0.6f, new Tone(STEEL, 0.6f, 0.3f, 0.75f, 0.92f, 0.3f))
            // Ground.
            .rule("sandstone|end_stone|quartz|calcite|bone_block|purpur|diorite", Grain.STONE, 0.8f, 0.6f, new Tone(SAND, 0.7f, 0.45f, 0.8f, 0.98f, 0.15f))
            .rule("sand$|suspicious|concrete_powder|clay|mud", Grain.EARTH, 0.55f, 0.55f, new Tone(SAND, 0.55f, 0.4f, 0.8f, 0.96f, 0.1f))
            .rule("dirt|gravel|soul_soil|soul_sand|roots", Grain.EARTH, 0.8f, 0.8f, new Tone(EARTH, 0.68f, 0.5f, 0.85f, 1, 0.15f))
            .rule("snow|ice", Grain.STONE, 0.4f, 0.35f, new Tone(new int[] { 0x3A4048, 0x6F7A84, 0xA7B0B4, 0xD6DAD4, 0xFBF8EC }, 0.55f, 0.3f, 0.8f, 1, 0.05f))
            .rule("glass", Grain.SMOOTH, 0.3f, 0, new Tone(GILT, 0.35f, 0.15f, 0.9f, 1, 0.1f))
            .rule("planks|crafting|barrel|bookshelf|cartography|fletching|loom|lectern|chest|composter|campfire|jukebox|note_block|shelf|beehive|bee_nest", Grain.BOARDS, 0.7f, 0.7f, new Tone(WOOD, 0.62f, 0.42f, 0.78f, 0.98f, 0.25f))
            .rule("log|wood|stem|hyphae|door|trapdoor|sign|ladder|stripped|bamboo|boat|raft|stick|bowl|frame",
                    Grain.WOOD, 0.8f, 0.8f, new Tone(WOOD, 0.62f, 0.42f, 0.78f, 0.98f, 0.25f))
            .rule("wool|carpet|bed|banner|bundle|string|leather|saddle|harness|terracotta|concrete|shulker|dye|candle", Grain.CLOTH, 0.45f, 0.5f, new Tone(BONE, 0.45f, 0.22f, 0.72f, 0.92f, 0.2f))
            .rule("deepslate|blackstone|basalt|obsidian|tuff|bedrock|nether_brick|netherrack|dripstone|reinforced|coal", Grain.STONE, 0.9f, 0.6f, new Tone(SLATE, 0.62f, 0.4f, 0.82f, 1.02f, 0.2f))
            .rule("^block/", Grain.STONE, 0.9f, 0.6f, new Tone(STONE, 0.74f, 0.42f, 0.8f, 1, 0.18f))
            // Things in the hand, and whoever is about.
            .rule("^item/", Grain.METAL, 0.55f, 0.35f, new Tone(BONE, 0.45f, 0.2f, 0.85f, 0.97f, 0.22f))
            .rule("^entity/(player|end_portal|beacon|experience|conduit)", Grain.SMOOTH, 0, 0, null)
            .rule("^entity/", Grain.HIDE, 0.55f, 0.45f, new Tone(BONE, 0.45f, 0.42f, 0.62f, 0.9f, 0.25f));

    private EldenWorld() { }
}
