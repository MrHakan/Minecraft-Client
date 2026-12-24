package me.mrhakan.agalarhack.services;

import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * AutoGrind on its own: an ordinary generated world with its nights and its monsters, bare hands, one
 * command, and nobody touching anything until it says it is done.
 *
 * <p>What it is asked for is {@code -Dagalarhack.campaign}, {@code run iron_pickaxe} unless said
 * otherwise. The whole {@code survival iron} takes far longer than a build should wait, so that one is
 * for running by hand; {@code -Dagalarhack.campaignKit=stone_pickaxe+cooked_beef*8} starts it with something in hand.
 */
public final class WildCampaignGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int LOG_EVERY = Integer.getInteger("agalarhack.campaignLog", 400);

    @Override public void runTest(ClientGameTestContext context) {
        String wanted = System.getProperty("agalarhack.campaign", "run iron_pickaxe").replace('+', ' ');
        int budget = Integer.getInteger("agalarhack.campaignTicks", 24_000);
        int view = context.computeOnClient(client -> client.options.renderDistance().get());
        int width = context.computeOnClient(client -> client.getWindow().getScreenWidth()), height = context.computeOnClient(client -> client.getWindow().getScreenHeight());
        // Nobody looks at this one, and a small picture is drawn several times as fast.
        context.runOnClient(client -> { client.options.renderDistance().set(6); client.getWindow().setWindowed(320, 240); });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(WildCampaignGameTest::wild).create()) {
            context.waitFor(client -> client.level != null && client.player != null && around(client), 6000);
            context.waitTicks(40);
            // Things to start with, for working on a later stage without playing through the earlier ones.
            String[] kit = System.getProperty("agalarhack.campaignKit", "").split("\\+");
            world.getServer().runOnServer(server -> {
                var player = world.getConnection().getServerPlayer();
                for (String entry : kit) {
                    if (entry.isEmpty()) continue;
                    String[] parts = entry.split("\\*");
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(parts[0]));
                    player.addItem(new net.minecraft.world.item.ItemStack(item, parts.length > 1 ? Integer.parseInt(parts[1]) : 1));
                }
                player.inventoryMenu.broadcastChanges();
            });
            context.waitTicks(10);
            GrindExecutor grind = context.computeOnClient(client -> ClientServices.require(GrindExecutor.class));
            context.runOnClient(client -> me.mrhakan.agalarhack.managers.CommandManager.handleChat(me.mrhakan.agalarhack.AgalarHackClient.prefix + "grind " + wanted));
            String last = "";
            int tick = 0, paused = 0;
            for (; tick < budget; tick++) {
                context.waitTick();
                TaskRunner.State state = context.computeOnClient(client -> grind.state());
                if (state == TaskRunner.State.DONE || state == TaskRunner.State.FAILED || state == TaskRunner.State.IDLE && !context.computeOnClient(client -> grind.running())) break;
                paused = state == TaskRunner.State.NEEDS_MOVEMENT && !context.computeOnClient(client -> grind.retries()) ? paused + 1 : 0;
                if (paused > 200) break;
                String now = context.computeOnClient(client -> grind.completed() + "/" + grind.total() + " " + (state == TaskRunner.State.NEEDS_MOVEMENT ? "PAUSED " + grind.blockedReason() : grind.currentTask()));
                if (!strip(now).equals(strip(last))) { LOGGER.info("  [{}] {} | {}", tick, now, player(context)); last = now; }
                if (tick % LOG_EVERY == LOG_EVERY - 1) LOGGER.info("  [{}] still {} | {}", tick, now, player(context));
            }
            TaskRunner.State end = context.computeOnClient(client -> grind.state());
            String why = context.computeOnClient(client -> grind.failure() + " / " + grind.blockedReason());
            int deaths = context.computeOnClient(client -> grind.revival.deaths());
            LOGGER.info("AutoGrind in the wild, {}: {} after {} ticks and {} deaths | {}", wanted, end, tick, deaths, player(context));
            context.runOnClient(client -> grind.stop());
            if (end != TaskRunner.State.DONE) throw new AssertionError("'" + wanted + "' ended " + end + " after " + tick + " of " + budget + " ticks: " + last + " / " + why);
        } finally {
            context.runOnClient(client -> { client.options.renderDistance().set(view); client.getWindow().setWindowed(width, height); });
        }
    }

    /** Counters in a task's name change all the time and say nothing new. */
    private static String strip(String task) { return task.replaceAll("[0-9]+", ""); }

    private static String player(ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            StringBuilder carried = new StringBuilder();
            GrindExecutor grind = ClientServices.require(GrindExecutor.class);
            grind.items.carried().forEach((item, count) -> carried.append(' ').append(item).append(' ').append(count));
            var cursor = client.player.containerMenu.getCarried();
            if (!cursor.isEmpty()) carried.append(" | on the cursor ").append(cursor);
            if (client.gui.screen() != null) carried.append(" | ").append(client.gui.screen().getClass().getSimpleName());
            var way = grind.navigator.remaining();
            carried.append(" | ").append(grind.navigator.state()).append(grind.navigator.problem() == null ? "" : " (" + grind.navigator.problem() + ")")
                    .append(way.size() < 2 ? "" : ", " + (way.size() - 1) + " left, " + way.get(1).move() + " to " + way.get(1).x() + " " + way.get(1).y() + " " + way.get(1).z())
                    .append(grind.harvester.active() ? " | " + grind.harvester.describe() : "");
            int lying = 0;
            for (var entity : client.level.entitiesForRendering()) if (entity instanceof net.minecraft.world.entity.item.ItemEntity item && item.distanceTo(client.player) < 12) lying += item.getItem().getCount();
            carried.append(" | ").append(lying).append(" on the ground");
            return String.format(Locale.ROOT, "%s hp %.0f food %d time %d%s", client.player.blockPosition().toShortString(), client.player.getHealth(),
                    client.player.getFoodData().getFoodLevel(), client.level.getOverworldClockTime() % 24000, carried);
        });
    }

    private static boolean around(net.minecraft.client.Minecraft client) {
        int x = client.player.getBlockX() >> 4, z = client.player.getBlockZ() >> 4;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (client.level.getChunkSource().getChunkNow(x + dx, z + dz) == null) return false;
        return true;
    }

    private static void wild(WorldCreationUiState settings) {
        settings.setSeed("agalar");
        settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
        settings.setDifficulty(Difficulty.NORMAL);
        settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(settings.getSettings().worldgenLoadContext()
                .lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL)));
    }
}
