package me.mrhakan.agalarhack.skin;

import java.util.regex.Pattern;
import me.mrhakan.agalarhack.skin.Relief.Grain;

/**
 * What the things in the pictures of the game are made of, going by their names. The first that fits counts, so the order
 * matters: an ore is an ore before it is stone.
 */
enum Matter {
    PARTICLE(Grain.SMOOTH, "^particle/"),
    PAINTING(Grain.CLOTH, "^painting/"),
    // Water and fire flow; there is nothing on them for a light to catch.
    WATER(Grain.SMOOTH, "^block/(water|bubble)"),
    FIRE(Grain.SMOOTH, "^block/(lava|fire|campfire_fire|nether_portal|end_portal|end_gateway|magma)"),
    SOUL_FIRE(Grain.SMOOTH, "^block/soul_(fire|campfire_fire)"),
    // Growing things. The game multiplies the first of these, and most leaves, with a colour of their own.
    TURF_TOP(Grain.LEAF, "^block/grass_block_(top|side_overlay)$"),
    TURF(Grain.EARTH, "^block/(grass_block_side|podzol|mycelium|dirt_path|farmland|crimson_nylium|warped_nylium)"),
    // Leaves that are drawn in their colour, and those with one that is the same everywhere.
    BLOSSOM(Grain.LEAF, "^block/(cherry|flowering_azalea|azalea)_leaves|^block/(pink_petals|cherry_sapling)"),
    FIXED_LEAVES(Grain.LEAF, "^block/(birch|spruce)_leaves"),
    LEAVES(Grain.LEAF, "leaves|vine|moss|azalea|leaf_litter"),
    WEEDS(Grain.PLANT, "^block/(short_grass|tall_grass|fern|large_fern|bush|short_dry_grass|tall_dry_grass|sugar_cane|seagrass|tall_seagrass|kelp|bamboo)"),
    YELLOW_FLOWERS(Grain.PLANT, "dandelion|sunflower|wildflower|glow_berries|glow_lichen|torchflower"),
    PLANTS(Grain.PLANT, "poppy|rose|tulip|allium|orchid|bluet|daisy|cornflower|lily|peony|lilac|sapling|propagule|flower|petals|crop|wheat|carrot|potato|beetroot|stem_|stage|roots|sprouts|mushroom$|fungus|wart|cactus|dead_bush|berry|cocoa|pitcher|spore|eyeblossom|dripleaf"),
    // Metal and stones of worth, before the walls they are in.
    ORE(Grain.STONE, "_ore$|ancient_debris|gilded_blackstone"),
    GOLD(Grain.METAL, "gold|bell|clock|raw_copper|blaze|glowstone|honey|shroomlight|froglight|sea_lantern|redstone_lamp|lantern|torch|candle|beacon|totem|trial_key|sun"),
    GEM(Grain.GEM, "diamond|emerald|lapis|amethyst|prismarine|echo|sculk|quartz_crystal|ender_pearl|ender_eye|experience|nautilus|heart_of"),
    RED(Grain.WOOD, "redstone|nether_wart|crimson|red_nether"),
    COPPER(Grain.METAL, "copper|lightning_rod"),
    METAL(Grain.METAL, "iron|anvil|chain|hopper|cauldron|rail|netherite|minecart|bucket|shears|flint|compass|spyglass|mace|shield|heavy_core|trial_spawner|vault|crafter|piston|dispenser|dropper|observer|smithing|stonecutter|lodestone|spawner"),
    // Ground and walls.
    PALE_STONE(Grain.STONE, "sandstone|end_stone|quartz|calcite|bone_block|purpur|diorite"),
    SAND(Grain.EARTH, "sand$|suspicious|concrete_powder|clay|mud"),
    SOIL(Grain.EARTH, "dirt|gravel|soul_soil|soul_sand|roots"),
    SNOW(Grain.STONE, "snow|ice"),
    GLASS(Grain.SMOOTH, "glass"),
    BOARDS(Grain.BOARDS, "planks|crafting|barrel|bookshelf|cartography|fletching|loom|lectern|chest|composter|campfire|jukebox|note_block|shelf|beehive|bee_nest"),
    WOOD(Grain.WOOD, "log|wood|stem|hyphae|door|trapdoor|sign|ladder|stripped|bamboo|boat|raft|stick|bowl|frame"),
    CLOTH(Grain.CLOTH, "wool|carpet|bed|banner|bundle|string|leather|saddle|harness|terracotta|concrete|shulker|dye|candle"),
    DARK_STONE(Grain.STONE, "deepslate|blackstone|basalt|obsidian|tuff|bedrock|nether_brick|netherrack|dripstone|reinforced|coal"),
    STONE(Grain.STONE, "^block/"),
    // Things in the hand, and whoever is about.
    THING(Grain.METAL, "^item/"),
    // Players keep their faces.
    LEFT(Grain.SMOOTH, "^entity/(player|end_portal|beacon|experience|conduit)"),
    CREATURE(Grain.HIDE, "^entity/");

    /** What tells the player something by its colour alone, what is light rather than a thing, and what others are painted with:
     * the colours of trims are looked up by their exact numbers. */
    private static final Pattern NOT_OURS = Pattern.compile("^(font|gui|map|misc|mob_effect|palettes|effect|trims|environment)/|^entity/conduit/wind|^block/(debug|destroy_stage|structure_block|jigsaw|command_block|chain_command|repeating_command|barrier|light)|^item/(barrier|light|structure_void|debug|spawn_egg)|_spawn_egg|enchant");

    final Grain grain;
    private final Pattern names;

    Matter(Grain grain, String names) { this.grain = grain; this.names = Pattern.compile(names); }

    /** @param name the path below {@code textures/}, without the ending. @return null for what is to be left as it is */
    static Matter of(String name) {
        if (NOT_OURS.matcher(name).find()) return null;
        for (Matter matter : values()) if (matter.names.matcher(name).find()) return matter == LEFT ? null : matter;
        return null;
    }
}
