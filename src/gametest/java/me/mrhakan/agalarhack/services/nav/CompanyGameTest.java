package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ClientServices;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The navigator with one other module on at a time, over steps, through water, and digging and building its way. */
public final class CompanyGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final String[] LANES = { "steps", "water", "work" };
    private static final int LONG = 40, MOST = 900;
    private static final List<String> COMPANY = List.of("", "Jesus", "Step", "Speed", "Flight", "BunnyHop", "AutoWalk", "AutoSneak", "AutoSwim", "SafeWalk", "Parkour", "LongJump", "HighJump", "Glide", "Spider",
            "FastClimb", "ReverseStep", "AirJump", "AntiVoid", "NoFall", "NoJumpDelay", "Sprint", "InventoryMove", "Scaffold", "Nuker", "AutoMine", "AntiAfk", "Freecam", "FastBreak", "FastPlace", "AutoTool", "AutoTorch", "Surround", "Velocity");

    @Override public void runTest(ClientGameTestContext context) {
        List<String> only = List.of(System.getProperty("agalarhack.company", "").split("\\+"));
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true).create()) {
            world.getConnection().waitForChunksRender();
            BlockPos start = context.computeOnClient(client -> client.player.blockPosition());
            Navigator navigator = ClientServices.require(Navigator.class);
            for (String name : COMPANY) {
                if (!name.isEmpty() && !only.getFirst().isEmpty() && !only.contains(name)) continue;
                StringBuilder line = new StringBuilder();
                for (int lane = 0; lane < LANES.length; lane++) {
                    String kind = LANES[lane];
                    BlockPos from = start.offset(0, 8, 8 + lane * 10);
                    world.getServer().runOnServer(server -> { build(server.overworld(), from, kind); server.setDifficulty(Difficulty.PEACEFUL, true);
                        var player = world.getConnection().getServerPlayer();
                        player.setGameMode(GameType.SURVIVAL);
                        player.getInventory().clearContent();
                        player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
                        player.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 32));
                        player.setHealth(20);
                        player.getFoodData().setFoodLevel(20);
                        player.getFoodData().setSaturation(5);
                        player.teleportTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5); });
                    context.waitTicks(15);
                    Module module = name.isEmpty() ? null : context.computeOnClient(client -> AgalarHackClient.moduleManager.getModule(name));
                    context.runOnClient(client -> { if (module != null) module.setToggled(true, false); navigator.go("company", Goal.column(from.getX() + LONG, from.getZ())); });
                    int ticks = 0;
                    float least = 20;
                    while (ticks < MOST && context.computeOnClient(client -> navigator.active())) { context.waitTick(); ticks++; least = Math.min(least, context.computeOnClient(client -> client.player.getHealth())); }
                    Navigator.State state = context.computeOnClient(client -> navigator.state());
                    double far = context.computeOnClient(client -> client.player.getX()) - from.getX();
                    String problem = context.computeOnClient(client -> navigator.problem());
                    context.runOnClient(client -> { navigator.stop(); if (module != null) module.setToggled(false, false); });
                    line.append(String.format(java.util.Locale.ROOT, " | %s %s %d%s%s", kind, state, ticks, least < 20 ? " hurt to " + least : "", state == Navigator.State.ARRIVED ? "" : String.format(java.util.Locale.ROOT, " at %.1f %s", far, problem)));
                    context.waitTicks(5);
                }
                LOGGER.info("COMPANY {}{}", name.isEmpty() ? "nobody" : name, line);
            }
        }
    }

    private static void build(net.minecraft.server.level.ServerLevel level, BlockPos from, String kind) {
        for (int x = -3; x <= LONG + 3; x++) {
            int ground = kind.equals("steps") ? x < 6 ? 0 : x < 18 ? (x - 3) / 3 : x < 24 ? 4 : x < 27 ? 3 : x < 30 ? 2 : -1 : 0;
            for (int z = -2; z <= 2; z++) for (int y = -8; y <= 12; y++) {
                boolean wall = Math.abs(z) == 2 || x == -3 || x == LONG + 3;
                Block block = y < ground ? Blocks.STONE : wall && y < ground + 7 ? Blocks.BEDROCK : Blocks.AIR;
                if (kind.equals("water") && !wall && x >= 8 && x < 28 && y < 0 && y >= -3) block = Blocks.WATER;
                if (kind.equals("work") && !wall && x >= 8 && x < 10 && y < 6) block = y < 3 && y >= 0 ? Blocks.STONE : y >= 0 ? Blocks.BEDROCK : block;
                if (kind.equals("work") && !wall && x >= 18 && x < 23 && y < 0) block = Blocks.AIR;
                if (kind.equals("work") && y == -8) block = Blocks.BEDROCK;
                level.setBlock(from.offset(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
