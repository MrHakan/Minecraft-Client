package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import me.mrhakan.agalarhack.services.ClientServices;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * How fast the navigator gets over ground that is not level, move by move.
 *
 * <p>Lanes of stone with walls of glass, so that there is one way and all that counts is how it is walked. Each has a number of ticks that it may take, which is a little
 * more than it took when this was written. What a move takes is printed beside what the search takes it to be.
 */
public final class PaceGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int WIDE = 1;

    /** @param height of the ground at each block of the way, @param roof how much room there is above it, 0 for the sky */
    private record Lane(String name, int length, IntUnaryOperator height, int roof, int most) { }

    private static final List<Lane> LANES = List.of(
            new Lane("level", 64, x -> 0, 0, 250),
            new Lane("up every block", 40, x -> Math.clamp(x - 8, 0, 24), 0, 300),
            new Lane("up every third block", 56, x -> Math.clamp((x - 5) / 3, 0, 14), 0, 220),
            new Lane("down every block", 40, x -> 24 - Math.clamp(x - 8, 0, 24), 0, 215),
            new Lane("down every third block", 56, x -> 14 - Math.clamp((x - 5) / 3, 0, 14), 0, 245),
            new Lane("down two every fifth block", 56, x -> 18 - Math.clamp((x - 5) / 5 * 2, 0, 18), 0, 235),
            new Lane("hills", 80, x -> 4 + (int) Math.round(3 * Math.sin(x / 4.5) + Math.sin(x / 1.9)), 0, 410),
            new Lane("steps up and down", 60, x -> x / 3 % 2, 0, 250),
            new Lane("a tunnel two high", 48, x -> 0, 2, 210));

    @Override public void runTest(ClientGameTestContext context) {
        List<String> failures = new ArrayList<>();
        String only = System.getProperty("agalarhack.courses", "");
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true).create()) {
            world.getConnection().waitForChunksRender();
            BlockPos start = context.computeOnClient(client -> client.player.blockPosition());
            Navigator navigator = ClientServices.require(Navigator.class);
            MoveTimes all = new MoveTimes();
            for (int i = 0; i < LANES.size(); i++) {
                Lane lane = LANES.get(i);
                if (!lane.name.contains(only)) continue;
                BlockPos from = start.offset(0, 0, 8 + i * 8);
                world.getServer().runOnServer(server -> {
                    var player = world.getConnection().getServerPlayer();
                    var level = server.overworld();
                    server.setDifficulty(Difficulty.PEACEFUL, true);
                    for (int x = -2; x <= lane.length + 2; x++) {
                        int ground = lane.height.applyAsInt(Math.clamp(x, 0, lane.length));
                        for (int z = -WIDE - 1; z <= WIDE + 1; z++) for (int y = 0; y <= 32; y++) {
                            boolean wall = Math.abs(z) > WIDE || x == -2 || x == lane.length + 2;
                            Block block = y < ground ? Blocks.STONE : wall && y < ground + 5 ? Blocks.GLASS : lane.roof > 0 && y == ground + lane.roof ? Blocks.STONE : Blocks.AIR;
                            level.setBlock(from.offset(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    }
                    player.setGameMode(GameType.SURVIVAL);
                    player.getInventory().clearContent();
                    player.getFoodData().setFoodLevel(20);
                    player.teleportTo(from.getX() + 0.5, from.getY() + lane.height.applyAsInt(0), from.getZ() + 0.5);
                });
                context.waitTicks(15);
                context.runOnClient(client -> navigator.go("pace", Goal.column(from.getX() + lane.length, from.getZ())));
                int ticks = 0;
                while (ticks < 1200 && context.computeOnClient(client -> navigator.active())) { context.waitTick(); ticks++; }
                Navigator.State state = context.computeOnClient(client -> navigator.state());
                String times = context.computeOnClient(client -> navigator.times().toString());
                context.runOnClient(client -> navigator.stop());
                boolean fine = state == Navigator.State.ARRIVED && ticks <= lane.most;
                LOGGER.info("  {} {}: {} in {} ticks, {} a block\n    {}", fine ? "ok" : "FAILED", lane.name, state, ticks, String.format(java.util.Locale.ROOT, "%.2f", ticks / (double) lane.length), times);
                if (!fine) failures.add(lane.name + ": " + state + " in " + ticks + " ticks, at most " + lane.most);
            }
        }
        if (!failures.isEmpty()) throw new AssertionError("Slower than it was: " + String.join("; ", failures));
    }
}
