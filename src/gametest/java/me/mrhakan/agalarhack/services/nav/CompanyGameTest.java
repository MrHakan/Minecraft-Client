package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.module.render.Freecam;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.GrindExecutor;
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

/**
 * Walks with other modules on: over steps up and down, across water, and through a wall and over a gap that has to be bridged.
 *
 * <p>With {@code -Dagalarhack.company=all}, or some names with a plus between them, every module walks every lane by itself and nothing is asserted. That is
 * how it was found out which of them get in the way.
 */
public final class CompanyGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int LONG = 40, MOST = 900;
    /** Everything that stands back for whoever walks, all of it at once. */
    private static final List<String> CROWD = List.of("AutoWalk", "AutoSneak", "AutoSwim", "SafeWalk", "Parkour", "BunnyHop", "LongJump", "HighJump", "Glide", "Scaffold", "Flight", "AntiAfk");
    private static final List<String> ALL = List.of("", "Jesus", "Step", "Speed", "Flight", "BunnyHop", "AutoWalk", "AutoSneak", "AutoSwim", "SafeWalk", "Parkour", "LongJump", "HighJump", "Glide", "Spider",
            "FastClimb", "ReverseStep", "AirJump", "AntiVoid", "NoFall", "NoJumpDelay", "Sprint", "InventoryMove", "Scaffold", "Nuker", "AutoMine", "AntiAfk", "Freecam", "FastBreak", "FastPlace", "AutoTool", "AutoTorch", "Surround", "Velocity", "Aura");

    private record Walk(Navigator.State state, int ticks, float health, double far, String problem, double lowest, double highest, boolean dug) {
        boolean good() { return state == Navigator.State.ARRIVED && health >= 20; }
    }

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Navigator navigator;
    private BlockPos start;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true).create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            start = context.computeOnClient(client -> client.player.blockPosition());
            navigator = ClientServices.require(Navigator.class);
            String asked = System.getProperty("agalarhack.company", "");
            if (!asked.isEmpty()) {
                for (String name : asked.equals("all") ? ALL : List.of(asked.split("\\+"))) for (String lane : new String[] { "steps", "water", "work" }) say(name, lane, walk(lane, name.isEmpty() ? List.of() : List.of(name)));
                return;
            }
            Walk alone = walk("steps", List.of());
            say("nobody", "steps", alone);
            if (!alone.good()) throw new AssertionError("Did not even walk by itself: " + alone);
            for (String lane : new String[] { "steps", "water", "work" }) {
                Walk crowded = walk(lane, CROWD);
                say("a crowd", lane, crowded);
                if (!crowded.good()) throw new AssertionError("Modules got in the way on the lane with " + lane + ": " + crowded);
            }
            withJesus();
            withStep();
            withSpeed();
            withFreecam();
            atWork();
        }
    }

    /** On top of the water all the way, out of it at the far side, and under it only for what is down there. */
    private void withJesus() {
        Walk over = walk("water", List.of("Jesus"));
        say("Jesus", "water", over);
        if (!over.good() || over.lowest < -0.7) throw new AssertionError("Did not walk over the water: " + over);
        Walk down = walk("water", List.of("Jesus"), Goal.at(start.getX() + 20, start.getY() + 8 - 3, lane("water").getZ()));
        say("Jesus", "down to the bottom", down);
        if (!down.good() || down.lowest > -2.5) throw new AssertionError("Did not go down for what is on the bottom: " + down);
    }

    /** Up a wall two high, which nobody gets up without digging or building. */
    private void withStep() {
        context.runOnClient(client -> module("Step").settings.setSetting("height", 2.0));
        Walk up = walk("wall", List.of("Step"));
        context.runOnClient(client -> module("Step").settings.setSetting("height", 1.0));
        say("Step", "wall", up);
        if (!up.good() || up.highest < 1.9 || up.ticks > 220) throw new AssertionError("Did not step up the wall: " + up);
    }

    /** Twice as fast, over steps too, unhurt, and round what somebody slower digs through. */
    private void withSpeed() {
        context.runOnClient(client -> module("Speed").settings.setSetting("multiplier", 1.6));
        Walk alone = walk("round", List.of()), fast = walk("round", List.of("Speed")), steps = walk("steps", List.of("Speed"));
        context.runOnClient(client -> module("Speed").settings.setSetting("multiplier", 1.2));
        say("nobody", "round or through", alone);
        say("Speed", "round or through", fast);
        say("Speed", "steps", steps);
        if (!alone.good() || !alone.dug) throw new AssertionError("By itself it was to dig through: " + alone);
        if (!fast.good() || fast.dug || fast.ticks > alone.ticks) throw new AssertionError("With Speed it was to go round, and to be sooner there: " + fast + " against " + alone);
        if (!steps.good() || steps.ticks > 125) throw new AssertionError("Speed did not get it over the steps any sooner: " + steps);
    }

    /** The body goes its way, and the camera stays where it was put. */
    private void withFreecam() {
        Walk watched = walk("steps", List.of("Freecam"));
        say("Freecam", "steps", watched);
        if (!watched.good()) throw new AssertionError("Did not walk while the camera was away: " + watched);
    }

    /** AutoGrind digs for six cobblestone. What digs, places and throws away for itself waits for it as well, and goes on afterwards. */
    private void atWork() {
        List<String> names = new ArrayList<>(CROWD);
        names.addAll(List.of("Nuker", "AutoMine", "Surround", "ChestStealer", "InventoryCleaner"));
        BlockPos from = lane("work");
        world.getServer().runOnServer(server -> {
            build(server.overworld(), from, "work");
            var player = world.getConnection().getServerPlayer();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.STONE_PICKAXE));
            player.setHealth(20);
            player.teleportTo(from.getX() + 5.5, from.getY(), from.getZ() + 0.5);
        });
        context.waitTicks(15);
        GrindExecutor grind = ClientServices.require(GrindExecutor.class);
        List<Module> modules = context.computeOnClient(client -> names.stream().map(CompanyGameTest::module).toList());
        // Started first, or Nuker is done with the wall before anybody waits for anything.
        context.runOnClient(client -> { grind.autoTravel(true); grind.start("cobblestone", 6); for (Module module : modules) module.setToggled(true, false); });
        context.waitTicks(5);
        List<String> busy = context.computeOnClient(client -> modules.stream().filter(module -> !module.waits()).map(Module::getName).toList());
        int ticks = 0;
        while (ticks < MOST && context.computeOnClient(client -> grind.running())) { context.waitTick(); ticks++; }
        String state = context.computeOnClient(client -> grind.state() + " " + grind.currentTask());
        int got = world.getServer().computeOnServer(server -> world.getConnection().getServerPlayer().getInventory().countItem(Items.COBBLESTONE));
        context.runOnClient(client -> { grind.stop(); for (Module module : modules) module.setToggled(false, false); });
        LOGGER.info("COMPANY a crowd | AutoGrind {} after {} ticks with {} cobblestone", state, ticks, got);
        if (!busy.isEmpty() || got < 6) throw new AssertionError("Did not wait for AutoGrind: " + busy + "; it ended " + state + " with " + got + " cobblestone");
    }

    private static Module module(String name) { return AgalarHackClient.moduleManager.getModule(name); }

    private static void say(String who, String lane, Walk walk) {
        LOGGER.info("COMPANY {} | {} {} {}{}{}", who.isEmpty() ? "nobody" : who, lane, walk.state, walk.ticks, walk.health < 20 ? " hurt to " + walk.health : "",
                walk.state == Navigator.State.ARRIVED ? "" : String.format(Locale.ROOT, " at %.1f %s", walk.far, walk.problem));
    }

    private BlockPos lane(String kind) { return start.offset(0, 8, (kind.equals("round") ? 40 : 8) + 10 * List.of("steps", "water", "work", "wall", "round").indexOf(kind)); }

    private Walk walk(String kind, List<String> names) {
        BlockPos from = lane(kind);
        return walk(kind, names, Goal.column(from.getX() + LONG, from.getZ()));
    }

    private Walk walk(String kind, List<String> names, Goal goal) {
        BlockPos from = lane(kind);
        world.getServer().runOnServer(server -> {
            build(server.overworld(), from, kind);
            server.setDifficulty(Difficulty.PEACEFUL, true);
            var player = world.getConnection().getServerPlayer();
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
            player.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 32));
            player.setHealth(20);
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(5);
            player.teleportTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
        });
        context.waitTicks(15);
        List<Module> modules = context.computeOnClient(client -> names.stream().map(CompanyGameTest::module).toList());
        context.runOnClient(client -> { for (Module module : modules) module.setToggled(true, false); });
        // For a moment they do as they like, as they would before a journey begins. Forward is not where they get far in that time.
        context.waitTicks(3);
        context.runOnClient(client -> navigator.go("company", goal));
        int ticks = 0;
        float health = 20;
        double lowest = 0, highest = 0;
        while (ticks < MOST && context.computeOnClient(client -> navigator.active())) {
            context.waitTick();
            ticks++;
            health = Math.min(health, context.computeOnClient(client -> client.player.getHealth()));
            double y = context.computeOnClient(client -> client.player.getY()) - from.getY();
            lowest = Math.min(lowest, y);
            highest = Math.max(highest, y);
        }
        Navigator.State state = context.computeOnClient(client -> navigator.state());
        String problem = context.computeOnClient(client -> navigator.problem());
        double far = context.computeOnClient(client -> client.player.getX()) - from.getX();
        if (names.contains("Freecam")) {
            double away = context.computeOnClient(client -> ((Freecam) module("Freecam")).distanceFromBody());
            boolean server = world.getServer().computeOnServer(all -> world.getConnection().getServerPlayer().getX() - from.getX()) > LONG - 2;
            if (away < 5 || !server) throw new AssertionError("The camera is " + away + " from the body, and the server " + (server ? "knows" : "does not know") + " where that is");
        }
        List<String> idle = context.computeOnClient(client -> modules.stream().filter(module -> !module.isToggled()).map(Module::getName).toList());
        context.runOnClient(client -> navigator.stop());
        context.waitTicks(25);
        List<String> still = new ArrayList<>(context.computeOnClient(client -> modules.stream().filter(module -> !module.acts()).map(Module::getName).toList()));
        context.runOnClient(client -> { for (Module module : modules) module.setToggled(false, false); });
        if (!idle.isEmpty() || !still.isEmpty()) throw new AssertionError("Switched off: " + idle + ", and not carrying on afterwards: " + still);
        context.waitTicks(5);
        boolean dug = kind.equals("round") && world.getServer().computeOnServer(server -> { for (int z = -1; z <= 1; z++) if (server.overworld().getBlockState(from.offset(20, 0, z)).isAir()) return true; return false; });
        return new Walk(state, ticks, health, far, problem, lowest, highest, dug);
    }

    private static void build(net.minecraft.server.level.ServerLevel level, BlockPos from, String kind) {
        if (kind.equals("round")) {
            // Open ground with a wall across, two thick, twenty-two blocks to either end of it.
            for (int x = -3; x <= LONG + 3; x++) for (int z = -27; z <= 27; z++) for (int y = -1; y <= 4; y++) {
                boolean rim = Math.abs(z) == 27 || x == -3 || x == LONG + 3, wall = (x == 20 || x == 21) && Math.abs(z) <= 22;
                level.setBlock(from.offset(x, y, z), (y < 0 ? Blocks.STONE : rim ? Blocks.BEDROCK : wall ? Blocks.DEEPSLATE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            return;
        }
        for (int x = -3; x <= LONG + 3; x++) {
            int ground = switch (kind) {
                case "steps" -> x < 6 ? 0 : x < 18 ? (x - 3) / 3 : x < 24 ? 4 : x < 27 ? 3 : x < 30 ? 2 : -1;
                case "wall" -> x < 10 ? 0 : x < 24 ? 2 : 0;
                default -> 0;
            };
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
