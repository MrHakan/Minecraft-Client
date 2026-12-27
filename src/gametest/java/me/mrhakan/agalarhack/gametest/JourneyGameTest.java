package me.mrhakan.agalarhack.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.nav.Goal;
import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import me.mrhakan.agalarhack.services.nav.Route;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sends the navigator across country nobody built for it: an ordinary generated world, always the
 * same one, out in a square and then underground for ore.
 *
 * <p>Peaceful and by day, so that what is measured is the ground and not a fight. There is no exact
 * time a journey has to take, only one it cannot reasonably take longer than.
 */
public final class JourneyGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final String SEED = "agalar";
    private static final int LEG = 160, VIEW = 6;
    /** Ticks a block may take on average. Sprinting over a plain takes under four. */
    private static final double TICKS_A_BLOCK = 14;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private final List<String> failures = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        // Making new country is by far the slowest part, so no more of it than the navigator needs to see.
        int before = context.computeOnClient(client -> client.options.renderDistance().get());
        context.runOnClient(client -> client.options.renderDistance().set(VIEW));
        try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(JourneyGameTest::ordinary).create()) {
            world = opened;
            context.waitFor(client -> client.level != null && client.player != null && loadedAround(client, 3), 6000);
            onServer(player -> {
                var server = player.level().getServer();
                server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
                server.setDifficulty(Difficulty.PEACEFUL, true);
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
                player.getInventory().setItem(1, new ItemStack(Items.IRON_SHOVEL));
                player.getInventory().setItem(2, new ItemStack(Items.COBBLESTONE, 64));
            });
            context.waitTicks(20);
            BlockPos start = context.computeOnClient(client -> client.player.blockPosition());
            journey("east", start.getX() + LEG, start.getZ());
            journey("south", start.getX() + LEG, start.getZ() + LEG);
            journey("home across the middle", start.getX(), start.getZ());
            dig("coal", 6, 3000);
            dig("iron", 3, 4000);
            journey("back up and away", start.getX() - LEG / 2, start.getZ() - LEG / 2);
        } finally {
            context.runOnClient(client -> client.options.renderDistance().set(before));
        }
        if (!failures.isEmpty()) throw new AssertionError("Journeys that did not work out:\n  " + String.join("\n  ", failures));
        context.runOnClient(client -> {
            LOGGER.info("How long moves took against their prices, {} steps left out:", navigator().timing().leftOut());
            navigator().timing().lines().forEach(line -> LOGGER.info("  {}", line));
        });
        LOGGER.info("Navigator crossed generated country and came back up from digging");
    }

    private static boolean loadedAround(net.minecraft.client.Minecraft client, int chunks) {
        int x = client.player.getBlockX() >> 4, z = client.player.getBlockZ() >> 4;
        for (int dx = -chunks; dx <= chunks; dx++) for (int dz = -chunks; dz <= chunks; dz++) {
            if (client.level.getChunkSource().getChunkNow(x + dx, z + dz) == null) return false;
        }
        return true;
    }

    private static void ordinary(WorldCreationUiState settings) {
        settings.setSeed(SEED);
        settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
        settings.setDifficulty(Difficulty.PEACEFUL);
        var normal = settings.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL);
        settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(normal));
    }

    private void journey(String name, int x, int z) {
        double from = context.computeOnClient(client -> Math.hypot(client.player.getX() - x, client.player.getZ() - z));
        int budget = (int) (200 + from * TICKS_A_BLOCK);
        onServer(player -> { player.setHealth(20); player.getFoodData().setFoodLevel(20); player.getFoodData().setSaturation(5); });
        context.runOnClient(client -> navigator().go("journey", Goal.column(x, z)));
        int tick = follow(budget, () -> navigator().active());
        Navigator.State state = context.computeOnClient(client -> navigator().state());
        float health = context.computeOnClient(client -> client.player.getHealth());
        String problem = context.computeOnClient(client -> navigator().problem());
        String now = where();
        context.runOnClient(client -> navigator().stop());
        LOGGER.info("  {}: {} blocks in {} ticks, {} a block, {} health left, {}", name, Math.round(from), tick,
                String.format(Locale.ROOT, "%.1f", tick / from), health, state);
        if (state != Navigator.State.ARRIVED) failures.add(name + ": " + state + " after " + tick + " of " + budget + " ticks, " + problem + ", " + now);
        else if (health < 14) failures.add(name + ": lost " + (20 - health) + " health on the way");
    }

    private void dig(String ore, int count, int budget) {
        int before = carried(ore);
        onServer(player -> { player.setHealth(20); player.getFoodData().setFoodLevel(20); });
        context.runOnClient(client -> me.mrhakan.agalarhack.managers.CommandManager.handleChat(
                me.mrhakan.agalarhack.AgalarHackClient.prefix + "mine " + ore + " " + count));
        int tick = follow(budget, () -> harvester().active());
        int dug = context.computeOnClient(client -> harvester().dug()), got = carried(ore) - before;
        String problem = context.computeOnClient(client -> harvester().problem()), now = where();
        context.runOnClient(client -> harvester().stop());
        LOGGER.info("  {}: dug {}, picked up {} in {} ticks", ore, dug, got, tick);
        if (dug < count || got < count) failures.add(ore + ": dug " + dug + " and picked up " + got + " of " + count + " in " + tick + " ticks, " + problem + ", " + now);
    }

    private int carried(String ore) {
        return world.getServer().computeOnServer(server -> world.getConnection().getServerPlayer().getInventory().countItem(ore.equals("coal") ? Items.COAL : Items.RAW_IRON));
    }

    private int follow(int budget, java.util.function.BooleanSupplier going) {
        String last = "";
        for (int tick = 0; tick < budget; tick++) {
            context.waitTick();
            if (!context.computeOnClient(client -> going.getAsBoolean())) return tick;
            if (tick % 200 == 199) {
                String now = where();
                LOGGER.info("      {}", now);
                if (now.equals(last)) return tick;
                last = now;
            }
        }
        return budget;
    }

    private String where() {
        return context.computeOnClient(client -> {
            List<Route.Step> left = navigator().remaining();
            var under = client.level.getBlockState(client.player.blockPosition().below()).getBlock();
            return String.format(Locale.ROOT, "at %s on %s%s, %s %s", client.player.blockPosition().toShortString(), under, client.level.getBlockState(client.player.blockPosition()).is(Blocks.WATER) ? " in water" : "",
                    navigator().state(), left.size() < 2 ? "" : left.size() - 1 + " moves left, next " + left.get(1));
        });
    }

    private void onServer(java.util.function.Consumer<ServerPlayer> action) { world.getServer().runOnServer(server -> action.accept(world.getConnection().getServerPlayer())); }
    private static Navigator navigator() { return ClientServices.require(Navigator.class); }
    private static Harvester harvester() { return ClientServices.require(Harvester.class); }
}
