package me.mrhakan.agalarhack.services;

import java.util.List;
import me.mrhakan.agalarhack.services.nav.Goal;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** AutoGrind travelling on its own: a long way out, gathering there, losing a tool, coming home through a door, and hunting beyond sight. */
public final class TravelCampaignGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        Navigator navigator = ClientServices.require(Navigator.class);
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true).create()) {
            context.runOnClient(c -> c.options.renderDistance().set(4));
            world.getServer().runOnServer(s -> s.getPlayerList().setViewDistance(4));
            world.getConnection().waitForChunksRender();
            BlockPos base = world.getServer().computeOnServer(s -> world.getConnection().getServerPlayer().blockPosition());
            BlockPos remote = base.offset(384, 0, 0), chest = base.offset(2, 0, 0);
            world.getServer().runOnServer(s -> {
                var player = world.getConnection().getServerPlayer(); var level = player.level();
                player.setGameMode(GameType.SURVIVAL); player.setHealth(player.getMaxHealth()); player.getFoodData().setFoodLevel(20);
                for (int x = -3; x <= 392; x++) for (int z = -4; z <= 4; z++) {
                    level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                    for (int y = 0; y <= 10; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
                // A room forces the return path through a real wooden door to the chest.
                for (int x = 0; x <= 6; x++) for (int z = -2; z <= 2; z++) {
                    if (x == 0 || x == 6 || z == -2 || z == 2) for (int y = 0; y <= 2; y++)
                        level.setBlockAndUpdate(base.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState());
                    level.setBlockAndUpdate(base.offset(x, 3, z), Blocks.OAK_PLANKS.defaultBlockState());
                }
                var door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
                level.setBlockAndUpdate(base.offset(6, 0, 0), door);
                level.setBlockAndUpdate(base.offset(6, 1, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
                level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
                for (int x = 2; x <= 6; x++) {
                    level.setBlockAndUpdate(remote.offset(x, 0, 1), Blocks.IRON_ORE.defaultBlockState());
                    level.setBlockAndUpdate(remote.offset(x, 0, -1), Blocks.DIAMOND_ORE.defaultBlockState());
                }
                player.teleportTo(base.getX() + 8.5, base.getY(), base.getZ() + 0.5);
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
                player.getInventory().setItem(1, new ItemStack(Items.COOKED_BEEF, 24));
                player.getInventory().setItem(9, new ItemStack(Items.OAK_PLANKS, 64));
                player.getInventory().setSelectedSlot(0); player.inventoryMenu.broadcastChanges();
            });
            context.waitTicks(30);
            GrindExecutor g = context.computeOnClient(c -> ClientServices.require(GrindExecutor.class));
            SurvivalTasks upkeep = new SurvivalTasks(g, SurvivalProgression.Tier.IRON, base);
            context.runOnClient(c -> g.autoTravel(true));
            travel(context, g, upkeep, remote, 4000);
            context.waitTicks(100);
            if (context.computeOnClient(c -> c.level.getChunkSource().getChunkNow(chest.getX() >> 4, chest.getZ() >> 4) != null))
                throw new AssertionError("Return fixture did not unload the base chunk");
            context.runOnClient(c -> {
                if (g.start("raw_iron", 1) != GrindExecutor.StartResult.STARTED) throw new AssertionError("Remote mining did not start");
            });
            for (int i = 0; i < 600 && context.computeOnClient(c -> g.running()); i++) context.waitTicks(1);
            if (context.computeOnClient(c -> g.state()) != TaskRunner.State.DONE || context.computeOnClient(c -> g.items.count("raw_iron")) < 1)
                throw new AssertionError("Remote mining failed: " + context.computeOnClient(c -> g.blockedReason()) + " / " + context.computeOnClient(c -> g.failure()));
            // Lose harvesting capability mid-goal, then rebuild through shared station/click services.
            world.getServer().runOnServer(s -> {
                var player = world.getConnection().getServerPlayer();
                ItemStack worn = new ItemStack(Items.IRON_PICKAXE); worn.setDamageValue(worn.getMaxDamage() - 2);
                player.getInventory().setItem(0, worn);
                player.getInventory().setItem(2, new ItemStack(Items.STONE_PICKAXE));
                player.getInventory().setItem(3, new ItemStack(Items.IRON_INGOT, 3));
                player.getInventory().setItem(4, new ItemStack(Items.STICK, 2));
                player.getInventory().setItem(5, new ItemStack(Items.CRAFTING_TABLE));
                player.inventoryMenu.broadcastChanges();
            });
            context.waitTicks(20);
            TaskRunner repair = new TaskRunner();
            context.runOnClient(c -> repair.start(List.of(new SurvivalTasks.ItemGoalTask(g, "diamond", 4, false))));
            for (int i = 0; i < 1200 && repair.running(); i++) {
                context.runOnClient(c -> { if (!upkeep.maintain()) repair.tick(); }); context.waitTicks(1);
            }
            if (repair.state() != TaskRunner.State.DONE || context.computeOnClient(c -> g.items.count("iron_pickaxe")) < 1)
                throw new AssertionError("Tool replacement failed: " + repair.state() + " / " + repair.currentTask()
                        + " / " + repair.blockedReason() + " / " + repair.failure() + " diamonds=" + context.computeOnClient(c -> g.items.count("diamond")));
            TaskRunner storage = new TaskRunner();
            context.runOnClient(c -> storage.start(List.of(new SurvivalTasks.StorageTask(g, List.of(chest)))));
            for (int i = 0; i < 5000 && storage.running(); i++) {
                context.runOnClient(c -> { if (!upkeep.maintain()) storage.tick(); }); context.waitTicks(1);
            }
            if (storage.state() != TaskRunner.State.DONE) throw new AssertionError("Return and storage failed: " + storage.blockedReason() + " / " + storage.failure());
            int deposited = world.getServer().computeOnServer(s -> {
                var entity = (net.minecraft.world.level.block.entity.ChestBlockEntity) world.getConnection().getServerPlayer().level().getBlockEntity(chest);
                int total = 0; for (int i = 0; i < 27; i++) if (entity.getItem(i).is(Items.OAK_PLANKS)) total += entity.getItem(i).getCount();
                return total;
            });
            if (deposited != 32 || context.computeOnClient(c -> g.items.count("planks")) != 32
                    || !context.computeOnClient(c -> c.player.containerMenu.getCarried().isEmpty()))
                throw new AssertionError("Return journey did not preserve plank/cursor accounting");
            boolean roomIntact = world.getServer().computeOnServer(s -> {
                var level = world.getConnection().getServerPlayer().level();
                for (int x = 0; x <= 6; x++) for (int z = -2; z <= 2; z++) {
                    if (!level.getBlockState(base.offset(x, 3, z)).is(Blocks.OAK_PLANKS)) return false;
                    if (x == 0 || x == 6 || z == -2 || z == 2) for (int y = 0; y <= 2; y++) {
                        if (x == 6 && z == 0 && y < 2) continue;
                        if (!level.getBlockState(base.offset(x, y, z)).is(Blocks.OAK_PLANKS)) return false;
                    }
                }
                return true;
            });
            if (!roomIntact) throw new AssertionError("Return access damaged the room instead of using its door");
            context.waitTicks(20);
            context.runOnClient(c -> {
                g.stop();
                BlockPos adjacent = c.player.blockPosition().offset(1, 0, 0);
                if (!g.travel.moveTo(adjacent) || !navigator.active()) throw new AssertionError("Adjacent exact goal did not start");
                g.travel.cancelMovement();
                if (navigator.active()) throw new AssertionError("Cancelling did not stop the journey");
            });
            context.waitTicks(20);
            context.runOnClient(c -> {
                g.stop();
                if (!g.travel.moveTo(remote)) throw new AssertionError("Ownership fixture did not start");
                navigator.go("goto", Goal.at(base.getX() + 8, base.getY(), base.getZ()));
                if (g.travel.moveTo(remote)) throw new AssertionError("AutoGrind took a journey that was no longer its own");
                g.travel.cancelMovement();
                if (!navigator.owns("goto") || !navigator.active()) throw new AssertionError("AutoGrind cancelled a journey that was not its own");
                navigator.stop(); g.stop();
            });
            pickUpOutOfReach(context, world, g, base);
            huntBeyondSight(context, world, g, upkeep, base);
            org.slf4j.LoggerFactory.getLogger("agalarhack-gametest").info("AutoGrind travel: 384-block journey, remote mining, mid-goal tool rebuilding, unloaded-base return, door/chest access, leaving another journey alone, a drop just out of reach and hunting lookouts passed");
        }
    }
    /**
     * D4: with no animal in sight, hunting walks its lookouts instead of pausing. The only cow is
     * 100 blocks down the corridor, which at a view distance of four chunks the client has not
     * even loaded; the first lookout, 48 blocks east, brings it into sight.
     */
    private static void huntBeyondSight(ClientGameTestContext context, TestSingleplayerContext world, GrindExecutor g,
            SurvivalTasks upkeep, BlockPos base) {
        BlockPos start = base.offset(150, 0, 0), cowAt = base.offset(250, 0, 0);
        world.getServer().runOnServer(s -> {
            var player = world.getConnection().getServerPlayer(); var level = player.level();
            List<net.minecraft.world.entity.Entity> animals = new java.util.ArrayList<>();
            for (var entity : level.getAllEntities()) if (entity instanceof net.minecraft.world.entity.animal.Animal) animals.add(entity);
            animals.forEach(net.minecraft.world.entity.Entity::discard);
            var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (cow == null) throw new AssertionError("could not create the cow");
            cow.setPos(cowAt.getX() + 0.5, cowAt.getY(), cowAt.getZ() + 0.5);
            cow.setNoAi(true);
            if (!level.addFreshEntity(cow)) throw new AssertionError("could not place the cow");
            player.teleportTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
            // The upkeep that runs before every hunt tick pauses, and so holds the hunt still, on low
            // health, hunger or fewer than two free slots. What the earlier scenarios leave behind
            // differs between machines (CI failed here twice with the hunt never ticking), so the
            // scenario starts from a known state rather than inheriting one.
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(5.0f);
            player.getInventory().clearContent();
            player.containerMenu.broadcastChanges();
        });
        world.getConnection().waitForChunksRender();
        context.waitTicks(40);
        if (context.computeOnClient(c -> {
            for (var entity : c.level.entitiesForRendering()) if (entity instanceof net.minecraft.world.entity.animal.Animal) return true;
            return false;
        })) throw new AssertionError("The cow was already in sight; the scenario proves nothing");
        int before = context.computeOnClient(c -> g.items.count("beef"));
        TaskRunner hunt = new TaskRunner();
        context.runOnClient(c -> hunt.start(List.of(new SurvivalTasks.HuntTask(g, "beef", before + 1))));
        for (int i = 0; i < 3000 && hunt.running(); i++) {
            context.runOnClient(c -> { if (!upkeep.maintain()) hunt.tick(); }); context.waitTicks(1);
        }
        if (hunt.state() != TaskRunner.State.DONE) {
            String player = context.computeOnClient(c -> "health=" + c.player.getHealth() + " food="
                    + c.player.getFoodData().getFoodLevel() + " free slots="
                    + c.player.getInventory().getNonEquipmentItems().stream().filter(net.minecraft.world.item.ItemStack::isEmpty).count()
                    + " grind paused=" + g.blockedReason());
            throw new AssertionError("Hunting beyond sight failed: " + hunt.state() + " / " + hunt.currentTask() + " / "
                    + hunt.blockedReason() + " / " + hunt.failure() + " / " + player);
        }
        context.runOnClient(c -> g.stop());
    }

    /**
     * What an animal leaves lies at the far edge of the next block: beside the player by any count of blocks,
     * and half a block further away than the game picks things up from. It used to be given up after two seconds.
     */
    private static void pickUpOutOfReach(ClientGameTestContext context, TestSingleplayerContext world, GrindExecutor g, BlockPos base) {
        BlockPos start = base.offset(120, 0, 0);
        world.getServer().runOnServer(s -> {
            var player = world.getConnection().getServerPlayer();
            player.teleportTo(start.getX() + 0.02, start.getY(), start.getZ() + 0.5);
            player.getInventory().clearContent();
            player.containerMenu.broadcastChanges();
        });
        world.getConnection().waitForChunksRender();
        context.waitTicks(20);
        world.getServer().runOnServer(s -> {
            var level = world.getConnection().getServerPlayer().level();
            var beef = new net.minecraft.world.entity.item.ItemEntity(level, start.getX() + 1.93, start.getY(), start.getZ() + 0.5, new ItemStack(Items.BEEF), 0, 0, 0);
            if (!level.addFreshEntity(beef)) throw new AssertionError("could not place the beef");
        });
        context.waitTicks(20);
        if (context.computeOnClient(c -> g.items.count("beef")) != 0) throw new AssertionError("The beef was already within reach; the scenario proves nothing");
        SurvivalTasks.HuntTask hunt = context.computeOnClient(c -> new SurvivalTasks.HuntTask(g, "beef", 1));
        context.runOnClient(c -> hunt.drop = start.offset(1, 0, 0));
        // Once it gives the drop up it goes looking for other animals, and may well walk over this one on the way.
        for (int took = 0; took < 100 && context.computeOnClient(c -> hunt.drop != null && !hunt.satisfied()); took++) {
            context.runOnClient(c -> hunt.tick());
            context.waitTicks(1);
        }
        boolean got = context.computeOnClient(c -> hunt.satisfied());
        context.runOnClient(c -> { hunt.cancel(); g.stop(); });
        if (!got) throw new AssertionError("Left the beef lying just out of reach");
    }

    private static void travel(ClientGameTestContext context, GrindExecutor g, SurvivalTasks upkeep, BlockPos target, int budget) {
        for (int i = 0; i < budget; i++) {
            if (context.computeOnClient(c -> c.player.blockPosition().closerThan(target, 1.5))) {
                context.runOnClient(c -> g.travel.cancelMovement()); return;
            }
            context.runOnClient(c -> {
                if (upkeep.maintain()) return;
                if (!g.travel.moveTo(target)) throw new AssertionError(g.travel.movementProblem("Travel could not start"));
            });
            context.waitTicks(1);
        }
        throw new AssertionError("Travel exceeded its budget");
    }
}
