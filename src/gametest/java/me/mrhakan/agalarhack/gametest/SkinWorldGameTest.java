package me.mrhakan.agalarhack.gametest;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.skin.GameSkin;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The world itself in a theme that dresses it: its blocks, things and creatures repainted, and its light.
 *
 * <p>The same places in an ordinary generated world, first as the game has them and then in every theme that does more than
 * the interface. A game can tell that the pictures and the light are the theme's, that nothing failed to load and that all of it
 * comes off again. Whether it is beautiful is for a person to say, so the pictures are kept.
 */
public final class SkinWorldGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int WIDTH = 1280, HEIGHT = 720;

    /** Somewhere to look at. @param x, y, z the eyes, @param time of day */
    private record View(String name, double x, double y, double z, float yaw, float pitch, long time) {
        /** Seen without a body, without a hand and without the HUD. */
        boolean bare() { return !name.startsWith("ruin"); }
        boolean nether() { return name.equals("nether"); }
        boolean blind() { return name.equals("blind"); }
    }

    private final List<String> failures = new ArrayList<>();
    /** How bright the picture is for somebody who is blind, in each theme. */
    private final Map<String, Double> blind = new HashMap<>();
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private ThemeService themes;
    private BlockPos home;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        themes = ClientServices.require(ThemeService.class);
        ThemeService.Theme before = context.computeOnClient(client -> themes.copy());
        int[] options = context.computeOnClient(client -> new int[] { client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight(), client.options.guiScale().get(), client.options.renderDistance().get() });
        context.runOnClient(client -> { client.getWindow().setWindowed(WIDTH, HEIGHT); client.options.guiScale().set(2); client.options.renderDistance().set(Integer.getInteger("agalarhack.view", 6)); });
        String only = System.getProperty("agalarhack.skins", "");
        try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(SkinWorldGameTest::ordinary).create()) {
            world = opened;
            context.waitFor(client -> client.level != null && client.player != null, 6000);
            onServer(player -> {
                var server = player.level().getServer();
                server.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, server);
                server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
                server.getGameRules().set(GameRules.ADVANCE_WEATHER, false, server);
                server.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
                player.setGameMode(GameType.CREATIVE);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
            });
            // Open country, with trees here and there.
            home = world.getServer().computeOnServer(server -> {
                BlockPos at = plains(server.overworld());
                return new BlockPos(at.getX(), ground(server.overworld(), at.getX(), at.getZ()), at.getZ());
            });
            onServer(player -> player.teleportTo(home.getX() + 0.5, home.getY() + 2, home.getZ() + 0.5));
            context.waitTicks(40);
            List<View> views = new ArrayList<>(build());
            // For whoever is at work on one of them; the test as it runs otherwise looks at all.
            String some = System.getProperty("agalarhack.views", "");
            if (!some.isEmpty()) views.removeIf(view -> !List.of(some.split("\\+")).contains(view.name()));
            context.waitFor(client -> loaded(client, 5), 6000);
            pictures("plain", views);
            for (ThemeService.Style style : ThemeService.Style.values()) {
                if (!GameSkin.has(style, GameSkin.Part.WORLD) || !only.isEmpty() && !List.of(only.split("\\+")).contains(style.name())) continue;
                context.runOnClient(client -> { themes.preview(themes.preset(style.title)); themes.save(); });
                settle();
                String name = style.title.toLowerCase(Locale.ROOT).replace(' ', '-');
                worn(name);
                pictures(name, views);
                // Blind is blind. The light of a theme once painted a sky that the game had left out.
                if (blind.containsKey(name)) check(blind.get(name) < blind.get("plain") + 5, name + ": somebody blind sees a picture as bright as " + blind.get(name) + ", and " + blind.get("plain") + " without the theme");
                check(context.computeOnClient(client -> client.gameRenderer.getAppliedPostEffects().stream().anyMatch(id -> id.getPath().equals("end_of_frame"))), name + ": its light is not drawn");
            }
        } finally {
            context.runOnClient(client -> { themes.preview(before); themes.save(); });
            settle();
            check(context.computeOnClient(client -> source(client, "textures/block/stone.png").equals("vanilla")), "stone is still painted without the theme");
            context.runOnClient(client -> { if (client.gui.hud.isHidden()) client.gui.hud.toggle(); client.getWindow().setWindowed(options[0], options[1]); client.options.guiScale().set(options[2]); client.options.renderDistance().set(options[3]); });
        }
        if (!failures.isEmpty()) throw new AssertionError("The world of a theme: " + String.join("; ", failures));
    }

    /** What the game can tell: that everything it uses is the theme's. */
    private void worn(String name) {
        for (String picture : List.of("textures/block/stone.png", "textures/item/iron_sword.png", "textures/entity/zombie/zombie.png", "textures/colormap/grass.png", "textures/environment/celestial/sun.png"))
            check(context.computeOnClient(client -> source(client, picture).equals(GameSkin.pack())), name + ": " + picture + " is still the game's");
        // And that every sound of its own is there to be played.
        for (String event : List.of("ui.button.click", "entity.player.death", "entity.player.attack.strong", "item.shield.block", "music.menu", "music.game", "ambient.cave", "entity.zombie.ambient")) {
            String played = context.computeOnClient(client -> {
                var sounds = client.getSoundManager().getSoundEvent(Identifier.withDefaultNamespace(event));
                return sounds == null ? "nothing" : sounds.getSound(net.minecraft.util.RandomSource.create(1)).getLocation().toString();
            });
            check(event.startsWith("entity.zombie") ? played.startsWith("minecraft:") : played.startsWith("agalarhack:"), name + ": " + event + " plays " + played);
        }
        // The grass of a swamp comes in two greens that are in no picture and in no biome's file.
        for (int at : new int[] { 0, 40, 80, 120, 160 }) {
            int green = context.computeOnClient(client -> client.level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.SWAMP).value().getGrassColor(at, at));
            check(green != 0xFF4C763C && green != 0xFF6A7039, name + ": the grass of a swamp is still the game's");
        }
        for (String picture : List.of("textures/palettes/trim/gold.png"))
            check(context.computeOnClient(client -> source(client, picture).equals("vanilla")), name + ": " + picture + " was painted, and its colours are looked up");
    }

    private static String source(net.minecraft.client.Minecraft client, String path) {
        return client.getResourceManager().getResource(Identifier.withDefaultNamespace(path)).map(found -> found.sourcePackId()).orElse("nowhere");
    }

    // ---------------------------------------------------------------- what there is to see

    /** A ruin with ores, metal and light in it, some creatures in front, and the places to look from. */
    private List<View> build() {
        onServer(player -> {
            ServerLevel level = player.level();
            int x0 = home.getX() - 6, z0 = home.getZ() - 26, y0 = ground(level, home.getX(), home.getZ() - 22);
            Block[] wall = { Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS };
            for (int x = -2; x <= 14; x++) for (int z = -2; z <= 10; z++) {
                for (int y = 0; y <= 8; y++) level.setBlockAndUpdate(new BlockPos(x0 + x, y0 + y, z0 + z), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x0 + x, y0 - 1, z0 + z), ((x * 7 + z * 3) % 5 == 0 ? Blocks.COBBLESTONE : z > 6 ? Blocks.GRASS_BLOCK : Blocks.STONE).defaultBlockState());
            }
            for (int x = 0; x <= 12; x++) for (int y = 0; y < 4 + (x * 5 % 3); y++) level.setBlockAndUpdate(new BlockPos(x0 + x, y0 + y, z0), wall[(x * 3 + y * 5) % 4].defaultBlockState());
            for (int z = 0; z <= 5; z++) for (int y = 0; y < 5 - z % 3; y++) level.setBlockAndUpdate(new BlockPos(x0, y0 + y, z0 + z), wall[(z + y * 3) % 4].defaultBlockState());
            Block[] row = { Blocks.GOLD_ORE, Blocks.IRON_ORE, Blocks.DIAMOND_ORE, Blocks.REDSTONE_ORE, Blocks.EMERALD_ORE, Blocks.GOLD_BLOCK, Blocks.IRON_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.CRAFTING_TABLE, Blocks.FURNACE, Blocks.BOOKSHELF };
            for (int i = 0; i < row.length; i++) level.setBlockAndUpdate(new BlockPos(x0 + 1 + i, y0, z0 + 1), row[i].defaultBlockState());
            for (int i = 0; i < 4; i++) level.setBlockAndUpdate(new BlockPos(x0 + 1 + i, y0 + 1, z0 + 1), new Block[] { Blocks.OAK_PLANKS, Blocks.DEEPSLATE_BRICKS, Blocks.BRICKS, Blocks.CHISELED_STONE_BRICKS }[i].defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x0 + 7, y0 + 1, z0 + 1), Blocks.LANTERN.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x0 + 10, y0 + 1, z0 + 1), Blocks.TORCH.defaultBlockState());
            EntityType<?>[] who = { EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.CREEPER, EntityTypes.COW, EntityTypes.VILLAGER, EntityTypes.IRON_GOLEM };
            for (int i = 0; i < who.length; i++) {
                if (!(who[i].spawn(level, new BlockPos(x0 + 1 + i * 2, y0, z0 + 4), EntitySpawnReason.COMMAND) instanceof Mob mob)) continue;
                mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(i == 0 ? Items.IRON_HELMET : i == 1 ? Items.GOLDEN_HELMET : Items.AIR));
                mob.setNoAi(true); mob.setSilent(true); mob.setPersistenceRequired();
                mob.setYRot(0); mob.setYHeadRot(0); mob.setYBodyRot(0);
            }
        });
        // One of every kind of tree whose leaves get their colour in another way.
        String[] trees = { "oak", "birch", "spruce", "cherry", "fancy_oak", "birch", "oak" };
        for (int i = 0; i < trees.length; i++) {
            int tx = home.getX() + 14 + i % 4 * 7, tz = home.getZ() - 2 - i / 4 * 8;
            String tree = trees[i];
            onServer(player -> command(player, "place feature minecraft:" + tree + " " + tx + " " + ground(player.level(), tx, tz) + " " + tz));
        }
        int x = home.getX(), z = home.getZ();
        int wood = world.getServer().computeOnServer(server -> ground(server.overworld(), x + 24, z + 9));
        int hill = world.getServer().computeOnServer(server -> ground(server.overworld(), x, z)), ruin = world.getServer().computeOnServer(server -> ground(server.overworld(), x, z - 12));
        return List.of(new View("land", x + 0.5, hill + 16, z + 0.5, -156, 0, 4000), new View("land-dusk", x + 0.5, hill + 16, z + 0.5, 90, 0, 12200), new View("land-night", x + 0.5, hill + 16, z + 0.5, -156, -4, 17000),
                new View("ruin", x + 0.5, ruin + 1.2, z - 12, 180, 9, 5200), new View("ruin-close", x - 2.5, ruin + 0.8, z - 19.2, 178, 8, 5200), new View("trees", x + 24.5, wood + 2.6, z + 10.5, 180, -6, 3000), new View("ground", x + 0.5, hill + 2.4, z + 0.5, 60, 28, 3000),
                new View("blind", x + 0.5, hill + 16, z + 0.5, -156, 0, 4000), new View("nether", 8.5, 70, 8.5, 30, 12, 6000));
    }

    /** The nearest place with grass and trees on it for a hundred blocks in every direction. */
    private static BlockPos plains(ServerLevel level) {
        var there = level.getChunkSource().getGenerator().getBiomeSource().createCachingResolver(level.getChunkSource().randomState());
        for (int ring = 0; ring < 60; ring++) for (int turn = 0; turn < Math.max(1, ring * 6); turn++) {
            int x = (int) (Math.cos(turn * Math.PI / Math.max(1, ring * 3)) * ring * 96), z = (int) (Math.sin(turn * Math.PI / Math.max(1, ring * 3)) * ring * 96);
            boolean all = true;
            for (int dx = -96; dx <= 96 && all; dx += 32) for (int dz = -96; dz <= 96 && all; dz += 32) {
                var biome = there.getNoiseBiome(x + dx >> 2, 18, z + dz >> 2);
                all = biome.is(BiomeTags.HAS_VILLAGE_PLAINS) || biome.is(BiomeTags.IS_FOREST);
            }
            if (all && there.getNoiseBiome(x >> 2, 18, z >> 2).is(BiomeTags.HAS_VILLAGE_PLAINS)) return new BlockPos(x, 70, z);
        }
        return BlockPos.ZERO;
    }

    private static int ground(ServerLevel level, int x, int z) { level.getChunk(x >> 4, z >> 4); return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z); }

    private void pictures(String theme, List<View> views) {
        for (View view : views) {
            onServer(player -> {
                command(player, "time set " + view.time);
                player.setGameMode(view.bare() ? GameType.SPECTATOR : GameType.CREATIVE);
                ServerLevel level = player.level().getServer().getLevel(view.nether() ? Level.NETHER : Level.OVERWORLD);
                player.teleportTo(level, view.x, view.y, view.z, java.util.Set.of(), view.yaw, view.pitch, true);
                player.removeAllEffects();
                if (view.blind()) player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 12000));
            });
            context.runOnClient(client -> { if (client.gui.hud.isHidden() != view.bare()) client.gui.hud.toggle(); });
            context.waitTicks(30);
            // Not the harness's own wait for chunks: that one wants the corners of a square, and from eight on the server sends a circle.
            context.waitFor(client -> client.level != null && client.player != null && client.gui.screen() == null && loaded(client, client.options.renderDistance().get() * 2 / 3), 6000);
            world.getConnection().waitForChunksRender(false, 6000);
            context.waitTicks(20);
            Path taken = context.takeScreenshot("skin-world-" + view.name + "-" + theme);
            LOGGER.info("  {} in {}: {}", view.name, theme, taken);
            if (view.blind()) blind.put(theme, Frames.meanLuminance(taken));
        }
    }

    // ---------------------------------------------------------------- the rest

    private static boolean loaded(net.minecraft.client.Minecraft client, int chunks) {
        int x = client.player.getBlockX() >> 4, z = client.player.getBlockZ() >> 4;
        for (int dx = -chunks; dx <= chunks; dx++) for (int dz = -chunks; dz <= chunks; dz++) if (client.level.getChunkSource().getChunkNow(x + dx, z + dz) == null) return false;
        return true;
    }

    private static void ordinary(WorldCreationUiState settings) {
        settings.setSeed(System.getProperty("agalarhack.seed", "agalar"));
        settings.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        settings.setDifficulty(Difficulty.NORMAL);
        var normal = settings.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL);
        settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(normal));
    }

    private static void command(ServerPlayer player, String command) {
        player.level().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER).withSuppressedOutput(), command);
    }

    private void settle() {
        context.waitTicks(5);
        context.waitFor(client -> !(client.gui.overlay() instanceof LoadingOverlay), 6000);
        context.waitTicks(10);
    }

    private void check(boolean fine, String otherwise) { if (!fine) { failures.add(otherwise); LOGGER.info("  FAILED {}", otherwise); } }
    private void onServer(java.util.function.Consumer<ServerPlayer> action) { world.getServer().runOnServer(server -> action.accept(world.getConnection().getServerPlayer())); }
}
