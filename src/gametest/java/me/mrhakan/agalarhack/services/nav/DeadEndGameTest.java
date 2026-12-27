package me.mrhakan.agalarhack.services.nav;

import me.mrhakan.agalarhack.services.ClientServices;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A bay nobody can dig through, longer than one can see, with the goal behind it. The navigator does <b>not</b> get out of it yet:
 * on 2026-12-27 it turned round 20 times in 7000 ticks.
 *
 * <p>This is the proof for the first step of docs/PATHFINDING_PLAN.md, and no part of what CI runs until that is built. Then it
 * belongs in a group of build.gradle. Until then: {@code SMOKE_GROUP=deadEnd tools/smoke-client.sh}.
 */
public final class DeadEndGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int BEFORE = 90, DEEP = 160, HALF = 60, BEHIND = 40, HIGH = 6;
    /** Three times what the way takes for somebody who knows it: in, out again along the side and round. */
    private static final int BUDGET = 7000;

    @Override public void runTest(ClientGameTestContext context) {
        int before = context.computeOnClient(client -> client.options.renderDistance().get());
        context.runOnClient(client -> client.options.renderDistance().set(4));
        try (var world = context.worldBuilder().setUseConsistentSettings(true).create()) {
            world.getConnection().waitForChunksRender();
            BlockPos start = context.computeOnClient(client -> client.player.blockPosition());
            int from = start.getX() + BEFORE, end = from + DEEP;
            world.getServer().runOnServer(server -> {
                var player = world.getConnection().getServerPlayer();
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().clearContent();
                server.setDifficulty(Difficulty.PEACEFUL, true);
                var level = server.overworld();
                // Down to the bedrock, or it digs its way under.
                for (int y = start.getY() - 3; y <= start.getY() + HIGH; y++) {
                    for (int x = from; x <= end; x++) for (int side : new int[] { -HALF, HALF }) level.setBlock(new BlockPos(x, y, start.getZ() + side), Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    for (int z = -HALF; z <= HALF; z++) level.setBlock(new BlockPos(end, y, start.getZ() + z), Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            });
            context.waitTicks(20);
            Navigator navigator = ClientServices.require(Navigator.class);
            context.runOnClient(client -> navigator.go("dead end", Goal.column(end + BEHIND, start.getZ())));
            double furthest = start.getX();
            int turns = 0, way = 1, tick = 0;
            for (; tick < BUDGET && context.computeOnClient(client -> navigator.active()); tick++) {
                context.waitTick();
                double x = context.computeOnClient(client -> client.player.getX());
                if (way * (x - furthest) > 0) furthest = x;
                else if (Math.abs(x - furthest) > 20) { turns++; way = -way; furthest = x; }
                if (tick % 600 == 599) world.getServer().runOnServer(server -> world.getConnection().getServerPlayer().getFoodData().setFoodLevel(20));
            }
            Navigator.State state = context.computeOnClient(client -> navigator.state());
            context.runOnClient(client -> navigator.stop());
            LOGGER.info("A dead end {} deep: {} after {} ticks, turned round {} times", DEEP, state, tick, turns);
            if (state != Navigator.State.ARRIVED) throw new AssertionError("Did not get out of a dead end: " + state + " after " + tick + " ticks, turned round " + turns + " times");
        } finally {
            context.runOnClient(client -> client.options.renderDistance().set(before));
        }
    }
}
