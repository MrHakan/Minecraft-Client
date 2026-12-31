package me.mrhakan.agalarhack.services;

import java.util.List;
import java.util.Locale;
import me.mrhakan.agalarhack.services.SurvivalProgression.Goal;
import me.mrhakan.agalarhack.services.SurvivalProgression.Kind;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The part of AutoGrind that comes after diamond, in a generated world: builds and lights a portal, goes
 * through, digs up ancient debris, finds a bastion and the template in it, copies that, comes home and
 * smiths. It starts with what the earlier stages would have left it with. Eight of debris and of gold are
 * one load of a furnace, which is the least it smelts.
 *
 * <p>The bastion is put near the portal, on the side away from a fortress that is there, since a natural
 * one may be a thousand blocks off. Its chests are
 * the game's own but for one, which is sure to have the template. There are no monsters unless asked for.
 */
public final class NetherCampaignGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final String TEMPLATE = "netherite_upgrade_smithing_template";

    @Override public void runTest(ClientGameTestContext context) {
        int budget = Integer.getInteger("agalarhack.campaignTicks", 40_000), view = context.computeOnClient(client -> client.options.renderDistance().get());
        int width = context.computeOnClient(client -> client.getWindow().getScreenWidth()), height = context.computeOnClient(client -> client.getWindow().getScreenHeight());
        // Nobody looks at this one, and a small picture is drawn several times as fast.
        context.runOnClient(client -> { client.options.renderDistance().set(6); client.getWindow().setWindowed(320, 240); });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(NetherCampaignGameTest::wild).create()) {
            context.waitFor(client -> client.level != null && client.player != null && around(client), 6000);
            context.waitTicks(40);
            world.getServer().runOnServer(server -> {
                server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
                // A bastion is a gamble for anybody. What is asked here is whether every step leads to the next; how it
                // fights has scenarios of its own in AutoGrindLifeGameTest. With -Dagalarhack.nether=normal it has to do both.
                if (!System.getProperty("agalarhack.nether", "").contains("normal")) server.setDifficulty(Difficulty.PEACEFUL, true);
                var player = world.getConnection().getServerPlayer();
                // Where one spawns is up to chance, and not every such place has room for a portal.
                player.teleportTo(-103.5, player.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, -104, 1), 1.5);
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
                player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                for (ItemStack stack : new ItemStack[] { new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.DIAMOND_SHOVEL),
                        new ItemStack(Items.COOKED_BEEF, 48), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.OBSIDIAN, 14), new ItemStack(Items.FLINT_AND_STEEL), new ItemStack(Items.DIAMOND, 7),
                        new ItemStack(Items.RAW_GOLD, 8), new ItemStack(Items.COAL, 16), new ItemStack(Items.OAK_PLANKS, 32), new ItemStack(Items.STICK, 8), new ItemStack(Items.CRAFTING_TABLE), new ItemStack(Items.FURNACE), new ItemStack(Items.SMITHING_TABLE) }) player.addItem(stack);
                // For working on the bastion without digging for debris first: -Dagalarhack.nether=bastion.
                if (System.getProperty("agalarhack.nether", "").contains("bastion")) player.addItem(new ItemStack(Items.ANCIENT_DEBRIS, 8));
                player.inventoryMenu.broadcastChanges();
            });
            context.waitTicks(10);
            GrindExecutor grind = context.computeOnClient(client -> ClientServices.require(GrindExecutor.class));
            var started = context.computeOnClient(client -> grind.startSurvival(SurvivalProgression.Tier.MAX, List.of(new Goal(Kind.PORTAL, "Nether portal", 1), new Goal(Kind.NETHER, "enter Nether", 1),
                    new Goal(Kind.ITEM, "ancient_debris", 8), new Goal(Kind.ITEM, TEMPLATE, 2), new Goal(Kind.OVERWORLD, "return home", 1), new Goal(Kind.ITEM, "netherite_pickaxe", 1))));
            if (started != GrindExecutor.StartResult.STARTED) throw new AssertionError("could not start: " + started);
            String last = "";
            boolean bastion = false, standing = true;
            BlockPos arrived = null, stood = null;
            String doing = "";
            int since = 0;
            int tick = 0, paused = 0, burnt = -1000;
            for (; tick < budget; tick++) {
                context.waitTick();
                TaskRunner.State state = context.computeOnClient(client -> grind.state());
                if (state == TaskRunner.State.DONE || state == TaskRunner.State.FAILED || state == TaskRunner.State.IDLE && !context.computeOnClient(client -> grind.running())) break;
                paused = state == TaskRunner.State.NEEDS_MOVEMENT && !context.computeOnClient(client -> grind.retries()) ? paused + 1 : 0;
                if (paused > 200) break;
                if (!bastion && context.computeOnClient(client -> client.level != null && client.level.dimension() == Level.NETHER && client.player != null)) {
                    bastion = true;
                    LOGGER.info("  through the portal after {} ticks", tick);
                    arrived = world.getServer().computeOnServer(server -> world.getConnection().getServerPlayer().blockPosition().immutable());
                    placeBastion(context, world);
                }
                String burning = context.computeOnClient(client -> client.player == null || !client.player.isAlive() || !client.player.isInLava() ? null : lavaAround(client));
                if (burning != null && tick - burnt > 100) LOGGER.info("  [{}] IN LAVA | {} | {}", tick, where(context, grind), burning);
                if (burning != null) burnt = tick;
                if (arrived != null && standing && tick % 20 == 0) {
                    BlockPos at = arrived;
                    String gone = world.getServer().computeOnServer(server -> portal(server.getLevel(Level.NETHER), at));
                    if (gone != null) { standing = false; LOGGER.info("  [{}] THE PORTAL IS GONE | {} | {}", tick, where(context, grind), gone); }
                }
                String now = context.computeOnClient(client -> client.player == null ? "between worlds" : grind.completed() + "/" + grind.total() + " " + (state == TaskRunner.State.NEEDS_MOVEMENT ? "PAUSED " + grind.blockedReason() : grind.currentTask()));
                if (!now.replaceAll("[0-9]+", "").equals(last.replaceAll("[0-9]+", "")) || tick % 1000 == 999) LOGGER.info("  [{}] {} | {}", tick, now, where(context, grind));
                last = now;
                // Half an hour of standing about says no more than three minutes of it.
                BlockPos at = context.computeOnClient(client -> client.player == null ? null : client.player.blockPosition().immutable());
                if (at == null || stood == null || !at.closerThan(stood, 3) || !now.equals(doing)) { stood = at; doing = now; since = tick; }
                if (tick - since > 4000) throw new AssertionError("stood at " + at + " for 4000 ticks: " + now + " | " + where(context, grind));
            }
            TaskRunner.State end = context.computeOnClient(client -> grind.state());
            String why = context.computeOnClient(client -> grind.failure() + " / " + grind.blockedReason());
            boolean smithed = context.computeOnClient(client -> grind.items.count("netherite_pickaxe") > 0);
            LOGGER.info("AutoGrind through the Nether: {} after {} ticks and {} deaths, {}", end, tick, context.<Integer, RuntimeException>computeOnClient(client -> grind.revival.deaths()), smithed ? "with a netherite pickaxe" : "without a netherite pickaxe");
            context.runOnClient(client -> grind.stop());
            if (end != TaskRunner.State.DONE || !smithed) throw new AssertionError("ended " + end + " after " + tick + " of " + budget + " ticks at " + last + ": " + why);
        } finally {
            context.runOnClient(client -> { client.options.renderDistance().set(view); client.getWindow().setWindowed(width, height); });
        }
    }

    private static void placeBastion(ClientGameTestContext context, TestSingleplayerContext world) {
        String placed = world.getServer().computeOnServer(server -> {
            ServerLevel nether = server.getLevel(Level.NETHER);
            BlockPos at = world.getConnection().getServerPlayer().blockPosition().offset(-130, 0, -20);
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) nether.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            var source = server.createCommandSourceStack().withLevel(nether).withSuppressedOutput();
            server.getCommands().performPrefixedCommand(source, "place structure minecraft:bastion_remnant " + at.getX() + " " + at.getY() + " " + at.getZ());
            List<ChestBlockEntity> chests = new java.util.ArrayList<>();
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) nether.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z).getBlockEntities().values().forEach(entity -> { if (entity instanceof ChestBlockEntity chest) chests.add(chest); });
            if (chests.isEmpty()) return null;
            ChestBlockEntity sure = chests.get(chests.size() / 2);
            sure.setLootTable(null, 0);
            sure.setItem(13, new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
            return chests.size() + " chests around " + at.toShortString() + ", the sure one at " + sure.getBlockPos().toShortString();
        });
        if (placed == null) throw new AssertionError("no bastion could be placed, so there is nothing to find");
        LOGGER.info("  a bastion with {}", placed);
    }

    private static String where(ClientGameTestContext context, GrindExecutor grind) {
        return context.computeOnClient(client -> client.player == null ? "" : String.format(Locale.ROOT, "%s in %s hp %.0f food %d, %s %s%s", client.player.blockPosition().toShortString(), client.level.dimension().identifier().getPath(), client.player.getHealth(),
                client.player.getFoodData().getFoodLevel(), grind.navigator.state(), grind.navigator.problem(), grind.harvester.active() ? ", " + grind.harvester.describe() : ""));
    }

    /** Null while there is a portal around, or not loaded. Otherwise what is there instead, layer by layer. */
    private static String portal(ServerLevel nether, BlockPos at) {
        if (!nether.isLoaded(at)) return null;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-5, -4, -5), at.offset(5, 5, 5))) if (nether.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL)) return null;
        StringBuilder map = new StringBuilder("around " + at.toShortString());
        for (int y = -2; y <= 4; y++) {
            map.append(" y").append(at.getY() + y).append(':');
            for (int z = -3; z <= 3; z++) {
                map.append(' ');
                for (int x = -4; x <= 4; x++) {
                    var state = nether.getBlockState(at.offset(x, y, z));
                    map.append(state.is(net.minecraft.world.level.block.Blocks.OBSIDIAN) ? 'O' : !state.getFluidState().isEmpty() ? 'L' : state.isAir() ? '.' : '#');
                }
            }
        }
        return map.toString();
    }

    /** Five by five around the player, from the ground up: how it came to be standing in lava. */
    private static String lavaAround(net.minecraft.client.Minecraft client) {
        StringBuilder map = new StringBuilder();
        BlockPos at = client.player.blockPosition();
        for (int y = -1; y <= 3; y++) {
            map.append(" y").append(at.getY() + y).append(':');
            for (int z = -3; z <= 3; z++) {
                map.append(' ');
                for (int x = -3; x <= 3; x++) {
                    var state = client.level.getBlockState(at.offset(x, y, z));
                    var fluid = state.getFluidState();
                    map.append(!fluid.isEmpty() ? fluid.isSource() ? 'S' : 'f' : state.isAir() ? '.' : state.is(net.minecraft.world.level.block.Blocks.ANCIENT_DEBRIS) ? 'D' : state.getBlock() instanceof net.minecraft.world.level.block.FallingBlock ? 'g' : '#');
                }
            }
        }
        return map.toString();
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
        settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(settings.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL)));
    }
}
