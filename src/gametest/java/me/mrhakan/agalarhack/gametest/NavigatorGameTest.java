package me.mrhakan.agalarhack.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.nav.Goal;
import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import me.mrhakan.agalarhack.services.nav.Route;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gamerules.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sends the navigator over a set of obstacle courses in a running game, one for each thing it can do,
 * and over the things that go wrong on the way.
 *
 * <p>Every course is built high in the air, so there is no ground to fall back on and a wrong step
 * shows. A course is passed by standing on the goal, alive, in the time it ought to take.
 */
public final class NavigatorGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int LENGTH = 44, WIDTH = 8, DEPTH = 26, HEIGHT = 16;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private BlockPos base;
    private final Map<String, String> failures = new LinkedHashMap<>();
    private final List<String> passed = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(true).create()) {
            world = opened;
            world.getConnection().waitForChunksRender();
            onServer(player -> {
                var server = player.level().getServer();
                server.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, server);
                server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
                server.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
            });
            BlockPos spawn = context.computeOnClient(client -> client.player.blockPosition());
            base = new BlockPos(spawn.getX() + 8, 100, spawn.getZ() + 8);
            Map<String, Runnable> parts = new LinkedHashMap<>();
            parts.put("walking", this::walking);
            parts.put("making", this::making);
            parts.put("water", this::water);
            parts.put("trouble", this::trouble);
            parts.put("gathering", this::gathering);
            parts.put("errands", this::errands);
            // For working on one of them: -Dagalarhack.courses=gathering. Without it, all of them.
            String only = System.getProperty("agalarhack.courses", "");
            parts.forEach((name, part) -> { if (only.isEmpty() || only.contains(name)) part.run(); });
        }
        LOGGER.info("Navigator courses passed ({}): {}", passed.size(), String.join(", ", passed));
        if (!failures.isEmpty()) {
            StringBuilder report = new StringBuilder("Navigator: " + failures.size() + " courses failed");
            failures.forEach((name, reason) -> report.append("\n  ").append(name).append(": ").append(reason));
            throw new AssertionError(report.toString());
        }
    }

    // ---------------------------------------------------------------- getting about

    private void walking() {
        course("runs forty blocks in a straight line", 190, () -> { }, () -> to(40, 1, 0));

        course("finds its way through a maze", 420, () -> {
            for (int i = 0; i < 5; i++) {
                box(5 + i * 6, 1, -WIDTH, 5 + i * 6, 3, WIDTH, Blocks.BEDROCK);
                int gap = i % 2 == 0 ? -WIDTH + 1 : WIDTH - 1;
                box(5 + i * 6, 1, gap, 5 + i * 6, 2, gap, Blocks.AIR);
            }
        }, () -> to(36, 1, 0));

        course("goes up and down steps", 260, () -> {
            for (int i = 1; i <= 6; i++) box(4 + i, 1, -WIDTH, 4 + i, i, WIDTH, Blocks.BEDROCK);
            for (int i = 1; i <= 6; i++) box(16 - i, 1, -WIDTH, 16 - i, i, WIDTH, Blocks.BEDROCK);
        }, () -> to(24, 1, 0));

        course("walks up stairs and over slabs", 200, () -> {
            for (int i = 0; i < 4; i++) {
                for (int z = -WIDTH; z <= WIDTH; z++) set(5 + i, 1 + i, z, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                if (i > 0) box(5 + i, 1, -WIDTH, 5 + i, i, WIDTH, Blocks.OAK_PLANKS);
            }
            box(9, 1, -WIDTH, 14, 4, WIDTH, Blocks.OAK_PLANKS);
            box(10, 5, -WIDTH, 12, 5, WIDTH, Blocks.OAK_SLAB);
        }, () -> to(14, 5, 3));

        for (int gap = 1; gap <= 2; gap++) {
            int wide = gap;
            course("leaps a gap of " + gap + " with a wall in the back", 160, () -> {
                box(1, -DEPTH, -WIDTH, wide, 0, WIDTH, Blocks.AIR);
                box(-1, 1, -1, -1, 3, 1, Blocks.STONE);
                box(0, 1, -1, 0, 3, -1, Blocks.STONE);
                box(0, 1, 1, 0, 3, 1, Blocks.STONE);
            }, () -> to(10, 1, 0));
        }
        for (int gap = 1; gap <= 3; gap++) {
            int wide = gap;
            course("leaps a gap of " + gap, 160, () -> box(8, -DEPTH, -WIDTH, 7 + wide, 0, WIDTH, Blocks.AIR), () -> to(16, 1, 0));
        }

        course("climbs a ladder and comes down another", 420, () -> {
            box(8, 1, -WIDTH, 12, 8, WIDTH, Blocks.BEDROCK);
            for (int y = 1; y <= 8; y++) {
                set(7, y, 0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
                set(13, y, 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
            }
        }, () -> to(18, 1, 2));

        // Shut, a door is a sheet along the side it was placed from. From behind, that is the far side of its block.
        for (Direction facing : new Direction[] { Direction.EAST, Direction.WEST }) course("opens a wooden door " + (facing == Direction.EAST ? "from the front" : "from behind"), 140, () -> {
            box(6, 1, -WIDTH, 6, 3, WIDTH, Blocks.BEDROCK);
            BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing);
            set(6, 1, 0, door);
            set(6, 2, 0, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }, () -> to(12, 1, 0));

        course("opens a gate", 140, () -> {
            box(6, 1, -WIDTH, 6, 3, WIDTH, Blocks.BEDROCK);
            box(6, 1, 0, 6, 2, 0, Blocks.AIR);
            set(6, 1, 0, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(net.minecraft.world.level.block.FenceGateBlock.FACING, Direction.EAST));
        }, () -> to(12, 1, 0));
    }

    // ---------------------------------------------------------------- digging and building

    private void making() {
        course("digs a tunnel", 700, () -> {
            box(5, 1, -WIDTH, 12, 6, WIDTH, Blocks.STONE);
            give(Items.IRON_PICKAXE, 1);
        }, () -> to(18, 1, 0));

        course("fetches the pickaxe out of the pack", 700, () -> {
            box(5, 1, -WIDTH, 9, 6, WIDTH, Blocks.STONE);
            onServer(player -> player.getInventory().setItem(20, new ItemStack(Items.IRON_PICKAXE)));
        }, () -> to(14, 1, 0));

        course("digs down", 500, () -> {
            box(-3, -12, -3, 6, 0, 3, Blocks.STONE);
            give(Items.IRON_PICKAXE, 1);
        }, () -> to(2, -9, 0));

        course("digs through gravel that keeps falling", 500, () -> {
            box(5, 1, -WIDTH, 7, 5, WIDTH, Blocks.GRAVEL);
            box(5, 6, -WIDTH, 7, 6, WIDTH, Blocks.BEDROCK);
            give(Items.IRON_SHOVEL, 1);
        }, () -> to(12, 1, 0));

        course("bridges six blocks of nothing", 460, () -> {
            box(8, -DEPTH, -WIDTH, 13, 0, WIDTH, Blocks.AIR);
            give(Items.COBBLESTONE, 32);
        }, () -> to(18, 1, 0));

        course("bridges on from the back of the last block", 420, () -> {
            box(1, -DEPTH, -WIDTH, 6, 0, WIDTH, Blocks.AIR);
            onServer(player -> player.teleportTo(base.getX() + 0.3, base.getY() + 1, base.getZ() + 0.5));
            give(Items.COBBLESTONE, 32);
        }, () -> to(9, 1, 0));

        course("bridges over lava", 560, () -> {
            box(8, 0, -WIDTH, 13, 0, WIDTH, Blocks.LAVA);
            box(8, -1, -WIDTH, 13, -1, WIDTH, Blocks.BEDROCK);
            give(Items.DIRT, 32);
        }, () -> to(18, 1, 0));

        course("pillars up from on top of a furnace without opening it", 460, () -> {
            box(5, 1, -WIDTH, LENGTH, 7, WIDTH, Blocks.BEDROCK);
            box(1, 1, -1, 4, 6, 1, Blocks.BEDROCK);
            box(1, 2, 0, 1, 6, 0, Blocks.AIR);
            set(1, 1, 0, Blocks.FURNACE.defaultBlockState());
            box(-1, 1, -1, 0, 1, 1, Blocks.BEDROCK);
            box(-1, 2, -1, -1, 5, 1, Blocks.BEDROCK);
            box(0, 2, -1, 0, 5, -1, Blocks.BEDROCK);
            box(0, 2, 1, 0, 5, 1, Blocks.BEDROCK);
            onServer(player -> player.teleportTo(base.getX() + 0.5, base.getY() + 2, base.getZ() + 0.5));
            box(0, 1, 0, 0, 1, 0, Blocks.FURNACE);
            give(Items.COBBLESTONE, 32);
        }, () -> to(7, 8, 0));

        // Where somebody stands no block can be placed, and down there neither of the two can step aside.
        course("gets out of a hole it shares with a piglin", 700, () -> {
            box(5, 1, -WIDTH, LENGTH, 2, WIDTH, Blocks.BEDROCK);
            box(-6, 1, -WIDTH, 4, 2, WIDTH, Blocks.BEDROCK);
            box(0, 1, 0, 0, 2, 0, Blocks.AIR);
            box(0, 2, 1, 0, 2, 1, Blocks.AIR);
            give(Items.COBBLESTONE, 32);
            onServer(player -> {
                player.teleportTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5);
                var piglin = net.minecraft.world.entity.EntityTypes.PIGLIN.spawn(player.level(), base.offset(0, 1, 0), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                piglin.setImmuneToZombification(true);
                piglin.setPersistenceRequired();
                piglin.setBaby(true);
                piglin.setNoAi(true);
            });
        }, () -> to(12, 3, 0));

        course("pillars up out of a pit", 460, () -> {
            box(5, 1, -WIDTH, LENGTH, 6, WIDTH, Blocks.BEDROCK);
            give(Items.COBBLESTONE, 32);
        }, () -> to(8, 7, 0));
    }

    // ---------------------------------------------------------------- water

    private void water() {
        course("swims across and gets out", 320, () -> {
            box(6, -3, -WIDTH, 14, 0, WIDTH, Blocks.WATER);
            box(6, -4, -WIDTH, 14, -4, WIDTH, Blocks.BEDROCK);
        }, () -> to(20, 1, 0));

        // At the surface this much water takes three hundred ticks.
        course("swims a lake under water, and fast", 270, () -> {
            box(4, -4, -WIDTH, 38, 0, WIDTH, Blocks.WATER);
            box(4, -5, -WIDTH, 38, -5, WIDTH, Blocks.BEDROCK);
        }, () -> to(41, 1, 0));

        refused("does not dive for what is too deep for one breath", () -> {
            box(5, -23, -2, 9, 0, 2, Blocks.BEDROCK);
            box(6, -22, -1, 8, 0, 1, Blocks.WATER);
        }, () -> to(7, -22, 0));

        course("comes up for air before going on", 420, () -> {
            box(-3, -14, -3, 12, 0, 3, Blocks.BEDROCK);
            box(-2, -13, -2, 11, 0, 2, Blocks.WATER);
            onServer(player -> {
                player.teleportTo(base.getX() + 0.5, base.getY() - 13, base.getZ() + 0.5);
                player.setAirSupply(120);
            });
        }, () -> to(20, 1, 0));

        course("jumps down twenty blocks into water", 260, () -> {
            box(5, -DEPTH, -WIDTH, LENGTH, 0, WIDTH, Blocks.AIR);
            box(3, -22, -WIDTH, 20, -22, WIDTH, Blocks.BEDROCK);
            box(5, -21, -2, 7, -20, 2, Blocks.WATER);
            box(5, -21, 3, 7, -20, 3, Blocks.BEDROCK);
            box(5, -21, -3, 7, -20, -3, Blocks.BEDROCK);
            box(8, -21, -3, 20, -20, 3, Blocks.BEDROCK);
            box(4, -21, -3, 4, -20, 3, Blocks.BEDROCK);
        }, () -> to(12, -19, 0));

        currents();
    }

    /** Water that runs, and against the player. */
    private void currents() {
        // Ice outside as deep as the lintel, and the hole in it off to one side: out along the door jamb, then.
        course("goes out at a doorway the sea comes in at", 300, () -> {
            room(3);
            sea(3);
            box(5, 3, -4, 15, 3, WIDTH, Blocks.ICE);
        }, () -> to(6, 4, -2));

        course("goes out under a lintel with water up to it", 300, () -> {
            room(2);
            sea(2);
        }, () -> to(18, 3, 0));

        // Straight on the water runs at the player, two to the side it stands still. Either is as long as the other.
        course("keeps out of the way of running water when there is another", 260, () -> {
            box(4, 1, -WIDTH - 1, 12, 3, WIDTH + 1, Blocks.BEDROCK);
            box(4, 1, 0, 11, 3, 0, Blocks.AIR);
            box(12, 2, 0, 12, 3, 0, Blocks.AIR);
            box(4, 0, 2, 11, 0, 2, Blocks.WATER);
            box(4, -1, 2, 11, -1, 2, Blocks.BEDROCK);
            box(4, 1, 2, 12, 3, 2, Blocks.AIR);
            onServer(player -> player.level().setBlockAndUpdate(base.offset(11, 1, 0), Blocks.WATER.defaultBlockState()));
            context.waitTicks(60);
        }, () -> to(18, 1, 0), tick -> {
            if (context.computeOnClient(client -> client.player.getX() > base.getX() + 6 && client.player.getX() < base.getX() + 11 && client.player.getZ() < base.getZ() + 1)) throw new AssertionError("went against the water");
        });
    }

    /** Seven by seven inside, with the player in the middle and a doorway three wide in the wall towards +x. */
    private void room(int high) {
        box(-4, 1, -4, 4, 4, 4, Blocks.BEDROCK);
        box(-3, 1, -3, 3, 3, 3, Blocks.AIR);
        box(4, 1, -1, 4, high, 1, Blocks.AIR);
    }

    /** Water outside that doorway with a shore all round, left to run in until it runs no further. */
    private void sea(int deep) {
        box(5, 1, -WIDTH, 22, deep, WIDTH, Blocks.BEDROCK);
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(5, 1, -WIDTH + 1), base.offset(15, deep, WIDTH - 1))) player.level().setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        });
        context.waitTicks(60);
    }

    // ---------------------------------------------------------------- when it does not go to plan

    private void trouble() {
        refused("knows when there is no way", () -> {
            box(6, 1, -WIDTH, 6, HEIGHT, WIDTH, Blocks.BEDROCK);
            box(-4, 1, -WIDTH - 1, 6, HEIGHT, -WIDTH - 1, Blocks.BEDROCK);
            box(-4, 1, WIDTH + 1, 6, HEIGHT, WIDTH + 1, Blocks.BEDROCK);
            box(-5, 1, -WIDTH, -5, HEIGHT, WIDTH, Blocks.BEDROCK);
            box(-5, 5, -WIDTH - 1, 6, 5, WIDTH + 1, Blocks.BEDROCK);
        }, () -> to(12, 1, 0));

        guarded("gets into a portal from above and leaves its frame whole", () -> {
            reset();
            box(6, 1, 0, 6, 5, 3, Blocks.OBSIDIAN);
            // Steps down beside it, which are the longer way and the only right one.
            box(5, 1, 4, 7, 3, 4, Blocks.STONE);
            box(5, 1, 5, 7, 1, 5, Blocks.STONE);
            onServer(player -> {
                var lit = Blocks.NETHER_PORTAL.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z);
                for (int z = 1; z <= 2; z++) for (int y = 2; y <= 4; y++) player.level().setBlock(base.offset(6, y, z), lit, net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
                player.teleportTo(base.getX() + 6.5, base.getY() + 6, base.getZ() + 1.5);
            });
            give(Items.DIAMOND_PICKAXE, 1);
            settle();
            context.waitTicks(5);
            Goal inside = to(6, 2, 1);
            context.runOnClient(client -> navigator().go("test", inside));
            int tick = 0;
            while (tick++ < 400 && context.computeOnClient(client -> navigator().active())) context.waitTick();
            Navigator.State state = context.computeOnClient(client -> navigator().state());
            context.runOnClient(client -> navigator().stop());
            int frame = world.getServer().computeOnServer(server -> {
                int count = 0;
                for (BlockPos pos : BlockPos.betweenClosed(base.offset(6, 1, 0), base.offset(6, 5, 3))) if (level().getBlockState(pos).is(Blocks.OBSIDIAN)) count++;
                return count;
            });
            LOGGER.info("    gets into a portal from above: {} in {} ticks, {} of 14 blocks of its frame", state, tick, frame);
            return frame == 14 && state == Navigator.State.ARRIVED ? null : state + " with " + frame + " of 14 blocks of the frame left";
        });

        refused("leaves an iron door and a house alone", () -> {
            box(-5, 1, -WIDTH - 1, 6, 4, WIDTH + 1, Blocks.OAK_PLANKS);
            box(-4, 1, -WIDTH, 5, 3, WIDTH, Blocks.AIR);
            box(-5, 0, -WIDTH - 1, 6, 0, WIDTH + 1, Blocks.OAK_PLANKS);
            BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
            set(6, 1, 0, door);
            set(6, 2, 0, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            give(Items.IRON_AXE, 1);
        }, () -> to(12, 1, 0));

        // With a pickaxe and blocks to build with there is always somewhere left to go. It used to go there, for ever.
        refused("knows a room without a door, whatever it carries", () -> {
            box(20, 1, -3, 26, 5, 3, Blocks.BEDROCK);
            box(21, 1, -2, 25, 4, 2, Blocks.AIR);
            give(Items.DIAMOND_PICKAXE, 1);
            give(Items.COBBLESTONE, 64);
        }, () -> to(23, 1, 0));

        for (Block somebodys : new Block[] { Blocks.TNT, Blocks.SLIME_BLOCK, Blocks.HONEY_BLOCK, Blocks.SCAFFOLDING }) refused("leaves " + somebodys.getDescriptionId().replaceAll(".*\\.", "") + " alone, quickly as it breaks", () -> {
            cell();
            box(6, 1, 0, 6, 2, 0, somebodys);
            give(Items.DIAMOND_PICKAXE, 1);
        }, () -> to(12, 1, 0));
        course("cuts its way through bamboo", 260, () -> {
            cell();
            box(6, 1, 0, 6, 3, 0, Blocks.BAMBOO);
        }, () -> to(12, 1, 0));

        guarded("does not run against the border of the world", () -> {
            onServer(player -> { player.level().getWorldBorder().setCenter(base.getX() + 15 - 500, base.getZ()); player.level().getWorldBorder().setSize(1000); });
            context.waitTicks(5);
            try {
                refused("knows that the world ends", () -> { }, () -> to(20, 1, 0));
                course("gets as far as the world goes", 200, () -> { }, () -> to(13, 1, 0));
            } finally {
                onServer(player -> { player.level().getWorldBorder().setCenter(0, 0); player.level().getWorldBorder().setSize(5.9999968E7); });
                context.waitTicks(5);
            }
            return null;
        });

        course("gets off a horse first", 300, () -> onServer(player -> {
            var horse = net.minecraft.world.entity.EntityTypes.HORSE.spawn(player.level(), base.offset(0, 1, 0), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            horse.setTamed(true);
            player.startRiding(horse, true, true);
        }), () -> to(20, 1, 0));

        guarded("says why a journey is over", () -> {
            reset();
            Goal far = to(40, 1, 0);
            context.runOnClient(client -> navigator().go("test", far));
            context.waitTicks(20);
            onServer(player -> player.kill(player.level()));
            context.waitFor(client -> client.player.isDeadOrDying() && !navigator().active(), 60);
            String why = context.computeOnClient(client -> navigator().problem());
            context.runOnClient(client -> client.player.respawn());
            context.waitFor(client -> client.player != null && !client.player.isDeadOrDying(), 200);
            return "you died".equals(why) ? null : "said " + why;
        });

        course("carries on after being knocked away", 420, () -> { }, () -> to(30, 1, 0), tick -> {
            if (tick == 40) onServer(player -> player.teleportTo(base.getX() + 6.5, base.getY() + 1, base.getZ() + 6.5));
        });

        course("goes round a wall that was not there", 420, () -> { }, () -> to(30, 1, 0), tick -> {
            if (tick == 25) box(16, 1, -WIDTH, 16, 3, WIDTH - 2, Blocks.BEDROCK);
        });

        course("goes on behind the chat and the inventory", 420, () -> { }, () -> to(30, 1, 0), tick -> {
            if (tick == 15) context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false)));
            if (tick == 60) context.runOnClient(client -> client.gui.setScreen(new InventoryScreen(client.player)));
        });
    }

    // ---------------------------------------------------------------- fetching things

    private void gathering() {
        harvest("fells a tree", 900, () -> {
            box(10, 1, 2, 10, 6, 2, Blocks.OAK_LOG);
            box(9, 5, 1, 11, 7, 3, Blocks.OAK_LEAVES);
            box(10, 1, 2, 10, 6, 2, Blocks.OAK_LOG);
            box(20, 1, -3, 20, 1, -3, Blocks.STRIPPED_OAK_LOG);
        }, state -> state.is(BlockTags.OVERWORLD_NATURAL_LOGS), Items.OAK_LOG, 5);

        // High enough to be in the air for a while, low enough to be dug from the ground. There is no way to
        // where it is until it has landed, which used to be taken for no way to it at all.
        harvest("waits for what is still falling", 300, () -> set(6, 4, 0, Blocks.OAK_LOG.defaultBlockState()), state -> state.is(Blocks.OAK_LOG), Items.OAK_LOG, 1);

        harvest("digs out ore that is walled in", 1200, () -> {
            box(6, 1, -5, 20, 6, 5, Blocks.STONE);
            for (int x : new int[] { 12, 13, 14 }) set(x, 3, 2, Blocks.IRON_ORE.defaultBlockState());
            give(Items.STONE_PICKAXE, 1);
        }, state -> state.is(Blocks.IRON_ORE), Items.RAW_IRON, 3);
    }

    private void harvest(String name, int budget, Runnable build, java.util.function.Predicate<BlockState> wanted, Item item, int count) {
        guarded(name, () -> {
            reset();
            build.run();
            settle();
            context.waitTicks(10);
            context.runOnClient(client -> harvester().start("test", wanted, stack -> stack.is(item), count));
            int tick = 0;
            while (tick++ < budget && context.computeOnClient(client -> harvester().active())) context.waitTick();
            int carried = world.getServer().computeOnServer(server -> serverPlayer().getInventory().countItem(item));
            String problem = context.computeOnClient(client -> harvester().problem());
            context.runOnClient(client -> harvester().stop());
            LOGGER.info("    {}: {} of {} in {} ticks", name, carried, count, tick);
            return carried >= count && problem == null && tick < budget ? null : carried + " of " + count + " after " + tick + " ticks, " + problem + ", " + where();
        });
    }

    // ---------------------------------------------------------------- errands

    private static final java.util.UUID GUIDE = java.util.UUID.fromString("0f0a7c52-6a1b-4a7e-8a55-3d2b9c1e7f11");

    private void errands() {
        guarded("follows somebody round a corner", () -> {
            reset();
            box(8, 1, -WIDTH, 8, 3, 4, Blocks.STONE_BRICKS);
            settle();
            onServer(player -> {
                var guide = net.fabricmc.fabric.api.entity.FakePlayer.get(player.level(), new com.mojang.authlib.GameProfile(GUIDE, "Guide"));
                guide.setPos(base.getX() + 4.5, base.getY() + 1, base.getZ() + 0.5);
                player.level().getServer().getPlayerList().broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(guide)));
                player.level().addNewPlayer(guide);
            });
            context.waitFor(client -> client.level.getPlayerByUUID(GUIDE) != null, 100);
            chat("follow Guide 2");
            double furthest = 0;
            // Along the wall, round the end of it, and back on the other side.
            for (int tick = 0; tick < 260; tick++) {
                double way = Math.min(tick * 0.12, 24);
                double x = way < 6 ? 4.5 : way < 14 ? 4.5 + way - 6 : 12.5, z = way < 6 ? 0.5 + way : way < 14 ? 6.5 : 6.5 - (way - 14);
                onServer(player -> { if (player.level().getPlayerByUUID(GUIDE) != null) player.level().getPlayerByUUID(GUIDE).teleportTo(base.getX() + x, base.getY() + 1, base.getZ() + z); });
                context.waitTick();
                if (tick > 60) furthest = Math.max(furthest, context.computeOnClient(client -> (double) client.player.distanceTo(client.level.getPlayerByUUID(GUIDE))));
            }
            double end = context.computeOnClient(client -> (double) client.player.distanceTo(client.level.getPlayerByUUID(GUIDE)));
            chat("follow stop");
            onServer(player -> {
                if (player.level().getPlayerByUUID(GUIDE) instanceof ServerPlayer guide) player.level().removePlayerImmediately(guide, Entity.RemovalReason.DISCARDED);
                player.level().getServer().getPlayerList().broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(GUIDE)));
            });
            LOGGER.info("    follows somebody round a corner: {} blocks behind at the most, {} at the end", Math.round(furthest), Math.round(end));
            return furthest > 9 ? "fell " + furthest + " blocks behind" : end > 4 ? "ended " + end + " blocks away" : null;
        });

        dug("digs out a box and leaves the chest in it", 1500, () -> {
            box(3, 1, -1, 5, 3, 1, Blocks.STONE);
            set(4, 2, 0, Blocks.CHEST.defaultBlockState());
        }, () -> "clear " + (base.getX() + 3) + " " + (base.getY() + 1) + " " + (base.getZ() - 1) + " " + (base.getX() + 5) + " " + (base.getY() + 3) + " " + (base.getZ() + 1),
                () -> count(3, 1, -1, 5, 3, 1) == 1 ? null : count(3, 1, -1, 5, 3, 1) + " blocks left where only the chest should be");

        dug("digs a tunnel two wide", 1500, () -> {
            box(2, 1, -4, 14, 6, 4, Blocks.STONE);
            context.getInput().lookAt(-90, 0);
            context.waitTicks(3);
        }, () -> "tunnel 8 2 3", () -> {
            int left = count(2, 1, 0, 8, 3, 1), around = count(2, 1, -1, 8, 3, -1) + count(2, 4, 0, 8, 4, 1);
            return left > 0 ? left + " blocks left in the tunnel" : around < 7 * 3 + 7 * 2 ? "dug into the walls" : null;
        });

        guarded("walks its round", () -> {
            reset();
            var waypoints = ClientServices.require(me.mrhakan.agalarhack.services.WaypointService.class);
            int[][] stops = { { 8, 5 }, { 14, -5 }, { 2, -5 } };
            context.runOnClient(client -> { for (int i = 0; i < 3; i++) waypoints.add(me.mrhakan.agalarhack.services.Waypoint.of("round" + i, base.getX() + stops[i][0], base.getY() + 1, base.getZ() + stops[i][1], me.mrhakan.agalarhack.module.render.Waypoints.currentDimension(client))); });
            chat("patrol round0 round1 round2");
            int next = 0;
            for (int tick = 0; tick < 700 && next < 6; tick++) {
                context.waitTick();
                int[] stop = stops[next % 3];
                if (context.computeOnClient(client -> Math.hypot(client.player.getX() - base.getX() - stop[0] - 0.5, client.player.getZ() - base.getZ() - stop[1] - 0.5)) < 1.8) next++;
            }
            chat("patrol stop");
            context.runOnClient(client -> { for (int i = 0; i < 3; i++) waypoints.remove("round" + i, me.mrhakan.agalarhack.module.render.Waypoints.currentDimension(client)); });
            return next >= 6 ? null : "came by " + next + " of the 6 stops of two rounds";
        });
    }

    private void chat(String command) { context.runOnClient(client -> me.mrhakan.agalarhack.managers.CommandManager.handleChat(me.mrhakan.agalarhack.AgalarHackClient.prefix + command)); }

    private int count(int x0, int y0, int z0, int x1, int y1, int z1) {
        return world.getServer().computeOnServer(server -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(x0, y0, z0), base.offset(x1, y1, z1))) if (!level().getBlockState(pos).isAir()) count++;
            return count;
        });
    }

    private void dug(String name, int budget, Runnable build, java.util.function.Supplier<String> command, Check check) {
        guarded(name, () -> {
            reset();
            give(Items.IRON_PICKAXE, 1);
            build.run();
            settle();
            var errands = ClientServices.require(me.mrhakan.agalarhack.services.Errands.class);
            chat(command.get());
            int tick = 0;
            while (tick++ < budget && context.computeOnClient(client -> errands.doing() != null)) {
                context.waitTick();
                if (tick % 100 == 0) LOGGER.info("      {} at {}, {}", tick, where(), context.<String, RuntimeException>computeOnClient(client -> harvester().describe()));
            }
            context.runOnClient(client -> errands.stop());
            LOGGER.info("    {}: {} ticks", name, tick);
            return tick >= budget ? "was still at it after " + budget + " ticks" : check.run();
        });
    }

    // ---------------------------------------------------------------- running a course

    private interface Check { String run(); }

    private void course(String name, int budget, Runnable build, java.util.function.Supplier<Goal> goal) { course(name, budget, build, goal, tick -> { }); }

    private void course(String name, int budget, Runnable build, java.util.function.Supplier<Goal> goal, java.util.function.IntConsumer during) {
        guarded(name, () -> {
            reset();
            build.run();
            settle();
            context.waitTicks(5);
            Goal to = goal.get();
            context.runOnClient(client -> navigator().go("test", to));
            Navigator.State state = Navigator.State.SEARCHING;
            StringBuilder trail = new StringBuilder();
            int tick = 0;
            for (; tick < budget; tick++) {
                during.accept(tick);
                context.waitTick();
                state = context.computeOnClient(client -> navigator().state());
                if (state == Navigator.State.ARRIVED || state == Navigator.State.FAILED) break;
                if (tick % 20 == 0) trail.append(' ').append(where()).append(';');
            }
            String now = where(), problem = context.computeOnClient(client -> navigator().problem());
            boolean there = context.computeOnClient(client -> to.reached(client.player.getBlockX(), (int) Math.floor(client.player.getY() + 0.01), client.player.getBlockZ()));
            float health = world.getServer().computeOnServer(server -> serverPlayer().getHealth());
            context.runOnClient(client -> navigator().stop());
            LOGGER.info("    {}: {} in {} ticks", name, state, tick);
            if (state != Navigator.State.ARRIVED) return state + (problem == null ? "" : " (" + problem + ")") + " after " + tick + " ticks, " + now + "; on the way:" + trail;
            if (!there) return "said it had arrived, " + now;
            return health >= 20 ? null : "arrived with " + health + " health";
        });
    }

    /** A cell of bedrock with one way out, at 6, 1, 0. */
    private void cell() {
        box(-5, 1, -WIDTH - 1, 6, 5, WIDTH + 1, Blocks.BEDROCK);
        box(-4, 1, -WIDTH, 5, 4, WIDTH, Blocks.AIR);
        box(6, 1, 0, 6, 2, 0, Blocks.AIR);
    }

    /** A place it must say it cannot get to, having broken nothing. */
    private void refused(String name, Runnable build, java.util.function.Supplier<Goal> goal) {
        guarded(name, () -> {
            reset();
            build.run();
            settle();
            context.waitTicks(5);
            int before = solid();
            Goal to = goal.get();
            context.runOnClient(client -> navigator().go("test", to));
            context.waitFor(client -> !navigator().active(), 400);
            Navigator.State state = context.computeOnClient(client -> navigator().state());
            context.runOnClient(client -> navigator().stop());
            context.waitTicks(3);
            int after = solid();
            return state == Navigator.State.FAILED && before == after ? null : state + ", " + (before - after) + " blocks fewer than before";
        });
    }

    private int solid() {
        return world.getServer().computeOnServer(server -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, -2, -WIDTH - 1), base.offset(14, 6, WIDTH + 1))) if (!level().getBlockState(pos).isAir()) count++;
            return count;
        });
    }

    private void guarded(String name, Check check) {
        String reason;
        try {
            reason = check.run();
        } catch (RuntimeException | AssertionError failure) {
            reason = failure.toString();
            context.runOnClient(client -> { navigator().stop(); harvester().stop(); });
        }
        if (reason == null) passed.add(name);
        else { failures.put(name, reason); LOGGER.info("    FAILED {}: {}", name, reason); }
    }

    private String where() {
        return context.computeOnClient(client -> {
            var at = client.player.position();
            List<Route.Step> left = navigator().remaining();
            return String.format(Locale.ROOT, "at %.2f %.2f %.2f %s", at.x - base.getX(), at.y - base.getY(), at.z - base.getZ(),
                    left.size() < 2 ? "" : "doing " + left.get(1).move() + " to " + (left.get(1).x() - base.getX()) + " " + (left.get(1).y() - base.getY()) + " " + (left.get(1).z() - base.getZ()));
        });
    }

    /** A bedrock slab in the air with nothing on it, and a healthy, empty-handed player at one end. */
    private void reset() {
        context.runOnClient(client -> { client.gui.setScreen(null); navigator().stop(); harvester().stop(); });
        onServer(player -> {
            ServerLevel level = player.level();
            List<Entity> present = new ArrayList<>();
            level.getAllEntities().forEach(present::add);
            for (Entity entity : present) if (!(entity instanceof ServerPlayer)) entity.discard();
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, -DEPTH, -WIDTH - 1), base.offset(LENGTH, HEIGHT, WIDTH + 1))) {
                Block wanted = pos.getY() == base.getY() ? Blocks.BEDROCK : Blocks.AIR;
                if (!level.getBlockState(pos).is(wanted)) put(level, pos, wanted.defaultBlockState());
            }
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setSelectedSlot(0);
            player.setHealth(20);
            player.getFoodData().setFoodLevel(20);
            player.fallDistance = 0;
            player.clearFire();
            player.setDeltaMovement(0, 0, 0);
            player.teleportTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5);
        });
        settle();
        context.runOnClient(client -> { client.player.setDeltaMovement(0, 0, 0); client.player.getInventory().setSelectedSlot(0); });
        context.getInput().lookAt(0, 0);
        context.waitTicks(3);
    }

    private void settle() {
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(3);
    }

    private Goal to(int x, int y, int z) { return Goal.at(base.getX() + x, base.getY() + y, base.getZ() + z); }

    private void onServer(java.util.function.Consumer<ServerPlayer> action) { world.getServer().runOnServer(server -> action.accept(serverPlayer())); }
    private ServerPlayer serverPlayer() { return world.getConnection().getServerPlayer(); }
    private ServerLevel level() { return serverPlayer().level(); }

    /** Without telling the neighbours, so that water stays put and gravel stays up until it is dug. */
    private static void put(ServerLevel level, BlockPos pos, BlockState state) { level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }

    private void set(int x, int y, int z, BlockState state) { onServer(player -> put(player.level(), base.offset(x, y, z), state)); }

    private void box(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(x0, y0, z0), base.offset(x1, y1, z1))) put(player.level(), pos, block.defaultBlockState());
        });
    }

    private void give(Item item, int count) { onServer(player -> player.addItem(new ItemStack(item, count))); }

    private static Navigator navigator() { return ClientServices.require(Navigator.class); }
    private static Harvester harvester() { return ClientServices.require(Harvester.class); }
}
