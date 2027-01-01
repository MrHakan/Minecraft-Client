package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import me.mrhakan.agalarhack.services.ClientServices;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whether the navigator swims the way people do who are in a hurry: flat out, with the head out of the water,
 * wherever the water lets it. First in basins made for it, then over a sea nobody made.
 *
 * <p>Flat out is 0.196 blocks a tick, which is 5.1 ticks a block. Treading water is half of that.
 */
public final class SwimGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    /** Writes down every other tick of every course, for finding out where one loses its time. */
    private static final boolean TRACE = Boolean.getBoolean("agalarhack.trace");
    private static final int LENGTH = 60, WIDTH = 12, DEPTH = 12, HEIGHT = 6;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private BlockPos base;
    private final Map<String, String> failures = new LinkedHashMap<>();
    private final List<String> passed = new ArrayList<>();

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        String only = System.getProperty("agalarhack.courses", "");
        if (only.isEmpty() || only.contains("basin")) try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(true).create()) {
            world = opened;
            world.getConnection().waitForChunksRender();
            quiet();
            BlockPos spawn = context.computeOnClient(client -> client.player.blockPosition());
            base = new BlockPos(spawn.getX() + 8, 100, spawn.getZ() + 8);
            basins();
        }
        if (only.isEmpty() || only.contains("sea")) {
            int before = context.computeOnClient(client -> client.options.renderDistance().get());
            context.runOnClient(client -> client.options.renderDistance().set(6));
            try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(SwimGameTest::ordinary).create()) {
                world = opened;
                context.waitFor(client -> client.level != null && client.player != null, 6000);
                quiet();
                sea();
            } finally {
                context.runOnClient(client -> client.options.renderDistance().set(before));
            }
        }
        LOGGER.info("Swimming courses passed ({}): {}", passed.size(), String.join(", ", passed));
        if (!failures.isEmpty()) {
            StringBuilder report = new StringBuilder("Swimming: " + failures.size() + " courses failed");
            failures.forEach((name, reason) -> report.append("\n  ").append(name).append(": ").append(reason));
            throw new AssertionError(report.toString());
        }
    }

    // ---------------------------------------------------------------- made for it

    private void basins() {
        course("crosses a deep lake", 330, () -> basin(5, 54, 5), 57, 1, 0);
        course("crosses a lake aslant", 330, () -> basin(3, 54, 5), 57, 1, 10);
        course("crosses water two deep", 330, () -> basin(5, 54, 2), 57, 1, 0);
        course("crosses a river", 105, () -> basin(6, 13, 4), 18, 1, 0);
        course("wades through water one deep", 330, () -> basin(5, 24, 1), 28, 1, 0);
        // Whoever ducks at the edge of a shelf to get the eyes under water is held back by it, and stands there.
        course("steps off a shelf one deep", 240, () -> { basin(5, 34, 5); box(5, -4, -WIDTH, 7, -1, WIDTH, Blocks.STONE); }, 37, 1, 0);
        course("steps off a shelf one deep aslant", 240, () -> { basin(5, 34, 5); box(5, -4, -WIDTH, 6, -1, WIDTH, Blocks.STONE); }, 37, 1, 7);
        course("crosses a lake with a shelf in the middle", 230, () -> { basin(5, 34, 5); box(16, -4, -WIDTH, 18, -1, WIDTH, Blocks.STONE); }, 37, 1, 0);
        course("crosses a lake full of kelp and seagrass", 330, () -> {
            basin(5, 54, 5);
            var chance = new java.util.SplittableRandom(3);
            onServer(player -> {
                for (int x = 5; x <= 54; x++) for (int z = -WIDTH; z <= WIDTH; z++) {
                    int plant = chance.nextInt(4);
                    if (plant == 0) for (int y = -4; y <= -1 + chance.nextInt(2); y++) put(player.level(), base.offset(x, y, z), Blocks.KELP_PLANT.defaultBlockState());
                    if (plant == 1) put(player.level(), base.offset(x, -4, z), Blocks.SEAGRASS.defaultBlockState());
                }
            });
        }, 57, 1, 0);
        course("crosses a lake with rocks and shallows", 360, () -> {
            basin(5, 54, 4);
            var chance = new java.util.SplittableRandom(4);
            onServer(player -> {
                for (int x = 5; x <= 54; x++) for (int z = -WIDTH; z <= WIDTH; z++) {
                    int high = chance.nextInt(6) == 0 ? chance.nextInt(1, 5) : 0;
                    for (int y = 0; y < high; y++) put(player.level(), base.offset(x, -3 + y, z), Blocks.STONE.defaultBlockState());
                }
            });
        }, 57, 1, 0);
        course("crosses a pond between lily pads", 360, () -> {
            basin(5, 54, 3);
            var chance = new java.util.SplittableRandom(5);
            onServer(player -> { for (int x = 5; x <= 54; x++) for (int z = -WIDTH; z <= WIDTH; z++) if (chance.nextInt(7) == 0) put(player.level(), base.offset(x, 1, z), Blocks.LILY_PAD.defaultBlockState()); });
        }, 57, 1, 0);
        course("swims along a canal one wide", 330, () -> {
            box(5, -2, 0, 54, 0, 0, Blocks.WATER);
            box(5, 1, -WIDTH, 54, 3, -1, Blocks.BEDROCK);
            box(5, 1, 1, 54, 3, WIDTH, Blocks.BEDROCK);
        }, 57, 1, 0);
        course("swims round the corners of a canal", 480, () -> {
            box(5, 1, -WIDTH, 54, 3, WIDTH, Blocks.BEDROCK);
            for (int i = 0, z = 0; i < 5; i++, z = z == 0 ? 6 : 0) {
                box(5 + i * 10, -2, z, 15 + i * 10 - (i == 4 ? 1 : 0), 0, z + 1, Blocks.WATER);
                box(5 + i * 10, 1, z, 15 + i * 10 - (i == 4 ? 1 : 0), 3, z + 1, Blocks.AIR);
                if (i < 4) { box(14 + i * 10, -2, 0, 15 + i * 10, 0, 7, Blocks.WATER); box(14 + i * 10, 1, 0, 15 + i * 10, 3, 7, Blocks.AIR); }
            }
        }, 57, 1, 0);
        course("goes under a bridge as low as the water", 330, () -> { basin(5, 54, 5); box(25, 1, -WIDTH, 30, 4, WIDTH, Blocks.BEDROCK); }, 57, 1, 0);
        course("fetches something from the bottom", 220, () -> basin(5, 40, 9), 30, -8, 0);
        with(modules -> modules.getModule("Pathfinder").settings.setSetting("sprint", false), modules -> modules.getModule("Pathfinder").settings.setSetting("sprint", true),
                () -> course("fetches something from below a shelf without running", 110, () -> { basin(5, 20, 6); box(5, -5, -WIDTH, 7, -1, WIDTH, Blocks.STONE); }, 9, -5, 0));
        // It holds the key for jumping in water, and beginning to swim takes going down.
        with(modules -> modules.getModule("AutoSwim").setToggled(true, false), modules -> modules.getModule("AutoSwim").setToggled(false, false),
                () -> course("crosses a lake with AutoSwim on", 330, () -> basin(5, 54, 5), 57, 1, 0));
        with(modules -> modules.getModule("Pathfinder").settings.setSetting("natural", false), modules -> modules.getModule("Pathfinder").settings.setSetting("natural", true),
                () -> course("crosses a lake with natural off", 330, () -> basin(5, 54, 5), 57, 1, 0));
    }

    private void with(java.util.function.Consumer<me.mrhakan.agalarhack.managers.ModuleManager> before, java.util.function.Consumer<me.mrhakan.agalarhack.managers.ModuleManager> after, Runnable course) {
        context.runOnClient(client -> before.accept(me.mrhakan.agalarhack.AgalarHackClient.moduleManager));
        try { course.run(); } finally { context.runOnClient(client -> after.accept(me.mrhakan.agalarhack.AgalarHackClient.moduleManager)); }
    }

    /** Water from one side to the other, with a bottom. */
    private void basin(int from, int to, int deep) {
        box(from, 1 - deep, -WIDTH, to, 0, WIDTH, Blocks.WATER);
        box(from, -deep, -WIDTH, to, -deep, WIDTH, Blocks.STONE);
    }

    private void course(String name, int budget, Runnable build, int x, int y, int z) {
        reset();
        build.run();
        settle();
        swim(name, budget, Goal.at(base.getX() + x, base.getY() + y, base.getZ() + z));
    }

    // ---------------------------------------------------------------- not made for it

    private void sea() {
        BlockPos water = world.getServer().computeOnServer(server -> {
            var found = server.overworld().findClosestBiome3d(biome -> biome.is(BiomeTags.IS_DEEP_OCEAN), new BlockPos(0, 62, 0), 6400, 64, 64);
            return found == null ? null : found.getFirst();
        });
        if (water == null) { failures.put("the sea", "there is none"); return; }
        LOGGER.info("  a deep ocean at {}", water.toShortString());
        base = new BlockPos(water.getX(), 62, water.getZ());
        for (int[] way : new int[][] { { 150, 0 }, { 110, 110 }, { -60, 140 } }) {
            into(0, 300);
            int far = (int) Math.hypot(way[0], way[1]);
            swim("crosses " + far + " blocks of sea towards " + way[0] + " " + way[1], 30 + (int) (far * 5.7), Goal.column(base.getX() + way[0], base.getZ() + way[1]));
        }
        // Down there, with the air it takes to get there, or hardly any. It has to come up first and then go on.
        into(16, 240);
        swim("sets out from sixteen blocks down", 340, Goal.column(base.getX() + 40, base.getZ()));
        into(12, 110);
        swim("sets out from twelve blocks down with little air", 420, Goal.column(base.getX() + 40, base.getZ()));
    }

    /** Puts the player into the sea, so many blocks below its surface. */
    private void into(int deep, int air) {
        Runnable put = () -> onServer(player -> {
            player.getInventory().clearContent();
            player.setDeltaMovement(0, 0, 0);
            player.teleportTo(base.getX() + 0.5, 62.4 - deep, base.getZ() + 0.5);
            player.setHealth(20);
            player.setAirSupply(air);
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(5);
        });
        put.run();
        context.waitTicks(20);
        context.waitFor(client -> loadedAround(client, 4), 6000);
        put.run();
        settle();
    }

    private static boolean loadedAround(net.minecraft.client.Minecraft client, int chunks) {
        int x = client.player.getBlockX() >> 4, z = client.player.getBlockZ() >> 4;
        for (int dx = -chunks; dx <= chunks; dx++) for (int dz = -chunks; dz <= chunks; dz++) if (client.level.getChunkSource().getChunkNow(x + dx, z + dz) == null) return false;
        return true;
    }

    private static void ordinary(WorldCreationUiState settings) {
        settings.setSeed("agalar");
        settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
        settings.setDifficulty(Difficulty.PEACEFUL);
        var normal = settings.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL);
        settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(normal));
    }

    // ---------------------------------------------------------------- swimming, and what it looked like

    /** @param budget how many ticks it may take */
    private void swim(String name, int budget, Goal goal) {
        context.runOnClient(client -> navigator().go("test", goal));
        Navigator.State state = Navigator.State.SEARCHING;
        StringBuilder went = new StringBuilder();
        int tick = 0, wet = 0, swam = 0, gone = 0, air = 300, most = budget * 3;
        double way = 0, fastest = 0;
        double[] last = null;
        for (; tick < most; tick++) {
            context.waitTick();
            // Place, view, whether in the water, whether swimming, air, whether the eyes are under.
            double[] at = context.computeOnClient(client -> new double[] { client.player.getX(), client.player.getY(), client.player.getZ(), client.player.getYRot(), client.player.getXRot(),
                    client.player.isInWater() ? 1 : 0, client.player.isSwimming() ? 1 : 0, client.player.getAirSupply(), client.player.isUnderWater() ? 1 : 0 });
            if (last != null && at[5] > 0) {
                wet++;
                way += Math.hypot(at[0] - last[0], at[2] - last[2]);
                if (at[6] > 0) swam++;
                if (at[8] > 0) gone++;
            }
            if (last != null) fastest = Math.max(fastest, Math.hypot(net.minecraft.util.Mth.wrapDegrees(at[3] - last[3]), at[4] - last[4]));
            last = at;
            air = Math.min(air, (int) at[7]);
            state = context.computeOnClient(client -> navigator().state());
            if (state == Navigator.State.ARRIVED || state == Navigator.State.FAILED) break;
            if (tick % (TRACE ? 2 : 10) == 0) went.append(' ').append(where(at)).append(';');
        }
        String problem = context.computeOnClient(client -> navigator().problem());
        float health = world.getServer().<Float, RuntimeException>computeOnServer(server -> serverPlayer().getHealth());
        context.runOnClient(client -> navigator().stop());
        LOGGER.info("    {}: {} in {} of {} ticks; {} ticks in the water at {} blocks a tick, swimming in {}% and under it in {}% of them, air down to {}, health {}, view {} a tick at the most", name, state, tick, budget,
                wet, String.format(Locale.ROOT, "%.3f", way / Math.max(1, wet)), 100 * swam / Math.max(1, wet), 100 * gone / Math.max(1, wet), air, health, Math.round(fastest));
        if (TRACE) LOGGER.info("TRACE {}:{}", name, went);
        String reason = state != Navigator.State.ARRIVED ? state + " (" + problem + ")" : tick > budget ? "took " + tick + " ticks instead of " + budget : health < 20 ? "was hurt, down to " + health : null;
        if (reason == null) passed.add(name);
        else { failures.put(name, reason); LOGGER.info("    FAILED {}: {}; on the way:{}", name, reason, went); }
    }

    private String where(double[] at) {
        String doing = context.computeOnClient(client -> {
            List<Route.Step> left = navigator().remaining();
            return left.size() < 2 ? "" : left.get(1).move() + " to " + (left.get(1).x() - base.getX()) + " " + (left.get(1).y() - base.getY()) + " " + (left.get(1).z() - base.getZ());
        });
        return String.format(Locale.ROOT, "%.1f %.2f %.1f %s%s %.0f/%.0f air %.0f %s", at[0] - base.getX(), at[1] - base.getY(), at[2] - base.getZ(), at[6] > 0 ? "swims" : at[5] > 0 ? "treads" : "dry", at[8] > 0 ? " under" : "",
                net.minecraft.util.Mth.wrapDegrees(at[3]), at[4], at[7], doing);
    }

    // ---------------------------------------------------------------- the world

    private void quiet() {
        onServer(player -> {
            var server = player.level().getServer();
            server.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, server);
            server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
            server.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
            server.setDifficulty(Difficulty.PEACEFUL, true);
            player.setGameMode(GameType.SURVIVAL);
        });
    }

    private void reset() {
        context.runOnClient(client -> { client.gui.setScreen(null); navigator().stop(); });
        onServer(player -> {
            ServerLevel level = player.level();
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-4, -DEPTH, -WIDTH - 1), base.offset(LENGTH, HEIGHT, WIDTH + 1))) {
                Block wanted = pos.getY() <= base.getY() || Math.abs(pos.getZ() - base.getZ()) > WIDTH ? Blocks.BEDROCK : Blocks.AIR;
                if (!level.getBlockState(pos).is(wanted)) put(level, pos, wanted.defaultBlockState());
            }
            player.getInventory().clearContent();
            player.setHealth(20);
            player.setAirSupply(300);
            player.getFoodData().setFoodLevel(20);
            player.fallDistance = 0;
            player.setDeltaMovement(0, 0, 0);
            player.teleportTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5);
        });
        settle();
        context.runOnClient(client -> client.player.setDeltaMovement(0, 0, 0));
        context.getInput().lookAt(-90, 0);
        context.waitTicks(3);
    }

    private void settle() {
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(3);
    }

    private void onServer(java.util.function.Consumer<ServerPlayer> action) { world.getServer().runOnServer(server -> action.accept(serverPlayer())); }
    private ServerPlayer serverPlayer() { return world.getConnection().getServerPlayer(); }
    private static void put(ServerLevel level, BlockPos pos, BlockState state) { level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }
    private void box(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        onServer(player -> { for (BlockPos pos : BlockPos.betweenClosed(base.offset(x0, y0, z0), base.offset(x1, y1, z1))) put(player.level(), pos, block.defaultBlockState()); });
    }

    private static Navigator navigator() { return ClientServices.require(Navigator.class); }
}
