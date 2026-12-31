package me.mrhakan.agalarhack.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.commands.impl.Build;
import me.mrhakan.agalarhack.managers.CommandManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.builder.Builder;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Builds from schematic files in a running game, and then has the server say whether every block is the right way round. */
public final class BuilderGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    /** What nobody chooses when placing a block. */
    private static final Set<String> FOLLOWS = Set.of("shape", "waterlogged", "powered", "lit", "open", "north", "south", "east", "west", "up", "down", "snowy", "occupied", "distance", "persistent");

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private BlockPos base;
    private final List<String> failures = new ArrayList<>(), passed = new ArrayList<>();

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        // For working on one of them: -Dagalarhack.builds=house. Without it, all of them.
        String only = System.getProperty("agalarhack.builds", "");
        try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(true).create()) {
            world = opened;
            world.getConnection().waitForChunksRender();
            onServer(player -> {
                player.level().getServer().setDifficulty(Difficulty.PEACEFUL, true);
                player.setGameMode(GameType.SURVIVAL);
            });
            base = context.computeOnClient(client -> client.player.blockPosition());
            if (only.isEmpty() || only.contains("old")) attempt("reads what an older game wrote", this::older);
            if (only.isEmpty() || only.contains("house")) attempt("a furnished house, turned round, out of a chest", this::house);
            if (only.isEmpty() || only.contains("tower")) attempt("a tower nobody can reach the top of", this::tower);
            if (only.isEmpty() || only.contains("gather")) attempt("a floor of what has to be dug first", this::gather);
            if (only.isEmpty() || only.contains("neighbour")) attempt("takes nothing out of the house next door", this::neighbour);
            if (only.isEmpty() || only.contains("full")) attempt("waits with a full pack rather than digging on", this::full);
            if (only.isEmpty() || only.contains("litter")) attempt("takes what lies about", this::litter);
            if (only.isEmpty() || only.contains("lack")) attempt("waits for what is missing and then goes on", this::lack);
        }
        if (!failures.isEmpty()) throw new AssertionError("Builds that did not work out:\n  " + String.join("\n  ", failures));
        LOGGER.info("Builder: {}", String.join(", ", passed));
    }

    private void attempt(String name, java.util.function.Supplier<String> build) {
        String wrong;
        try {
            onServer(player -> {
                for (BlockPos pos : BlockPos.betweenClosed(base.offset(-12, 0, -12), base.offset(24, 24, 24))) if (!player.level().getBlockState(pos).isAir()) player.level().setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                for (BlockPos pos : BlockPos.betweenClosed(base.offset(-12, -1, -12), base.offset(24, -1, 24))) player.level().setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 2 | 16);
                player.getInventory().clearContent();
                player.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
            });
            context.waitTicks(10);
            wrong = build.get();
        } catch (RuntimeException | AssertionError failure) { wrong = failure.toString(); }
        chat("build unload");
        LOGGER.info("  {}: {}", name, wrong == null ? "yes" : "FAILED, " + wrong);
        if (wrong == null) passed.add(name); else { failures.add(name + ": " + wrong); context.takeScreenshot("builder-" + failures.size()); }
    }

    // ---------------------------------------------------------------- the builds

    /** Two blocks that had other names in 1.20.1, and one there has never been. */
    private String older() {
        return context.computeOnClient(client -> {
            var print = new me.mrhakan.agalarhack.services.builder.Blueprint(3, 1, 1, List.of("minecraft:grass", "minecraft:chain[axis=x,waterlogged=false]", "somemod:machine[facing=north]"), new int[] { 0, 1, 2 }, 3465);
            var site = me.mrhakan.agalarhack.services.builder.Site.of("old", print, base, Rotation.CLOCKWISE_90);
            BlockState grass = site.wanted(base), chain = site.wanted(base.offset(0, 0, 1));
            if (grass == null || !grass.is(Blocks.SHORT_GRASS)) return "grass from 1.20.1 became " + grass;
            if (chain == null || !chain.is(Blocks.IRON_CHAIN) || chain.getValue(BlockStateProperties.AXIS) != Direction.Axis.Z) return "a chain from 1.20.1, turned by a quarter, became " + chain;
            return site.left().equals(Map.of("somemod:machine", 1)) ? null : "left out " + site.left();
        });
    }

    private String house() {
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        BlockState planks = Blocks.OAK_PLANKS.defaultBlockState(), stairs = Blocks.OAK_STAIRS.defaultBlockState();
        for (int x = 0; x < 7; x++) for (int z = 0; z < 6; z++) {
            put(plan, x, 0, z, Blocks.COBBLESTONE.defaultBlockState());
            boolean edge = x == 0 || x == 6 || z == 0 || z == 5, corner = (x == 0 || x == 6) && (z == 0 || z == 5);
            for (int y = 1; y < 4; y++) put(plan, x, y, z, corner ? Blocks.OAK_LOG.defaultBlockState() : edge ? planks : Blocks.AIR.defaultBlockState());
            put(plan, x, 4, z, z == 0 ? stairs.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH) : z == 5 ? stairs.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                    : z == 2 ? Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X) : Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, z == 1 ? SlabType.TOP : SlabType.DOUBLE));
        }
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH).setValue(BlockStateProperties.DOOR_HINGE, DoorHingeSide.RIGHT);
        put(plan, 3, 1, 0, door);
        put(plan, 3, 2, 0, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        put(plan, 0, 2, 2, Blocks.GLASS.defaultBlockState());
        put(plan, 6, 2, 3, Blocks.GLASS.defaultBlockState());
        put(plan, 1, 1, 4, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        put(plan, 5, 1, 1, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        BlockState bed = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
        put(plan, 4, 1, 4, bed.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
        put(plan, 5, 1, 4, bed.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
        put(plan, 1, 2, 1, Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        put(plan, 1, 1, 2, Blocks.TORCH.defaultBlockState());
        put(plan, 3, 3, 2, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        put(plan, 5, 3, 3, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST).setValue(BlockStateProperties.HALF, Half.TOP));
        write("test-house", 7, 5, 6, plan);
        onServer(player -> {
            // Something in the way, and a chest with everything in it.
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(7, 0, 4), base.offset(9, 2, 6))) player.level().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            player.getInventory().add(new ItemStack(Items.IRON_PICKAXE));
            player.getInventory().add(new ItemStack(Items.IRON_AXE));
            player.getInventory().add(new ItemStack(Items.DIRT, 32));
            player.level().setBlockAndUpdate(base.offset(-4, 0, 3), Blocks.CHEST.defaultBlockState());
            var chest = (BaseContainerBlockEntity) player.level().getBlockEntity(base.offset(-4, 0, 3));
            int slot = 0;
            for (var need : needed(plan).entrySet()) for (int left = need.getValue(); left > 0; left -= 64) chest.setItem(slot++, new ItemStack(need.getKey(), Math.min(64, left)));
        });
        context.waitTicks(10);
        return built("test-house", plan, 6, new BlockPos(6, 0, 1), Rotation.CLOCKWISE_90, 3500);
    }

    private String tower() {
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        for (int y = 0; y < 11; y++) put(plan, 1, y, 1, Blocks.STONE_BRICKS.defaultBlockState());
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) { put(plan, x, 11, z, Blocks.SMOOTH_STONE.defaultBlockState()); for (int y = 0; y < 11; y++) if (x != 1 || z != 1) put(plan, x, y, z, Blocks.AIR.defaultBlockState()); }
        write("test-tower", 3, 12, 3, plan);
        onServer(player -> {
            player.getInventory().add(new ItemStack(Items.IRON_PICKAXE));
            player.getInventory().add(new ItemStack(Items.IRON_SHOVEL));
            player.getInventory().add(new ItemStack(Items.DIRT, 64));
            needed(plan).forEach((item, count) -> player.getInventory().add(new ItemStack(item, count)));
        });
        String wrong = built("test-tower", plan, 3, new BlockPos(5, 0, 5), Rotation.NONE, 3500);
        if (wrong != null) return wrong;
        int left = world.getServer().computeOnServer(server -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-2, 0, -2), base.offset(14, 20, 14))) if (server.getPlayerList().getPlayers().getFirst().level().getBlockState(pos).is(Blocks.DIRT)) count++;
            return count;
        });
        return left == 0 ? null : left + " blocks of scaffolding left standing";
    }

    private String gather() {
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        for (int x = 0; x < 4; x++) for (int z = 0; z < 3; z++) put(plan, x, 0, z, x == 0 ? Blocks.OAK_LOG.defaultBlockState() : Blocks.SAND.defaultBlockState());
        write("test-floor", 4, 1, 3, plan);
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, -1, -8), base.offset(-3, -1, -5))) player.level().setBlockAndUpdate(pos, Blocks.SAND.defaultBlockState());
            tree(player, base.offset(-6, 0, 4));
            player.getInventory().add(new ItemStack(Items.IRON_SHOVEL));
            player.getInventory().add(new ItemStack(Items.IRON_AXE));
        });
        return built("test-floor", plan, 3, new BlockPos(4, 0, 2), Rotation.NONE, 2500);
    }

    /** As the game grows them, only that nobody waits for it. Leaves that do not know how near their trunk is wither at once. */
    private static void tree(ServerPlayer player, BlockPos at) {
        for (int y = 3; y <= 6; y++) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
            if (Math.abs(x) + Math.abs(z) < (y < 5 ? 4 : 2)) player.level().setBlock(at.offset(x, y, z), Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.DISTANCE, Math.max(1, Math.abs(x) + Math.abs(z))), 2 | 16);
        for (int y = 0; y < 6; y++) player.level().setBlock(at.above(y), Blocks.OAK_LOG.defaultBlockState(), 2 | 16);
    }

    /** Logs, cobblestone and sandstone right beside the site, all of it somebody's walls. What grew and lay there is further off. */
    private String neighbour() {
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>(), house = new LinkedHashMap<>();
        for (int x = 0; x < 3; x++) for (int z = 0; z < 2; z++) put(plan, x, 0, z, (x == 0 ? Blocks.OAK_LOG : x == 1 ? Blocks.COBBLESTONE : Blocks.SANDSTONE).defaultBlockState());
        write("test-neighbour", 3, 1, 2, plan);
        for (int x = 0; x < 5; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 5; z++) {
            boolean edge = x == 0 || x == 4 || z == 0 || z == 4, corner = (x == 0 || x == 4) && (z == 0 || z == 4);
            var block = y == 3 ? Blocks.SMOOTH_SANDSTONE_SLAB : corner ? Blocks.OAK_LOG : !edge || x == 2 && y < 2 ? Blocks.AIR : z == 0 ? Blocks.COBBLESTONE : Blocks.SANDSTONE;
            if (block != Blocks.AIR) house.put(base.offset(3 + x, y, 6 + z), block.defaultBlockState());
        }
        onServer(player -> {
            house.forEach((pos, state) -> player.level().setBlock(pos, state, 2 | 16));
            tree(player, base.offset(-8, 0, 4));
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-12, 0, -12), base.offset(-5, 2, -8))) player.level().setBlock(pos, (pos.getX() < base.getX() - 8 ? Blocks.STONE : Blocks.SANDSTONE).defaultBlockState(), 2 | 16);
            player.getInventory().add(new ItemStack(Items.IRON_PICKAXE));
            player.getInventory().add(new ItemStack(Items.IRON_AXE));
        });
        String wrong = built("test-neighbour", plan, 2, new BlockPos(4, 0, 2), Rotation.NONE, 2500);
        int gone = world.getServer().computeOnServer(server -> (int) house.entrySet().stream().filter(block -> server.getPlayerList().getPlayers().getFirst().level().getBlockState(block.getKey()).getBlock() != block.getValue().getBlock()).count());
        return gone > 0 ? "took " + gone + " blocks out of the house next door" : wrong;
    }

    private String full() {
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        for (int x = 0; x < 3; x++) put(plan, x, 0, 0, Blocks.COBBLESTONE.defaultBlockState());
        write("test-full", 3, 1, 1, plan);
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-8, 0, -6), base.offset(-3, 2, -2))) player.level().setBlock(pos, Blocks.STONE.defaultBlockState(), 2 | 16);
            for (int slot = 0; slot < 36; slot++) player.getInventory().setItem(slot, slot == 0 ? new ItemStack(Items.IRON_PICKAXE) : new ItemStack(Items.GLASS, 64));
            player.inventoryMenu.broadcastChanges();
        });
        load("test-full", new BlockPos(5, 0, 2), Rotation.NONE);
        chat("build start");
        int tick = 0;
        while (tick++ < 600 && phase() != Builder.Phase.WAITING) context.waitTick();
        int dug = world.getServer().computeOnServer(server -> { int count = 0; for (BlockPos pos : BlockPos.betweenClosed(base.offset(-8, 0, -6), base.offset(-3, 2, -2))) if (server.getPlayerList().getPlayers().getFirst().level().getBlockState(pos).isAir()) count++; return count; });
        if (phase() != Builder.Phase.WAITING) return "did not say that the pack was full, and dug " + dug + " blocks, " + detail();
        if (dug > 1) return "dug " + dug + " blocks before it noticed that the pack was full";
        onServer(player -> { for (int slot = 20; slot < 24; slot++) player.getInventory().setItem(slot, ItemStack.EMPTY); player.inventoryMenu.broadcastChanges(); });
        while (tick++ < 1800 && phase() != Builder.Phase.DONE) context.waitTick();
        return phase() == Builder.Phase.DONE ? compare(plan, 1, new BlockPos(5, 0, 2), Rotation.NONE) : "never went on, " + detail();
    }

    /** No chest and nothing carried, and what it takes is on the ground. As when a lantern has come off again. */
    private String litter() {
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        for (int x = 0; x < 3; x++) put(plan, x, 0, 0, Blocks.OAK_PLANKS.defaultBlockState());
        write("test-litter", 3, 1, 1, plan);
        onServer(player -> {
            var lies = new net.minecraft.world.entity.item.ItemEntity(player.level(), base.getX() + 8.5, base.getY() + 0.5, base.getZ() + 5.5, new ItemStack(Items.OAK_PLANKS, 3), 0, 0, 0);
            lies.setDefaultPickUpDelay();
            player.level().addFreshEntity(lies);
        });
        context.waitTicks(20);
        return built("test-litter", plan, 1, new BlockPos(6, 0, 1), Rotation.NONE, 700);
    }

    private String lack() {
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        for (int x = 0; x < 3; x++) put(plan, x, 0, 0, x == 1 ? Blocks.GOLD_BLOCK.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
        write("test-lack", 3, 1, 1, plan);
        onServer(player -> player.getInventory().add(new ItemStack(Items.COBBLESTONE, 8)));
        load("test-lack", new BlockPos(3, 0, 0), Rotation.NONE);
        chat("build start");
        int tick = 0;
        while (tick++ < 600 && phase() != Builder.Phase.WAITING) context.waitTick();
        if (phase() != Builder.Phase.WAITING) return "did not say it was missing something, " + detail();
        onServer(player -> player.getInventory().add(new ItemStack(Items.GOLD_BLOCK)));
        while (tick++ < 1200 && phase() != Builder.Phase.DONE) context.waitTick();
        return phase() == Builder.Phase.DONE ? compare(plan, 1, new BlockPos(3, 0, 0), Rotation.NONE) : "never went on, " + detail();
    }

    // ---------------------------------------------------------------- running one

    private String built(String name, Map<BlockPos, BlockState> plan, int length, BlockPos at, Rotation turn, int budget) {
        load(name, at, turn);
        context.runOnClient(client -> { if (!module("Schematic").isToggled()) module("Schematic").toggle(); });
        context.waitTicks(15);
        context.takeScreenshot("visual-" + name + "-before");
        chat("build start");
        int tick = 0;
        while (tick++ < budget && phase() != Builder.Phase.DONE && phase() != Builder.Phase.WAITING && phase() != Builder.Phase.IDLE) {
            context.waitTick();
            if (tick % 200 == 0) LOGGER.info("      {}: {}, {}", tick, context.<String, RuntimeException>computeOnClient(client -> client.player.position().subtract(base.getX(), base.getY(), base.getZ()) + " " + client.player.getHealth() + ClientServices.require(me.mrhakan.agalarhack.services.nav.Navigator.class).remaining().stream().limit(3).map(step -> " " + step.move() + " " + (step.x() - base.getX()) + " " + (step.y() - base.getY()) + " " + (step.z() - base.getZ()) + " cost " + Math.round(step.cost())).toList()), detail());
        }
        context.runOnClient(client -> { if (module("Schematic").isToggled()) module("Schematic").toggle(); });
        // From a little way off, looking at what was built.
        onServer(player -> { player.setGameMode(GameType.CREATIVE); player.getAbilities().flying = true; player.onUpdateAbilities(); player.teleportTo(base.getX() + at.getX() - 4.5, base.getY() + 5.0, base.getZ() + at.getZ() - 4.5); });
        context.waitTicks(5);
        context.runOnClient(client -> { var site = builder().site(); client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(site.origin.offset(site.width / 2, site.height / 2, site.length / 2))); });
        context.waitTicks(5);
        context.takeScreenshot("visual-" + name + "-after");
        onServer(player -> player.setGameMode(GameType.SURVIVAL));
        LOGGER.info("    {}: {} blocks in {} ticks", name, context.<Integer, RuntimeException>computeOnClient(client -> builder().placed()), tick);
        String wrong = compare(plan, length, at, turn);
        return wrong != null ? wrong + "; " + detail() : phase() != Builder.Phase.DONE ? "stopped at " + detail() : null;
    }

    private void load(String name, BlockPos at, Rotation turn) {
        BlockPos origin = base.offset(at);
        chat("build " + name + " " + origin.getX() + " " + origin.getY() + " " + origin.getZ() + (turn == Rotation.CLOCKWISE_90 ? " 90" : ""));
        if (context.computeOnClient(client -> builder().site() == null)) throw new AssertionError(name + " was not loaded");
    }

    /** Asked of the server, which knows nothing of what the client meant to do. */
    private String compare(Map<BlockPos, BlockState> plan, int length, BlockPos at, Rotation turn) {
        context.waitTicks(5);
        return world.getServer().computeOnServer(server -> {
            var level = server.getPlayerList().getPlayers().getFirst().level();
            List<String> wrong = new ArrayList<>();
            plan.forEach((cell, state) -> {
                BlockPos pos = base.offset(at).offset(turn == Rotation.CLOCKWISE_90 ? new BlockPos(length - 1 - cell.getZ(), cell.getY(), cell.getX()) : cell);
                BlockState wanted = state.rotate(turn), there = level.getBlockState(pos);
                boolean same = wanted.getBlock() == there.getBlock();
                if (same) for (var property : wanted.getProperties()) if (!FOLLOWS.contains(property.getName()) && !wanted.getValue(property).equals(there.getValue(property))) same = false;
                if (!same) wrong.add(cell.toShortString() + " is " + there + " and not " + wanted);
            });
            return wrong.isEmpty() ? null : wrong.size() + " of " + plan.size() + " blocks are wrong: " + String.join("; ", wrong.subList(0, Math.min(4, wrong.size())));
        });
    }

    private static void put(Map<BlockPos, BlockState> plan, int x, int y, int z, BlockState state) { plan.put(new BlockPos(x, y, z), state); }

    private static Map<Item, Integer> needed(Map<BlockPos, BlockState> plan) {
        Map<Item, Integer> needed = new LinkedHashMap<>();
        for (BlockState state : plan.values()) {
            if (state.isAir() || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                    || state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) continue;
            needed.merge(state.getBlock().asItem(), state.hasProperty(BlockStateProperties.SLAB_TYPE) && state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 2 : 1, Integer::sum);
        }
        return needed;
    }

    /** The way a structure block would save it. */
    private void write(String name, int width, int height, int length, Map<BlockPos, BlockState> plan) {
        CompoundTag root = new CompoundTag();
        ListTag size = new ListTag(), palette = new ListTag(), blocks = new ListTag();
        for (int side : new int[] { width, height, length }) size.add(IntTag.valueOf(side));
        List<BlockState> states = new ArrayList<>();
        plan.forEach((pos, state) -> {
            if (!states.contains(state)) { states.add(state); palette.add(NbtUtils.writeBlockState(state)); }
            CompoundTag block = new CompoundTag();
            ListTag at = new ListTag();
            for (int part : new int[] { pos.getX(), pos.getY(), pos.getZ() }) at.add(IntTag.valueOf(part));
            block.put("pos", at);
            block.putInt("state", states.indexOf(state));
            blocks.add(block);
        });
        root.put("size", size); root.put("palette", palette); root.put("blocks", blocks);
        root.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
        context.runOnClient(client -> {
            try {
                Path folder = Files.createDirectories(Build.folder());
                NbtIo.writeCompressed(root, folder.resolve(name + ".nbt"));
            } catch (IOException failure) { throw new AssertionError(failure); }
        });
    }

    private static Builder builder() { return ClientServices.require(Builder.class); }
    private Builder.Phase phase() { return context.computeOnClient(client -> builder().phase()); }
    private String detail() { return context.computeOnClient(client -> builder().detail()); }
    private static me.mrhakan.agalarhack.module.Module module(String name) { return AgalarHackClient.moduleManager.getModule(name); }
    private void chat(String command) { context.runOnClient(client -> CommandManager.handleChat(AgalarHackClient.prefix + command)); }
    private void onServer(java.util.function.Consumer<ServerPlayer> action) { world.getServer().runOnServer(server -> action.accept(server.getPlayerList().getPlayers().getFirst())); }
}
