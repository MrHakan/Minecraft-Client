package me.mrhakan.agalarhack.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.CommandManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.nav.Flyer;
import me.mrhakan.agalarhack.services.nav.Glider;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Flies: against vanilla's own physics first, and then across generated country, out from under a roof and through the Nether. */
public final class FlightGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int VIEW = 8;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private final List<String> failures = new ArrayList<>(), passed = new ArrayList<>();

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        int before = context.computeOnClient(client -> client.options.renderDistance().get());
        context.runOnClient(client -> client.options.renderDistance().set(VIEW));
        try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(FlightGameTest::ordinary).create()) {
            world = opened;
            context.waitFor(client -> client.level != null && client.player != null && around(client, 3), 6000);
            onServer(player -> {
                var server = player.level().getServer();
                server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
                server.setDifficulty(Difficulty.PEACEFUL, true);
            });
            BlockPos start = context.computeOnClient(client -> client.player.blockPosition());
            // For working on one of them: -Dagalarhack.flights=nether. Without it, all of them.
            String only = System.getProperty("agalarhack.flights", "");
            if (only.isEmpty() || only.contains("physics")) attempt("flies as the game does", () -> physics(start));
            if (only.isEmpty() || only.contains("far")) attempt("a far journey", () -> far(start));
            if (only.isEmpty() || only.contains("roof")) attempt("out from under a roof, on an elytra that gives out", () -> roof(start));
            if (only.isEmpty() || only.contains("mine")) attempt("takes off from the bottom of a mine", () -> mine(start));
            if (only.isEmpty() || only.contains("other")) attempt("comes down when another journey is asked for", () -> another(start));
            if (only.isEmpty() || only.contains("nether")) attempt("through the Nether", this::nether);
            if (only.isEmpty() || only.contains("void")) attempt("comes back from over nothing at all", this::nothing);
        } finally {
            context.runOnClient(client -> client.options.renderDistance().set(before));
        }
        if (!failures.isEmpty()) throw new AssertionError("Flights that did not work out:\n  " + String.join("\n  ", failures));
        LOGGER.info("Flyer: {}", String.join(", ", passed));
    }

    private void attempt(String name, java.util.function.Supplier<String> flight) {
        String wrong;
        try { wrong = flight.get(); } catch (RuntimeException | AssertionError failure) { wrong = failure.toString(); }
        context.runOnClient(client -> { flyer().stop(); navigator().stop(); });
        LOGGER.info("  {}: {}", name, wrong == null ? "yes" : "FAILED, " + wrong);
        if (wrong == null) passed.add(name); else failures.add(name + ": " + wrong);
    }

    /** What the pilot thinks will happen, against what does, looking somewhere else every ten ticks. */
    private String physics(BlockPos start) {
        outfit(false, 400);
        onServer(player -> { player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA)); player.teleportTo(start.getX() + 0.5, 260, start.getZ() + 0.5); });
        context.waitFor(client -> client.player.getY() > 200 && client.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA), 100);
        for (int tick = 0; tick < 40 && !context.computeOnClient(client -> client.player.isFallFlying()); tick++) {
            int now = tick;
            context.runOnClient(client -> { if (now % 2 == 0) me.mrhakan.agalarhack.services.PlayerInputOverrides.hold(me.mrhakan.agalarhack.services.PlayerInputOverrides.Key.JUMP); });
            context.waitTick();
        }
        if (!context.computeOnClient(client -> client.player.isFallFlying())) return "never opened its wings";
        Glider[] thought = new Glider[1];
        context.runOnClient(client -> {
            var at = client.player.position(); var going = client.player.getDeltaMovement();
            thought[0] = new Glider(at.x, at.y, at.z, going.x, going.y, going.z, 0);
        });
        float[][] looks = { { 0, 30 }, { 20, 36 }, { 45, -20 }, { 45, -40 }, { 90, 10 }, { 170, 0 } };
        double worst = 0;
        for (int tick = 0; tick < 60; tick++) {
            float[] look = looks[tick / 10];
            context.runOnClient(client -> { client.player.setYRot(look[0]); client.player.setXRot(look[1]); });
            context.waitTick();
            thought[0].tick(look[0], look[1]);
            worst = Math.max(worst, context.computeOnClient(client -> client.player.position().distanceTo(new net.minecraft.world.phys.Vec3(thought[0].x(), thought[0].y(), thought[0].z()))));
        }
        LOGGER.info("    {} blocks off at the most in sixty ticks", String.format(Locale.ROOT, "%.3f", worst));
        return worst < 0.1 ? null : "is off by " + worst + " blocks";
    }

    private String far(BlockPos start) {
        ground(start);
        outfit(true, 400);
        // Into the pause menu before it takes off, for longer than it waits there for anything. The same count runs in the air.
        paused = 220;
        String wrong = journey(".goto", start.getX() + 800, start.getZ() + 500, 1800);
        if (wrong != null) return wrong;
        context.waitTicks(30);
        return context.computeOnClient(client -> client.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE)) ? null : "did not put the chestplate back on";
    }

    private String roof(BlockPos start) {
        // Where the flight before this one came down is up to chance, and has been a sea under ice.
        ground(start);
        BlockPos here = context.computeOnClient(client -> client.player.blockPosition());
        outfit(false, 17);
        onServer(player -> {
            // Nine by nine with a way out on the side facing away from where it is going.
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(-4, -1, -4), here.offset(4, 5, 4))) {
                boolean wall = Math.abs(pos.getX() - here.getX()) == 4 || Math.abs(pos.getZ() - here.getZ()) == 4 || pos.getY() == here.getY() + 5 || pos.getY() == here.getY() - 1;
                boolean door = pos.getX() == here.getX() - 4 && Math.abs(pos.getZ() - here.getZ()) <= 1 && pos.getY() >= here.getY() && pos.getY() < here.getY() + 3;
                player.level().setBlockAndUpdate(pos, wall && !door ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
            player.getInventory().add(new ItemStack(Items.ELYTRA));
        });
        context.waitTicks(20);
        String wrong = journey(".fly", here.getX() + 420, here.getZ() - 60, 1500);
        if (wrong != null) return wrong;
        int uses = context.computeOnClient(client -> client.player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue());
        return uses < 100 ? null : "is still wearing the old elytra, with " + uses + " uses gone";
    }

    private String nether() {
        onServer(player -> {
            var nether = player.level().getServer().getLevel(Level.NETHER);
            for (int y = 70; y < 80; y++) for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++)
                nether.setBlockAndUpdate(new BlockPos(dx, y, dz), y == 70 ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.AIR.defaultBlockState());
            player.teleportTo(nether, 0.5, 71, 0.5, Set.of(), 0, 0, true);
        });
        context.waitFor(client -> client.level != null && client.level.dimension() == Level.NETHER && client.player != null && around(client, 5), 6000);
        context.waitTicks(40);
        outfit(false, 400);
        return journey(".fly", 350, 220, 2400);
    }

    // ---------------------------------------------------------------- one journey

    private String journey(String command, int x, int z, int budget) {
        double from = context.computeOnClient(client -> Math.hypot(client.player.getX() - x, client.player.getZ() - z));
        int rockets = count();
        context.runOnClient(client -> CommandManager.handleChat(AgalarHackClient.prefix + command.substring(1) + " " + x + " " + z));
        if (!context.computeOnClient(client -> flyer().active())) return "did not set off: " + context.computeOnClient(client -> flyer().lacking());
        int tick = 0;
        double flown = 0;
        for (; tick < budget && context.computeOnClient(client -> flyer().active() || navigator().active()); tick++) {
            context.waitTick();
            if (context.computeOnClient(client -> client.player.isFallFlying())) flown++;
            if (paused > 0) {
                context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
                context.waitTicks(paused);
                paused = 0;
                Flyer.State state = context.computeOnClient(client -> flyer().state());
                context.runOnClient(client -> client.gui.setScreen(null));
                if (state != Flyer.State.PREPARING) return "was " + state + " after a while in the pause menu";
            }
            if (tick % 100 == 99 || tick < 100 && tick % 10 == 0) LOGGER.info("      {}", where());
        }
        float health = context.computeOnClient(client -> client.player.getHealth());
        double off = context.computeOnClient(client -> Math.hypot(client.player.getX() - x - 0.5, client.player.getZ() - z - 0.5));
        LOGGER.info("    {} blocks in {} ticks, {} of them in the air, {} rockets, {} health left, {} blocks off", Math.round(from), tick, Math.round(flown), rockets - count(), health, String.format(Locale.ROOT, "%.1f", off));
        if (off > 2) return "ended " + Math.round(off) + " blocks off after " + tick + " of " + budget + " ticks, " + where();
        if (flown < from / 4) return "walked it: only " + flown + " ticks in the air";
        return health < 16 ? "lost " + (20 - health) + " health" : null;
    }

    private int paused;

    /** Forty blocks of rock overhead. The way to the sky is up, and not in all directions. */
    private String mine(BlockPos start) {
        ground(start);
        BlockPos down = new BlockPos(start.getX(), start.getY() - 40, start.getZ());
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(down.offset(-2, -1, -2), down.offset(2, 3, 2)))
                player.level().setBlockAndUpdate(pos, pos.getY() == down.getY() - 1 || Math.abs(pos.getX() - down.getX()) == 2 || Math.abs(pos.getZ() - down.getZ()) == 2 || pos.getY() == down.getY() + 3 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
            player.teleportTo(down.getX() + 0.5, down.getY(), down.getZ() + 0.5);
        });
        outfit(false, 400);
        onServer(player -> player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE)));
        context.waitTicks(20);
        context.runOnClient(client -> CommandManager.handleChat(AgalarHackClient.prefix + "goto " + (start.getX() + 700) + " " + start.getZ()));
        int tick = 0;
        double aside = 0;
        while (tick++ < 2000 && context.computeOnClient(client -> flyer().active() && flyer().state() != Flyer.State.FLYING)) {
            context.waitTick();
            aside = Math.max(aside, context.computeOnClient(client -> Math.hypot(client.player.getX() - down.getX(), client.player.getZ() - down.getZ())));
            if (tick % 200 == 0) LOGGER.info("      {}", where());
        }
        boolean flies = context.computeOnClient(client -> flyer().state() == Flyer.State.FLYING);
        LOGGER.info("    out of the mine after {} ticks, {} blocks to the side", tick, Math.round(aside));
        return !flies ? "did not get into the air, " + where() : null;
    }

    private String another(BlockPos start) {
        ground(start);
        outfit(false, 400);
        context.runOnClient(client -> CommandManager.handleChat(AgalarHackClient.prefix + "fly " + (start.getX() - 700) + " " + start.getZ()));
        context.waitFor(client -> flyer().state() == Flyer.State.FLYING && client.player.getY() > 120, 600);
        context.runOnClient(client -> navigator().ashore("test"));
        int tick = 0;
        while (tick++ < 900 && context.computeOnClient(client -> flyer().active() || navigator().active())) context.waitTick();
        float health = context.computeOnClient(client -> client.player.getHealth());
        String how = context.computeOnClient(client -> navigator().state() + " " + navigator().problem() + ", " + client.player.getHealth() + " health");
        LOGGER.info("    down after {} ticks: {}", tick, how);
        return tick >= 900 ? "was still in the air after " + tick + " ticks" : !how.startsWith("ARRIVED") || health < 16 ? how : null;
    }

    /** From the island in the End to a point where there is none, with few rockets. Whoever comes down there is gone, with all they have on them. */
    private String nothing() {
        onServer(player -> {
            var end = player.level().getServer().getLevel(Level.END);
            for (int y = 70; y < 80; y++) for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++)
                end.setBlockAndUpdate(new BlockPos(60 + dx, y, dz), y == 70 ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.AIR.defaultBlockState());
            player.teleportTo(end, 60.5, 71, 0.5, Set.of(), 0, 0, true);
        });
        context.waitFor(client -> client.level != null && client.level.dimension() == Level.END && client.player != null && around(client, 5), 6000);
        onServer(player -> {
            // No dragon, or this would be about something else.
            List<net.minecraft.world.entity.Entity> present = new ArrayList<>();
            player.level().getAllEntities().forEach(present::add);
            for (var entity : present) if (entity != null && !(entity instanceof ServerPlayer)) entity.discard();
        });
        outfit(false, 400);
        onServer(player -> player.getInventory().setItem(21, new ItemStack(Items.FIREWORK_ROCKET, 6)));
        context.waitTicks(20);
        context.runOnClient(client -> CommandManager.handleChat(AgalarHackClient.prefix + "fly 620 0"));
        if (!context.computeOnClient(client -> flyer().active())) return "did not set off: " + context.computeOnClient(client -> flyer().lacking());
        double furthest = 0;
        int tick = 0;
        for (; tick < 3000 && context.computeOnClient(client -> flyer().active() && !client.player.isDeadOrDying()); tick++) {
            context.waitTick();
            furthest = Math.max(furthest, context.computeOnClient(client -> client.player.getX()));
            if (tick % 100 == 99) LOGGER.info("      {}", where());
        }
        context.waitTicks(20);
        String how = where() + ", " + context.computeOnClient(client -> client.player.getHealth() + " health, " + (client.player.onGround() ? "on the ground" : "in the air"));
        LOGGER.info("    came back from {} blocks out after {} ticks with {} rockets left: {}", Math.round(furthest), tick, count(), how);
        boolean safe = context.computeOnClient(client -> !client.player.isDeadOrDying() && client.player.onGround() && client.player.getY() > 30);
        return !safe ? "did not come down on anything: " + how : furthest < 150 ? "never got further than " + furthest : null;
    }

    private int count() { return world.getServer().computeOnServer(server -> player().getInventory().countItem(Items.FIREWORK_ROCKET)); }

    private String where() {
        return context.computeOnClient(client -> String.format(Locale.ROOT, "%s, %s, %.0f to go, %.2f a tick, navigator %s %s", client.player.blockPosition().toShortString(), flyer().state(), flyer().left(),
                client.player.getDeltaMovement().length(), navigator().state(), navigator().problem()));
    }

    // ---------------------------------------------------------------- what it takes

    private void outfit(boolean chestplate, int uses) {
        onServer(player -> {
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor()) player.setItemSlot(slot, ItemStack.EMPTY);
            if (chestplate) player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            ItemStack elytra = new ItemStack(Items.ELYTRA);
            elytra.set(DataComponents.DAMAGE, elytra.getMaxDamage() - uses);
            // In the pack rather than at hand, where such things are.
            if (uses < 40) player.setItemSlot(EquipmentSlot.CHEST, elytra); else player.getInventory().setItem(20, elytra);
            player.getInventory().setItem(21, new ItemStack(Items.FIREWORK_ROCKET, 64));
            player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
            player.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 64));
            player.setHealth(20);
            player.getFoodData().setFoodLevel(20);
            player.fallDistance = 0;
        });
        context.waitTicks(20);
    }

    private void ground(BlockPos start) {
        onServer(player -> player.teleportTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5));
        // On the ground is also what one was before setting off.
        context.waitFor(client -> client.player.blockPosition().closerThan(start, 8) && around(client, 3) && client.player.onGround(), 2000);
    }

    private static boolean around(net.minecraft.client.Minecraft client, int chunks) {
        int x = client.player.getBlockX() >> 4, z = client.player.getBlockZ() >> 4;
        for (int dx = -chunks; dx <= chunks; dx++) for (int dz = -chunks; dz <= chunks; dz++) if (client.level.getChunkSource().getChunkNow(x + dx, z + dz) == null) return false;
        return true;
    }

    private static void ordinary(WorldCreationUiState settings) {
        settings.setSeed("agalar");
        settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
        settings.setDifficulty(Difficulty.PEACEFUL);
        settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(settings.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL)));
    }

    private ServerPlayer player() { return world.getConnection().getServerPlayer(); }
    private void onServer(java.util.function.Consumer<ServerPlayer> action) { world.getServer().runOnServer(server -> action.accept(player())); }
    private static Flyer flyer() { return ClientServices.require(Flyer.class); }
    private static Navigator navigator() { return ClientServices.require(Navigator.class); }
}
