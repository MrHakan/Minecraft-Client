package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import me.mrhakan.agalarhack.services.nav.Harvester;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What AutoGrind does when something happens to it: attacked, hurt, killed, out of room, a hill where the
 * house goes, a screen opened over it. In every one of these it used to stop and wait for the player.
 */
public class AutoGrindLifeGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private BlockPos base;
    private GrindExecutor grind;
    private final Map<String, String> failures = new LinkedHashMap<>();
    private final List<String> passed = new ArrayList<>();

    /** Which half of the scenes. All of them take longer than a group of tests may; the other half is {@link AutoGrindWorkGameTest}. */
    void scenes() { trouble(); }

    private void trouble() {
        check("fights off what attacks it and goes on", this::fights);
        check("runs down an archer that keeps its distance", this::archer);
        check("fights from above what is stronger", this::brute);
        check("does not wait for what cannot get to it", this::standoff);
        check("gets out of lava that ran in", this::lava);
        check("finds the way out of a pool of lava between walls", this::pool);
        check("gets out from under lava that falls into a shaft", () -> shaft(true));
        check("closes a shaft with no way out over its head", () -> shaft(false));
        check("stops until it has healed", this::heals);
        check("flies out of a shaft with lava in it and nothing to stop it with", () -> wings("own_worlds", false));
        check("flies out steadily with a fast Flight of the player's own", () -> wings("never", true));
        check("flies out of a sea of lava with no land near by", this::sea);
        check("does not fly out where that is not allowed", () -> wings("never", false));
        check("eats in peace with a monster behind the wall", this::behindAWall);
        check("knows what there is to eat", this::everyFood);
        check("goes for food when it is too badly hurt to heal", this::huntsWhenHurt);
        check("goes on no hunt by night when it is badly hurt", this::nightHunt);
        check("goes on no hunt past a monster when it is badly hurt", this::watchedHunt);
        check("works on when it is badly hurt and there is nothing to eat", this::nothingToEat);
        check("works on where nobody heals by themselves", this::nothingHeals);
        check("fights back while it waits to try again", this::foughtInAPause);
        check("fights back after it has asked for the player", this::foughtWhenGivenUp);
        check("keeps out of it when told to while it waits by itself", this::heldWhileWaiting);
        check("gets out of lava while it waits", this::lavaInAPause);
        check("gets out of lava as soon as the player lets go of the keys", this::lavaAfterTheKeys);
        check("does not fight with a screen of the player open", this::foughtBehindAScreen);
        check("leaves the player's own pause and the player's own keys alone", this::handsOff);
        check("gets up again and fetches what it dropped", this::revives);
        check("throws away what a campaign has no use for", this::throwsAway);
        check("makes what it needs with a full pack", this::fullPack);
    }

    final void work() {
        check("says that the pack is full before it digs, and goes on once there is room", this::noRoom);
        check("puts what it digs on top of more of the same in a full pack", this::roomOnAStack);
        check("says so when what it digs does not go into the pack", this::otherWood);
        check("uses another furnace when there is something of the player's in one", this::furnaceInUse);
        check("makes a furnace when there is something of the player's in the only one", this::onlyFurnaceInUse);
        check("leaves a furnace alone that it only finds beside the crafting table", this::furnaceOnTheWay);
        check("makes a new table rather than walking far back to one", this::farTable);
        check("puts down the new table it made and does not walk back to the old one", this::secondTable);
        check("goes back to a table close by rather than making another", this::tableCloseBy);
        check("eats in front of a furnace without opening it", this::eatsAtTheFurnace);
        check("puts a table down without standing in its way", this::atTheEdge);
        check("uses the table it has put into the wall of a shaft", () -> shaftTable(false));
        check("makes its table with water running into the shaft", () -> shaftTable(true));
        check("puts back what was left on the cursor", this::strandedCursor);
        check("gets out of the water to heal", this::drowning);
        check("puts what it makes on top of more of the same", this::stacks);
        check("clears the plot and nothing somebody built", this::clears);
        check("builds where grass grows", this::buildsInGrass);
        check("builds a portal where a tree stands", () -> portalInATree(2, 1));
        check("builds a portal where a tree stands on its corner", () -> portalInATree(0, 2));
        check("builds a portal where a tree with a bare foot stands", () -> portalInATree(2, 2));
        check("steps out of the way of what it builds", this::inItsOwnWay);
        check("builds where it has climbed on cobblestone of its own", this::ownSteps);
        check("takes no roof for a building plot", this::underARoof);
        check("takes no paved yard for a building plot", this::pavedYard);
        check("keeps its plot once it has built on it", this::keepsItsPlot);
        check("takes no cobbled yard for a building plot", this::cobbledYard);
        check("takes its logs from the tree and not from the house", this::logsFromTheTree);
        check("puts the table down where a fight has led it", this::tableAfterAFight);
        check("gathers nothing for a house that stands", this::standingHouse);
        check("takes ore that is at hand", this::takesOre);
        check("digs no more than it needs", this::digsEnough);
        check("makes a new table and furnace when both go in the middle of smelting", this::stationsGone);
        check("goes on by itself when a screen closes", this::triesAgain);
        check("goes on by itself after a campaign that found nowhere to build", this::afterNoPlot);
        check("copies a template where there is no room for a table", this::noRoomForATable);
        check("works on behind the chat", this::behindTheChat);
        check("makes things behind the menu and leaves it open", this::behindTheMenu);
        check("fights and eats behind the menu", this::dangerBehindTheMenu);
        check("works on in a window nobody looks at", this::anotherWindow);
        check("leaves the pack alone while the player is in it", this::besideTheInventory);
        check("waits while the game itself is paused", this::pausedGame);
        check("gets ashore before it opens a furnace", this::furnaceFromTheWater);
        check("gets out of water it falls into at a furnace", this::fallsInAtTheFurnace);
            // The last one, because it ends in another dimension if it goes wrong.
        check("goes home through a portal that has gone out when its plan breaks in the Nether", this::homeFromTheNether);
    }

    private interface Check { String run(); }

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(true).create()) {
            world = opened;
            world.getConnection().waitForChunksRender();
            grind = context.computeOnClient(client -> ClientServices.require(GrindExecutor.class));
            onServer(player -> {
                var server = player.level().getServer();
                server.setDifficulty(Difficulty.NORMAL, true);
                server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
                server.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
                server.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, server);
            });
            base = context.computeOnClient(client -> client.player.blockPosition()).offset(12, 0, 12);
            scenes();
        } finally {
            context.runOnClient(client -> { if (grind != null) grind.stop(); });
        }
        LOGGER.info("AutoGrind looked after itself ({}): {}", passed.size(), String.join(", ", passed));
        if (!failures.isEmpty()) {
            StringBuilder report = new StringBuilder("AutoGrind on its own: " + failures.size() + " failed");
            failures.forEach((name, reason) -> report.append("\n  ").append(name).append(": ").append(reason));
            throw new AssertionError(report.toString());
        }
    }

    private String fights() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.STONE_SWORD));
        run("cobblestone", 6);
        context.waitTicks(10);
        onServer(player -> {
            Mob husk = EntityTypes.HUSK.spawn(player.level(), base.offset(0, 0, -7), EntitySpawnReason.COMMAND);
            husk.setPersistenceRequired();
            husk.setTarget(player);
        });
        boolean[] fought = new boolean[1];
        String end = finish(1600, () -> { fought[0] |= String.valueOf(grind.currentTask()).startsWith("fighting"); return true; });
        if (end != null) return end;
        int left = alive(EntityTypes.HUSK);
        return !fought[0] ? "never noticed it was being attacked" : left > 0 ? "finished with the husk still alive" : null;
    }

    /** With enough to do that it cannot be over before the first arrow hits. Six blocks are dug in seven seconds, and an archer that misses for as long as that is rightly left alone. */
    private String archer() {
        stone(8);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.STONE_SWORD), new ItemStack(Items.COOKED_BEEF, 8));
        run("cobblestone", 24);
        context.waitTicks(10);
        onServer(player -> {
            Mob skeleton = EntityTypes.SKELETON.spawn(player.level(), base.offset(0, 0, -10), EntitySpawnReason.COMMAND);
            // By day it would burn without one, and settle the matter by itself.
            skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            skeleton.setPersistenceRequired();
            skeleton.setTarget(player);
        });
        boolean[] died = new boolean[1];
        String end = finish(2400, () -> { died[0] |= grind.revival.active(); return true; });
        if (end != null) return end;
        int left = alive(EntityTypes.SKELETON);
        return died[0] ? "was shot dead" : left > 0 ? "finished with the skeleton still alive" : null;
    }

    private String brute() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.DIRT, 32), new ItemStack(Items.COOKED_BEEF, 16));
        onServer(player -> {
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        });
        run("cobblestone", 6);
        context.waitTicks(10);
        onServer(player -> {
            // Two of them, which nobody survives on the ground.
            for (int side = -1; side <= 1; side += 2) {
                var brute = EntityTypes.PIGLIN_BRUTE.spawn(player.level(), base.offset(3 * side, 0, -11), EntitySpawnReason.COMMAND);
                brute.setImmuneToZombification(true);
                brute.setPersistenceRequired();
                brute.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_AXE));
                // They see 12 blocks far, give or take a tenth that the game rolls for each, and stand 11.4 away:
                // now and then one of them would never see anybody and wander off.
                brute.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).setBaseValue(32);
                brute.getBrain().setMemoryWithExpiry(net.minecraft.world.entity.ai.memory.MemoryModuleType.ANGRY_AT, player.getUUID(), 3000);
            }
        });
        boolean[] died = new boolean[1], above = new boolean[1];
        float[] least = { 20 };
        String end = finish(3000, () -> {
            died[0] |= grind.revival.active();
            above[0] |= String.valueOf(grind.currentTask()).startsWith("getting out of reach");
            var player = net.minecraft.client.Minecraft.getInstance().player;
            if (player != null) least[0] = Math.min(least[0], player.getHealth());
            return true;
        });
        int left = alive(EntityTypes.PIGLIN_BRUTE);
        LOGGER.info("    two piglin brutes: {} left, never below {} health", left, least[0]);
        return died[0] ? "was killed" : end != null ? end : !above[0] ? "never tried to get out of reach" : left > 0 ? "finished with " + left + " of them still alive" : null;
    }

    /** Down a pit beside the work, in plain sight, too far down to be hit and with no way up. */
    private String standoff() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.STONE_SWORD));
        onServer(player -> {
            for (int x = -1; x <= 2; x++) {
                put(base.offset(x, -1, -1), Blocks.AIR);
                for (int down = 1; down <= 3; down++) put(base.offset(x, -down, -2), Blocks.AIR);
            }
            Mob husk = EntityTypes.HUSK.spawn(player.level(), base.offset(0, -3, -2), EntitySpawnReason.COMMAND);
            // One in twenty is a baby, and too small to be seen over the edge from where the work is. A grown one
            // left to itself walks about down there until it is out of sight as well.
            husk.setBaby(false);
            husk.stopRiding();
            husk.setNoAi(true);
            husk.setPersistenceRequired();
        });
        context.waitTicks(5);
        String there = context.computeOnClient(client -> {
            for (Entity entity : client.level.entitiesForRendering()) if (entity instanceof Mob mob)
                return String.format(java.util.Locale.ROOT, "%s %.1f away, %s sight", mob.isBaby() ? "a baby" : "a grown one", client.player.distanceTo(mob), client.player.hasLineOfSight(mob) ? "in" : "out of");
            return "nothing there";
        });
        run("cobblestone", 6);
        boolean[] seen = new boolean[1];
        String end = finish(1600, () -> { seen[0] |= String.valueOf(grind.currentTask()).startsWith("fighting"); return true; });
        return end != null ? end : !seen[0] ? "never took notice of it, which proves nothing: " + there : null;
    }

    /** A pocket of it let in over the player's feet while it works, as happens underground. */
    private String lava() {
        stone(10);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.COOKED_BEEF, 16));
        onServer(player -> {
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        });
        run("cobblestone", 8);
        for (int tick = 0; tick < 600 && count(Items.COBBLESTONE) < 2; tick++) context.waitTick();
        onServer(player -> { BlockPos at = player.blockPosition(); for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (level().getBlockState(at.offset(x, 0, z)).canBeReplaced()) put(at.offset(x, 0, z), Blocks.LAVA); });
        context.waitFor(client -> client.player.isInLava(), 60);
        int ticks = 0;
        while (ticks++ < 100 && context.computeOnClient(client -> client.player.isInLava())) context.waitTick();
        float health = context.computeOnClient(client -> client.player.getHealth());
        LOGGER.info("    out of the lava after {} ticks with {} health", ticks, health);
        // Up an edge or on wings it takes thirty at the most. Whoever swims for fifty burns to death afterwards.
        if (ticks >= 45) return "was in it for " + ticks + " ticks";
        onServer(player -> { for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-8, -2, -8), player.blockPosition().offset(8, 3, 8))) if (level().getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA)) put(pos, Blocks.AIR); });
        boolean[] died = new boolean[1];
        String end = finish(3000, () -> { died[0] |= grind.revival.active(); return true; });
        return end != null ? end : died[0] ? "burned to death" : null;
    }

    /** Two deep, with walls round it and dry ground right behind them. The only way out is at the far end. */
    private String pool() {
        stone(3);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.COOKED_BEEF, 16));
        onServer(player -> {
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            for (int x = 3; x <= 9; x++) for (int z = 5; z <= 7; z++) for (int y = -2; y <= 3; y++)
                put(base.offset(x, y, z), x == 9 ? y < 0 ? Blocks.DIRT : Blocks.AIR : x == 3 || z != 6 ? Blocks.STONE_BRICKS : y < 0 ? Blocks.LAVA : Blocks.AIR);
        });
        run("cobblestone", 3);
        context.waitTicks(10);
        onServer(player -> player.teleportTo(base.getX() + 4.5, base.getY() - 1.5, base.getZ() + 6.5));
        context.waitFor(client -> client.player.isInLava(), 60);
        int ticks = 0;
        while (ticks++ < 200 && context.computeOnClient(client -> client.player.isInLava())) context.waitTick();
        float health = context.computeOnClient(client -> client.player.getHealth());
        LOGGER.info("    out of the pool after {} ticks with {} health", ticks, health);
        return ticks >= 200 || health <= 0 ? "never got out" : null;
    }

    /**
     * At the bottom of a shaft one wide that was dug down for something, with lava coming down it from far above. Beside the
     * player there is a pocket two high, or nothing but rock.
     */
    private String shaft(boolean pocket) {
        BlockPos down = base.offset(8, 0, 8);
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(down.offset(-4, -1, -4), down.offset(4, 9, 4))) put(pos, Blocks.STONE);
            for (int y = 0; y <= 8; y++) put(down.above(y), Blocks.AIR);
            if (pocket) for (int y = 0; y <= 1; y++) put(down.offset(0, y, 1), Blocks.AIR);
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            player.teleportTo(down.getX() + 0.5, down.getY(), down.getZ() + 0.5);
        });
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.COOKED_BEEF, 16), new ItemStack(Items.COBBLESTONE, 20));
        context.waitTicks(10);
        run("cobblestone", 28);
        context.waitTicks(3);
        onServer(player -> {
            var falling = Blocks.LAVA.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 8);
            put(down.above(8), Blocks.LAVA);
            for (int y = 1; y < 8; y++) level().setBlock(down.above(y), falling, Block.UPDATE_ALL);
        });
        context.waitFor(client -> client.player.isInLava(), 60);
        StringBuilder trail = new StringBuilder();
        int burnt = 0, last = 0;
        double highest = 0;
        // Out of it is out of it for good, not for as long as it takes to run after the player.
        for (int tick = 0; tick < 600 && tick - last < 200; tick++) {
            boolean in = context.computeOnClient(client -> client.player.isInLava());
            if (in) { burnt++; last = tick; }
            highest = Math.max(highest, context.computeOnClient(client -> client.player.getY()) - down.getY());
            String now = context.computeOnClient(client -> client.player.position().subtract(down.getX(), down.getY(), down.getZ())
                    + (in ? " in it, " : " out of it, ") + client.player.getHealth() + " health, " + (grind.running() ? grind.currentTask() : grind.blockedReason()));
            if (tick % 20 == 0) trail.append("\n      ").append(tick).append(": ").append(now);
            if (context.computeOnClient(client -> client.player.isDeadOrDying())) break;
            context.waitTick();
        }
        float health = context.computeOnClient(client -> client.player.getHealth());
        LOGGER.info("    {} ticks in the lava, the last of them {}, up to {} blocks up, {} health left{}", burnt, last, highest, health, trail);
        return health <= 0 ? "burned to death" : last > 200 ? "was still getting into it after " + last + " ticks" : null;
    }

    /**
     * At the bottom of a shaft that is open above, with lava running in from the side halfway up and not one block in the pack. There is no
     * swimming up that: lava lets go of nobody faster than half a block a second, and above where it runs in there is nothing to climb.
     */
    private String wings(String where, boolean own) {
        var flight = me.mrhakan.agalarhack.AgalarHackClient.moduleManager.getModule("Flight");
        var pathfinder = me.mrhakan.agalarhack.AgalarHackClient.moduleManager.getModule("Pathfinder");
        BlockPos down = base.offset(8, 0, 8);
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(down.offset(-4, -1, -4), down.offset(4, 8, 4))) put(pos, Blocks.STONE);
            for (int y = 0; y <= 8; y++) put(down.above(y), Blocks.AIR);
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            player.teleportTo(down.getX() + 0.5, down.getY(), down.getZ() + 0.5);
        });
        give(new ItemStack(Items.STONE_PICKAXE));
        context.waitTicks(10);
        context.runOnClient(client -> pathfinder.settings.setSetting("flight", where));
        run("cobblestone", 6);
        context.runOnClient(client -> grind.pause("a trial pause"));
        onServer(player -> put(down.offset(1, 4, 0), Blocks.LAVA));
        // Switched on by the player themselves it may be used whatever the setting says, and at a speed that nobody can steer in a shaft.
        if (own) context.runOnClient(client -> { flight.settings.setSetting("speed", 0.5); flight.setToggled(true); });
        context.waitFor(client -> client.player.isInLava(), 200);
        boolean flew = false;
        int burnt = 0, tick = 0, landed = -1;
        double highest = 0;
        StringBuilder trail = new StringBuilder();
        for (; tick < 160 && !context.computeOnClient(client -> client.player.isDeadOrDying()); tick++) {
            String now = context.computeOnClient(client -> client.player.position().subtract(down.getX(), down.getY(), down.getZ())
                    + (client.player.isInLava() ? " in it, " : ", ") + client.player.getHealth() + " health, " + grind.currentTask());
            if (tick % 5 == 0) trail.append("\n      ").append(tick).append(": ").append(now);
            flew |= context.computeOnClient(client -> client.player.getAbilities().flying);
            if (context.computeOnClient(client -> client.player.isInLava())) burnt++;
            highest = Math.max(highest, context.computeOnClient(client -> client.player.getY()) - down.getY());
            if (context.computeOnClient(client -> client.player.onGround() && client.player.getY() > down.getY() + 8.5)) { landed = tick; break; }
            context.waitTick();
        }
        if (own) context.runOnClient(client -> { flight.setToggled(false); flight.settings.setSetting("speed", 0.1); });
        context.waitTicks(3);
        boolean dead = context.computeOnClient(client -> client.player.isDeadOrDying()), up = context.computeOnClient(client -> client.player.onGround() && client.player.getY() > down.getY() + 8.5);
        boolean left = context.computeOnClient(client -> client.player.getAbilities().flying || client.player.getAbilities().mayfly);
        context.runOnClient(client -> pathfinder.settings.setSetting("flight", "own_worlds"));
        LOGGER.info("    {}: {} ticks in the lava, on the ground after {}, up to {} blocks up, {} health left, {}{}", where, burnt, landed, highest, context.computeOnClient(client -> client.player.getHealth()), flew ? "flew" : "did not fly", trail);
        if (where.equals("never") && !own) return flew ? "flew all the same" : null;
        return dead ? "burned to death" : !up ? "did not get to the top" : burnt > 30 || landed > 80 ? "took " + landed + " ticks, " + burnt + " of them in the lava" : left ? "was still able to fly afterwards" : null;
    }

    /** In the middle of a sea of it, further from any shore than one can look in all directions: up first, and over it to the land. */
    private String sea() {
        BlockPos middle = base.offset(0, -1, 60);
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-24, -2, -24), middle.offset(24, 0, 24))) put(pos, pos.getY() < middle.getY() - 1 ? Blocks.STONE : Blocks.LAVA);
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            player.teleportTo(middle.getX() + 0.5, middle.getY() + 3, middle.getZ() + 0.5);
        });
        context.waitTicks(2);
        run("cobblestone", 6);
        context.waitFor(client -> client.player.isInLava(), 100);
        StringBuilder trail = new StringBuilder();
        int burnt = 0, landed = -1;
        for (int tick = 0; tick < 500 && landed < 0 && !context.computeOnClient(client -> client.player.isDeadOrDying()); tick++) {
            boolean in = context.computeOnClient(client -> client.player.isInLava());
            if (in) burnt++;
            String now = context.computeOnClient(client -> client.player.position().subtract(middle.getX(), middle.getY(), middle.getZ())
                    + (in ? " in it, " : ", ") + client.player.getHealth() + " health, " + grind.currentTask());
            if (tick % 20 == 0) trail.append("\n      ").append(tick).append(": ").append(now);
            if (!in && tick > 5 && context.computeOnClient(client -> client.player.onGround())) landed = tick;
            context.waitTick();
        }
        double far = context.computeOnClient(client -> Math.max(Math.abs(client.player.getX() - middle.getX() - 0.5), Math.abs(client.player.getZ() - middle.getZ() - 0.5)));
        LOGGER.info("    {} ticks in the lava, ashore after {}, {} blocks from the middle, {} health left{}", burnt, landed, far, context.computeOnClient(client -> client.player.getHealth()), trail);
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-24, -2, -24), middle.offset(24, 0, 24))) level().setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
        float health = context.computeOnClient(client -> client.player.getHealth());
        return landed < 0 ? "did not get ashore" : health < 8 ? "was burnt on the way, down to " + health + " health" : far < 22 ? "came down " + far + " blocks from the middle" : null;
    }

    private String heals() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.COOKED_BEEF, 16));
        onServer(player -> { player.setHealth(4); player.getFoodData().setFoodLevel(17); });
        context.waitFor(client -> client.player.getHealth() <= 5, 60);
        run("cobblestone", 4);
        context.waitTicks(20);
        String doing = context.computeOnClient(client -> grind.currentTask());
        int before = count(Items.COBBLESTONE);
        if (doing == null || !doing.startsWith("recovering")) return "went to work with four health points left: " + doing;
        String end = finish(2400, () -> true);
        float health = context.computeOnClient(client -> client.player.getHealth());
        return end != null ? end : health < GrindGuard.HEALED ? "went back to work with " + health + " health" : before > 0 ? "dug while it was recovering" : null;
    }

    /** Near enough to be heard and with a wall between. It is no reason to go hungry, nor to run from. */
    private String behindAWall() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.GOLDEN_CARROT, 16));
        onServer(player -> {
            for (int x = -7; x <= -3; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y <= 3; y++)
                put(base.offset(x, y, z), x == -7 || x == -3 || Math.abs(z) == 2 || y == 3 ? Blocks.STONE_BRICKS : Blocks.AIR);
            Mob husk = EntityTypes.HUSK.spawn(player.level(), base.offset(-5, 0, 0), EntitySpawnReason.COMMAND);
            husk.setBaby(false);
            husk.stopRiding();
            husk.setPersistenceRequired();
        });
        starve(4, 12);
        run("cobblestone", 4);
        for (int tick = 0; tick < 200 && count(Items.GOLDEN_CARROT) > 14; tick++) context.waitTick();
        String doing = context.computeOnClient(client -> grind.currentTask() + ", " + Math.round(client.player.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(base))) + " blocks away");
        return count(Items.GOLDEN_CARROT) > 14 ? "had eaten " + (16 - count(Items.GOLDEN_CARROT)) + " carrots after ten seconds, " + doing : alive(EntityTypes.HUSK) < 1 ? "the husk was gone, which proves nothing" : null;
    }

    /** Every food of the game is one it eats or one it has a reason to leave alone, so that a new one is not forgotten. */
    private String everyFood() {
        java.util.Set<String> left = java.util.Set.of("beef", "porkchop", "mutton", "chicken", "rabbit", "cod", "salmon", "potato", "rotten_flesh", "spider_eye", "poisonous_potato",
                "pufferfish", "suspicious_stew", "chorus_fruit", "golden_apple", "enchanted_golden_apple", "pufferfish_bucket", "salmon_bucket", "cod_bucket", "tropical_fish_bucket");
        List<String> forgotten = new ArrayList<>(), unknown = new ArrayList<>();
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
            boolean food = context.computeOnClient(client -> new ItemStack(item).has(net.minecraft.core.component.DataComponents.FOOD));
            if (food && !SurvivalTasks.safeFood(name) && !left.contains(name)) forgotten.add(name);
            if (!food && SurvivalTasks.safeFood(name)) unknown.add(name);
        }
        return !forgotten.isEmpty() ? "does not know " + forgotten : !unknown.isEmpty() ? "would eat " + unknown : null;
    }

    /** Three health points, too hungry to heal and nothing to eat. Standing still it would stay like that for good. */
    private String huntsWhenHurt() {
        stone(6);
        // No tree grows here for a table to make another furnace at, should the hunt lead too far away from this one.
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.COAL, 4), new ItemStack(Items.FURNACE));
        onServer(player -> {
            put(base.offset(-2, 0, 0), Blocks.FURNACE);
            for (int i = 0; i < 4; i++) EntityTypes.COW.spawn(player.level(), base.offset(-4, 0, -3 + 2 * i), EntitySpawnReason.COMMAND).setPersistenceRequired();
        });
        starve(3, 10);
        run("cobblestone", 4);
        StringBuilder trail = new StringBuilder();
        String[] last = { "" };
        String end = finish(4800, () -> {
            var client = net.minecraft.client.Minecraft.getInstance();
            String now = (grind.running() ? grind.currentTask() : grind.blockedReason()) + (client.player.containerMenu == client.player.inventoryMenu ? "" : grind.stations.ownsMenu() ? ", its own menu open" : ", a menu open");
            if (!now.equals(last[0])) trail.append("\n      ").append(client.player.tickCount).append(": ").append(last[0] = now).append(", food ").append(client.player.getFoodData().getFoodLevel());
            return true;
        });
        float health = context.computeOnClient(client -> client.player.getHealth());
        return end != null ? end + trail : health < GrindGuard.HEALED ? "finished with " + health + " health and " + alive(EntityTypes.COW) + " of 4 cows left" + trail : null;
    }

    private String nightHunt() {
        world.getServer().runCommand("time set 18000");
        try {
            return staysAtWork(() -> { });
        } finally {
            world.getServer().runCommand("time set 1000");
        }
    }

    /** It stands there and does nothing, so that it is the hunt alone that is looked at. */
    private String watchedHunt() {
        return staysAtWork(() -> onServer(player -> {
            Mob husk = EntityTypes.HUSK.spawn(player.level(), base.offset(-9, 0, 0), EntitySpawnReason.COMMAND);
            husk.setBaby(false);
            husk.stopRiding();
            husk.setNoAi(true);
            husk.setPersistenceRequired();
        }));
    }

    private String staysAtWork(Runnable danger) {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE));
        onServer(player -> { for (int i = 0; i < 2; i++) EntityTypes.COW.spawn(player.level(), base.offset(-7, 0, -2 + 4 * i), EntitySpawnReason.COMMAND).setPersistenceRequired(); });
        danger.run();
        starve(3, 10);
        run("cobblestone", 4);
        String end = finish(1200, () -> true);
        return end != null ? end : alive(EntityTypes.COW) < 2 ? "went hunting all the same" : null;
    }

    /** The same without an animal for as far as it looks. Then it has to say so, and do what it was asked for. */
    private String nothingToEat() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE));
        starve(3, 10);
        run("cobblestone", 4);
        return finish(9000, () -> true);
    }

    /** With enough to eat and a rule of the world against healing. */
    private String nothingHeals() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.COOKED_BEEF, 16));
        onServer(player -> player.level().getGameRules().set(GameRules.NATURAL_HEALTH_REGENERATION, false, player.level().getServer()));
        try {
            starve(3, 10);
            run("cobblestone", 4);
            return finish(1600, () -> true);
        } finally {
            onServer(player -> player.level().getGameRules().set(GameRules.NATURAL_HEALTH_REGENERATION, true, player.level().getServer()));
        }
    }

    private void starve(float health, int food) {
        onServer(player -> { player.setHealth(health); player.getFoodData().setFoodLevel(food); player.getFoodData().setSaturation(0); });
        context.waitFor(client -> client.player.getHealth() <= health && client.player.getFoodData().getFoodLevel() <= food, 60);
    }

    private void husk() {
        onServer(player -> {
            Mob husk = EntityTypes.HUSK.spawn(player.level(), base.offset(0, 0, -2), EntitySpawnReason.COMMAND);
            husk.setBaby(false);
            husk.stopRiding();
            husk.setPersistenceRequired();
            husk.setTarget(player);
        });
        for (int tick = 0; tick < 60 && context.computeOnClient(client -> !hasEnemy(client)); tick++) context.waitTick();
    }

    private static boolean hasEnemy(net.minecraft.client.Minecraft client) {
        for (Entity entity : client.level.entitiesForRendering()) if (entity instanceof net.minecraft.world.entity.monster.Enemy) return true;
        return false;
    }

    private String foughtInAPause() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.STONE_SWORD));
        run("cobblestone", 6);
        husk();
        context.runOnClient(client -> grind.pause("a trial pause"));
        // Less than it waits before it goes on by itself.
        for (int tick = 0; tick < 150 && alive(EntityTypes.HUSK) > 0; tick++) context.waitTick();
        return attacked();
    }

    private String foughtWhenGivenUp() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.STONE_SWORD));
        run("cobblestone", 6);
        // The same trouble every time, only somewhere else.
        for (int tick = 0; tick < 2000; tick++) {
            String reason = "a trial pause at " + tick + " 64 " + -tick;
            if (!context.computeOnClient(client -> { if (grind.running()) grind.pause(reason); return grind.retries(); })) break;
            context.waitTick();
        }
        if (context.computeOnClient(client -> grind.retries() || grind.running())) return "never gave up, which proves nothing";
        husk();
        for (int tick = 0; tick < 300 && alive(EntityTypes.HUSK) > 0; tick++) context.waitTick();
        String end = attacked();
        // And then it leaves the controls alone again.
        context.waitTicks(20);
        return end != null ? end : context.computeOnClient(client -> grind.navigator.active() || grind.guard.doing() != null) ? "went on holding the controls" : null;
    }

    /** Neither fights nor gets up again: whoever says "pause" has taken over, also when it was not doing anything just then. */
    private String heldWhileWaiting() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.STONE_SWORD));
        run("cobblestone", 6);
        context.waitTicks(5);
        boolean held = context.computeOnClient(client -> { grind.pause("a trial pause"); return grind.hold(); });
        if (!held) return "said that there was nothing to pause";
        husk();
        for (int tick = 0; tick < 60; tick++) {
            if (context.computeOnClient(client -> grind.guard.doing() != null || grind.running() || grind.navigator.active())) return "went on all the same";
            context.waitTick();
        }
        onServer(player -> player.kill(player.level()));
        context.waitFor(client -> client.player.isDeadOrDying(), 60);
        context.waitTicks(60);
        return context.computeOnClient(client -> !client.player.isDeadOrDying()) ? "got up again by itself" : null;
    }

    private String attacked() {
        float health = context.computeOnClient(client -> client.player.getHealth());
        int left = alive(EntityTypes.HUSK);
        LOGGER.info("    {} health left, {} husks", health, left);
        return died() ? "let it hit until it was dead" : left > 0 ? "let it hit, down to " + health + " health" : null;
    }

    private boolean died() { return context.computeOnClient(client -> client.player.isDeadOrDying() || grind.revival.deaths() > 0); }

    private String lavaInAPause() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE));
        run("cobblestone", 6);
        context.waitTicks(5);
        context.runOnClient(client -> grind.pause("a trial pause"));
        onServer(player -> { BlockPos at = player.blockPosition(); put(at, Blocks.LAVA); });
        context.waitFor(client -> client.player.isInLava(), 60);
        int ticks = 0;
        while (ticks++ < 100 && context.computeOnClient(client -> client.player.isInLava())) context.waitTick();
        return died() ? "burned to death in it" : ticks >= 100 ? "stood in it for five seconds, with " + context.computeOnClient(client -> client.player.getHealth()) + " health left" : null;
    }

    private String lavaAfterTheKeys() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE));
        run("cobblestone", 6);
        context.waitTicks(5);
        context.getInput().holdKey(options -> options.keyShift);
        context.runOnClient(client -> grind.pause("a trial pause"));
        context.waitTicks(5);
        context.getInput().releaseKey(options -> options.keyShift);
        onServer(player -> put(player.blockPosition(), Blocks.LAVA));
        context.waitFor(client -> client.player.isInLava(), 60);
        int ticks = 0;
        while (ticks++ < 60 && context.computeOnClient(client -> client.player.isInLava())) context.waitTick();
        return died() ? "burned to death in it" : ticks >= 60 ? "was still in it after three seconds" : null;
    }

    private String foughtBehindAScreen() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.STONE_SWORD));
        run("cobblestone", 6);
        context.waitTicks(5);
        context.runOnClient(client -> grind.pause("a trial pause"));
        open(client -> new ChatScreen("", false));
        husk();
        boolean fought = false;
        for (int tick = 0; tick < 80; tick++) { context.waitTick(); fought |= context.computeOnClient(client -> grind.guard.doing() != null); }
        context.runOnClient(client -> client.gui.setScreen(null));
        return fought ? "took the controls while the player was writing" : null;
    }

    /** {@code .grind pause} is the player's, and so is the way they walk while it waits for something. */
    private String handsOff() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.STONE_SWORD));
        run("cobblestone", 6);
        context.waitTicks(5);
        context.runOnClient(client -> grind.hold());
        husk();
        for (int tick = 0; tick < 60; tick++) {
            context.waitTick();
            if (context.computeOnClient(client -> grind.guard.doing() != null || grind.navigator.active())) return "took the controls in the player's own pause";
        }
        onServer(player -> player.setHealth(20));
        context.runOnClient(client -> grind.resume());
        context.waitTick();
        context.getInput().holdKey(options -> options.keyShift);
        try {
            context.runOnClient(client -> grind.pause("a trial pause"));
            context.waitTicks(3);
            for (int tick = 0; tick < 60; tick++) {
                context.waitTick();
                if (context.computeOnClient(client -> grind.guard.doing() != null || grind.navigator.active())) return "took the controls away from a player who was using them";
            }
        } finally {
            context.getInput().releaseKey(options -> options.keyShift);
        }
        return null;
    }

    private String revives() {
        stone(10);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.DIAMOND, 3));
        run("cobblestone", 8);
        // By what has been dug and not by what is carried: it may pick up all eight in one go, and be done with them.
        // Asked only once it is at work, because until then the harvester still has the count of the time before.
        for (int tick = 0; tick < 600 && !context.computeOnClient(client -> grind.harvester.owns(GrindExecutor.OWNER) && grind.harvester.dug() >= 3); tick++) context.waitTick();
        if (!context.computeOnClient(client -> grind.running())) return "was done before it could die, which proves nothing";
        onServer(player -> player.kill(player.level()));
        context.waitFor(client -> !client.player.isAlive() || grind.revival.active(), 60);
        String end = finish(3000, () -> true);
        if (end != null) return end;
        int diamonds = count(Items.DIAMOND), cobble = count(Items.COBBLESTONE);
        return diamonds == 3 && cobble >= 8 ? null : "came back with " + diamonds + " of 3 diamonds and " + cobble + " of 8 cobblestone";
    }

    /** Crafting gives torches four at a time. Thirty-two of them are one stack, not eight. */
    private String stacks() {
        give(new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 8));
        run("torch", 32);
        String end = finish(1200, () -> true);
        if (end != null) return end;
        int slots = world.getServer().computeOnServer(server -> {
            int count = 0;
            for (int slot = 0; slot < 36; slot++) if (serverPlayer().getInventory().getItem(slot).is(Items.TORCH)) count++;
            return count;
        });
        return slots == 1 && count(Items.TORCH) == 32 ? null : count(Items.TORCH) + " torches in " + slots + " slots";
    }

    private String throwsAway() {
        onServer(player -> {
            var inventory = player.getInventory();
            inventory.setItem(0, new ItemStack(Items.STONE_PICKAXE));
            inventory.setItem(1, new ItemStack(Items.RAW_IRON, 20));
            inventory.setItem(2, new ItemStack(Items.COOKED_BEEF, 8));
            for (int slot = 3; slot < 36; slot++) inventory.setItem(slot, new ItemStack(slot % 3 == 0 ? Items.ANDESITE : slot % 3 == 1 ? Items.WHEAT_SEEDS : Items.ROTTEN_FLESH, 64));
            player.inventoryMenu.broadcastChanges();
        });
        context.waitTicks(10);
        SurvivalTasks tasks = new SurvivalTasks(grind, SurvivalProgression.Tier.IRON, base);
        context.runOnClient(client -> tasks.tasks());
        for (int tick = 0; tick < 100; tick++) { context.runOnClient(client -> tasks.maintain()); context.waitTick(); }
        int free = context.computeOnClient(client -> { int n = 0; for (int i = 0; i < 36; i++) if (client.player.getInventory().getItem(i).isEmpty()) n++; return n; });
        return free < 2 ? "only " + free + " slots free" : count(Items.RAW_IRON) != 20 || count(Items.COOKED_BEEF) != 8 || count(Items.STONE_PICKAXE) != 1 ? "threw away something it needs" : null;
    }

    private String eatsAtTheFurnace() {
        onServer(player -> {
            player.level().setBlockAndUpdate(base.offset(0, 1, 1), Blocks.FURNACE.defaultBlockState());
            player.addItem(new ItemStack(Items.COOKED_BEEF, 8));
            player.getFoodData().setFoodLevel(8);
        });
        context.waitFor(client -> client.player.getFoodData().getFoodLevel() <= 8 && client.level.getBlockState(base.offset(0, 1, 1)).is(Blocks.FURNACE), 60);
        context.getInput().lookAt(base.offset(0, 1, 1));
        context.waitTicks(3);
        boolean opened = false;
        for (int tick = 0; tick < 200 && !opened && context.computeOnClient(client -> client.player.getFoodData().getFoodLevel()) < 16; tick++) {
            context.runOnClient(client -> grind.eat(16));
            context.waitTick();
            opened = context.computeOnClient(client -> client.gui.screen() != null);
        }
        context.runOnClient(client -> { grind.inventory.release(GrindExecutor.OWNER); client.gui.setScreen(null); });
        int food = context.computeOnClient(client -> client.player.getFoodData().getFoodLevel());
        return opened ? "opened the furnace" : food < 16 ? "ate up to " + food + " only" : null;
    }

    /** At the edge of a block the player takes up some of the next one as well, and nothing can be put there. */
    /**
     * At the bottom of a shaft one wide, as after digging for stone. From there no more than the lower half of a table in the wall is to be seen. Counted as out of sight,
     * it was left there, and another was made somewhere else: 2,400 ticks and not done, where it takes 85. With water to the knees it used to jump all the while it dug
     * its way out, and dig at a fifth of the speed for that: 950 to 1,200, and 280 to 350 on its feet.
     */
    private String shaftTable(boolean wet) {
        BlockPos down = base.offset(8, 0, 8);
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(down.offset(-5, -1, -5), down.offset(5, 6, 5))) put(pos, Blocks.STONE);
            for (int y = 0; y <= 6; y++) put(down.above(y), Blocks.AIR);
            if (wet) {
                for (int x = 2; x <= 4; x++) put(down.offset(x, 0, 0), Blocks.WATER);
                level().setBlockAndUpdate(down.east(), Blocks.WATER.defaultBlockState());
            }
            player.teleportTo(down.getX() + 0.5, down.getY(), down.getZ() + 0.5);
        });
        give(new ItemStack(Items.WOODEN_PICKAXE), new ItemStack(Items.CRAFTING_TABLE), new ItemStack(Items.STICK, 2), new ItemStack(Items.COBBLESTONE, 10), new ItemStack(Items.DIRT, 5));
        context.waitTicks(40);
        run("stone_pickaxe", 1);
        String end = finish(wet ? 600 : 250, () -> true);
        // It would go on protecting its table, and whatever the next scene puts in the same place.
        context.runOnClient(client -> grind.reset());
        return end;
    }

    private String atTheEdge() {
        // North is tried first, so that is the side to lean out of.
        onServer(player -> { player.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.1); player.addItem(new ItemStack(Items.OAK_PLANKS, 5)); player.addItem(new ItemStack(Items.STICK, 2)); player.addItem(new ItemStack(Items.CRAFTING_TABLE)); });
        context.waitFor(client -> client.player.getZ() - base.getZ() < 0.2, 60);
        int[] ticks = new int[1];
        run("wooden_pickaxe", 1);
        String end = finish(400, () -> { ticks[0]++; return true; });
        return end != null ? end : ticks[0] > 60 ? "took " + ticks[0] + " ticks over it" : null;
    }

    /** What a late correction from a slow server leaves behind. Nothing can be moved until it is gone. */
    private String strandedCursor() {
        onServer(player -> {
            player.inventoryMenu.setCarried(new ItemStack(Items.OAK_LOG, 2));
            player.inventoryMenu.broadcastFullState();
        });
        context.waitFor(client -> !client.player.inventoryMenu.getCarried().isEmpty(), 60);
        run("stick", 4);
        String end = finish(400, () -> true);
        return end != null ? end : count(Items.STICK) >= 4 ? null : "said it was done with " + count(Items.STICK) + " sticks";
    }

    private String farTable() {
        onServer(player -> {
            player.level().setBlockAndUpdate(base.offset(-40, 0, 0), Blocks.CRAFTING_TABLE.defaultBlockState());
            player.addItem(new ItemStack(Items.OAK_LOG, 2));
            player.addItem(new ItemStack(Items.OAK_PLANKS, 1));
            player.addItem(new ItemStack(Items.COBBLESTONE, 8));
        });
        context.waitFor(client -> client.level.getBlockState(base.offset(-40, 0, 0)).is(Blocks.CRAFTING_TABLE), 60);
        double[] furthest = new double[1];
        run("furnace", 1);
        // As after having worked at it.
        context.runOnClient(client -> grind.stations.stationPosition(GrindExecutor.Station.TABLE, base.offset(-40, 0, 0)));
        String end = finish(1200, () -> {
            furthest[0] = Math.max(furthest[0], Math.sqrt(net.minecraft.client.Minecraft.getInstance().player.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(base))));
            return true;
        });
        onServer(player -> player.level().setBlockAndUpdate(base.offset(-40, 0, 0), Blocks.AIR.defaultBlockState()));
        return end != null ? end : furthest[0] > 12 ? "walked " + Math.round(furthest[0]) + " blocks for it" : null;
    }

    /** Hurt and at the bottom of a tank of water: standing still to heal there is how one drowns. */
    private String drowning() {
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, 0, -3), base.offset(3, 7, 3))) {
                boolean wall = Math.abs(pos.getX() - base.getX()) == 3 || Math.abs(pos.getZ() - base.getZ()) == 3;
                player.level().setBlock(pos, (wall ? Blocks.STONE : Blocks.WATER).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            player.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
            player.setAirSupply(200);
            player.setHealth(6);
            player.addItem(new ItemStack(Items.COOKED_BEEF, 8));
            player.addItem(new ItemStack(Items.OAK_PLANKS, 2));
        });
        context.waitFor(client -> client.player.getHealth() <= 6 && client.player.isUnderWater(), 60);
        run("stick", 4);
        String end = finish(2400, () -> true);
        float health = context.computeOnClient(client -> client.player.getHealth());
        return end != null ? end : health < GrindGuard.HEALED ? "went back to work with " + health + " health" : null;
    }

    /** Every hotbar slot taken and one slot free: what is made has to be fetched out of the pack to be used. */
    /** A table was put down for the pickaxe, and the stone was found eighteen blocks on. With wood in the pack nobody goes back for the table, least of all with a new one in hand. */
    private String secondTable() { return nextGoal(18, 4, 1); }

    /** Five blocks away, or without the wood for another, the old one will do. */
    private String tableCloseBy() {
        String near = nextGoal(5, 4, 0);
        reset();
        String poor = nextGoal(18, 1, 0);
        reset();
        // One far back that it remembers, and somebody else's two steps away.
        onServer(player -> player.level().setBlockAndUpdate(base.offset(3, 0, 0), Blocks.CRAFTING_TABLE.defaultBlockState()));
        String other = nextGoal(18, 4, 1);
        if (other != null) return "with another beside it: " + other;
        return near != null ? "five blocks away: " + near : poor != null ? "without wood: " + poor : null;
    }

    /** The second goal of a campaign, with the table of the first so many blocks away. It should end with so many new ones put down, and never with one made and carried about. */
    private String nextGoal(int away, int logs, int made) {
        BlockPos old = base.offset(-away, 0, 0);
        onServer(player -> {
            player.level().setBlockAndUpdate(old, Blocks.CRAFTING_TABLE.defaultBlockState());
            player.addItem(new ItemStack(Items.OAK_LOG, logs));
            player.addItem(new ItemStack(Items.COBBLESTONE, 8));
        });
        context.waitFor(client -> client.level.getBlockState(old).is(Blocks.CRAFTING_TABLE), 60);
        TaskRunner runner = new TaskRunner();
        context.runOnClient(client -> {
            grind.autoTravel(true);
            grind.stations.stationPosition(GrindExecutor.Station.TABLE, old);
            runner.start(List.of(new SurvivalTasks.ItemGoalTask(grind, "stone_pickaxe", 1, false)));
        });
        double furthest = 0;
        for (int tick = 0; tick < 1200 && runner.running(); tick++) {
            context.runOnClient(client -> runner.tick());
            context.waitTick();
            furthest = Math.max(furthest, context.computeOnClient(client -> Math.sqrt(client.player.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(base)))));
        }
        int carried = count(Items.CRAFTING_TABLE), picks = count(Items.STONE_PICKAXE);
        int put = world.getServer().computeOnServer(server -> {
            int tables = 0;
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-24, -2, -8), base.offset(8, 3, 8))) if (!pos.equals(old) && level().getBlockState(pos).is(Blocks.CRAFTING_TABLE)) tables++;
            return tables;
        });
        String happened = put + " new tables put down, " + carried + " carried about, " + Math.round(furthest) + " blocks walked, " + picks + " pickaxes, " + runner.state() + " " + runner.blockedReason() + " / " + runner.failure();
        LOGGER.info("    the old table {} away with {} logs: {}", away, logs, happened);
        onServer(player -> { for (BlockPos pos : BlockPos.betweenClosed(base.offset(-24, -2, -8), base.offset(8, 3, 8))) if (level().getBlockState(pos).is(Blocks.CRAFTING_TABLE)) level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()); });
        return picks == 1 && put == made && carried == 0 && (made == 0 || furthest < 8) ? null : happened;
    }

    /** Stone wherever it looks, and six pieces to get. What lies about counts, or it goes on for as long as there is a block in reach. */
    private String digsEnough() {
        StringBuilder all = new StringBuilder();
        int most = 0;
        for (int time = 0; time < 4; time++) {
            reset();
            onServer(player -> { for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, -3, -3), base.offset(3, -1, 3))) put(pos, Blocks.STONE); });
            give(new ItemStack(Items.STONE_PICKAXE));
            int[] ticks = new int[1];
            run("cobblestone", 6);
            String end = finish(1200, () -> { ticks[0]++; return true; });
            if (end != null) return end;
            int dug = context.computeOnClient(client -> ClientServices.require(Harvester.class).dug());
            most = Math.max(most, dug);
            all.append(' ').append(dug).append(" in ").append(ticks[0]).append(" ticks,");
        }
        LOGGER.info("    for six pieces it dug{}", all);
        return most <= 9 ? null : "for six pieces it dug" + all;
    }

    private String fullPack() {
        onServer(player -> {
            var inventory = player.getInventory();
            for (int slot = 0; slot < 36; slot++) inventory.setItem(slot, new ItemStack(slot % 2 == 0 ? Items.COBBLESTONE : Items.DIRT, 64));
            inventory.setItem(20, new ItemStack(Items.OAK_LOG, 6));
            inventory.setItem(21, ItemStack.EMPTY);
            inventory.setItem(22, ItemStack.EMPTY);
            inventory.setItem(23, ItemStack.EMPTY);
            player.inventoryMenu.broadcastChanges();
        });
        run("stone_pickaxe", 1);
        String end = finish(1500, () -> true);
        return end != null ? end : count(Items.STONE_PICKAXE) == 1 ? null : "said it was done without a pickaxe";
    }

    /** Thirty-five stacks of what has nothing to do with it. */
    private void crammed(ItemStack last) {
        var things = List.of(Items.STONE_BRICKS, Items.GLASS, Items.QUARTZ_BLOCK, Items.BOOKSHELF, Items.GOLD_BLOCK);
        onServer(player -> {
            var inventory = player.getInventory();
            inventory.setItem(0, new ItemStack(Items.STONE_PICKAXE));
            for (int slot = 1; slot < 36; slot++) inventory.setItem(slot, new ItemStack(things.get(slot % things.size()), 64));
            if (!last.isEmpty()) inventory.setItem(35, last);
            player.inventoryMenu.broadcastChanges();
        });
        context.waitTicks(3);
    }

    private String noRoom() {
        stone(6);
        crammed(ItemStack.EMPTY);
        run("cobblestone", 6);
        for (int tick = 0; tick < 1200 && context.computeOnClient(client -> grind.running()); tick++) context.waitTick();
        String reason = context.computeOnClient(client -> grind.blockedReason());
        int dug = missingStone();
        if (reason == null || !reason.contains("full")) return "dug " + dug + " blocks and said " + reason;
        if (dug > 0) return "dug " + dug + " blocks before it noticed";
        // Longer than it goes on trying anything else for.
        context.waitTicks(1200);
        if (context.computeOnClient(client -> grind.running()) || missingStone() > 0) return "went back to work with the pack still full";
        onServer(player -> { player.getInventory().setItem(20, ItemStack.EMPTY); player.inventoryMenu.broadcastChanges(); });
        String end = finish(1600, () -> true);
        int kept = world.getServer().computeOnServer(server -> { int n = 0; for (int slot = 0; slot < 36; slot++) if (serverPlayer().getInventory().getItem(slot).getCount() == 64) n++; return n; });
        return end != null ? end : kept != 34 ? "has only " + kept + " of the player's 34 stacks left" : null;
    }

    /** Of the bank that {@link #stone} puts up. */
    private int missingStone() {
        return world.getServer().computeOnServer(server -> {
            int gone = 0;
            for (int x = 0; x < 6; x++) for (int y = 0; y < 2; y++) for (int z = 3; z < 6; z++) if (!level().getBlockState(base.offset(x, y, z)).is(Blocks.STONE)) gone++;
            return gone;
        });
    }

    private String roomOnAStack() {
        stone(6);
        crammed(new ItemStack(Items.COBBLESTONE, 58));
        run("cobblestone", 62);
        String end = finish(1600, () -> true);
        return end != null ? end : count(Items.COBBLESTONE) >= 62 ? null : "said it was done with " + count(Items.COBBLESTONE);
    }

    /** Room for oak and none for birch, and birch is all that grows here. With an axe: by hand the trees alone take 970 to 1,200 ticks, which is all the time there is. */
    private String otherWood() {
        onServer(player -> { for (int x = 0; x < 3; x++) tree(base.offset(2 * x, 0, 4), Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES, 6); });
        crammed(new ItemStack(Items.OAK_LOG, 32));
        onServer(player -> { player.getInventory().setItem(1, new ItemStack(Items.STONE_AXE)); player.inventoryMenu.broadcastChanges(); });
        context.waitTicks(3);
        run("log", 48);
        for (int tick = 0; tick < 1200 && context.computeOnClient(client -> grind.running()); tick++) context.waitTick();
        String reason = context.computeOnClient(client -> grind.blockedReason());
        if (reason == null || !reason.contains("full")) return "went on for 1200 ticks and said " + reason;
        onServer(player -> { player.getInventory().setItem(20, ItemStack.EMPTY); player.inventoryMenu.broadcastChanges(); });
        String end = finish(2400, () -> true);
        return end != null ? end : count(Items.OAK_LOG) == 32 && count(Items.BIRCH_LOG) >= 16 ? null : "has " + count(Items.OAK_LOG) + " oak and " + count(Items.BIRCH_LOG) + " birch";
    }

    private String furnaceInUse() {
        onServer(player -> put(base.offset(-3, 0, 0), Blocks.FURNACE));
        return smeltsBeside();
    }

    private String onlyFurnaceInUse() { return smeltsBeside(); }

    /** Too far off to be planned with, and in reach once the player stands at the table to make one of their own. */
    private String furnaceOnTheWay() {
        onServer(player -> put(base.offset(5, 0, 0), Blocks.CRAFTING_TABLE));
        return smeltsBeside(base.offset(7, 0, 0), new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.RAW_IRON, 16), new ItemStack(Items.COAL, 8), new ItemStack(Items.COBBLESTONE, 8));
    }

    private String smeltsBeside() {
        return smeltsBeside(base.offset(2, 0, 0), new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.RAW_IRON, 16), new ItemStack(Items.COAL, 8), new ItemStack(Items.COBBLESTONE, 32), new ItemStack(Items.CRAFTING_TABLE));
    }

    /** With the player's dinner still in the nearest furnace. It has to be there afterwards. */
    private String smeltsBeside(BlockPos theirs, ItemStack... carried) {
        give(carried);
        onServer(player -> {
            put(theirs, Blocks.FURNACE);
            ((net.minecraft.world.level.block.entity.FurnaceBlockEntity) level().getBlockEntity(theirs)).setItem(2, new ItemStack(Items.COOKED_BEEF, 5));
        });
        context.waitFor(client -> client.level.getBlockState(theirs).is(Blocks.FURNACE), 60);
        run("iron_ingot", 1);
        String end = finish(3000, () -> true);
        ItemStack left = world.getServer().computeOnServer(server -> ((net.minecraft.world.level.block.entity.FurnaceBlockEntity) level().getBlockEntity(theirs)).getItem(2).copy());
        return end != null ? end : !left.is(Items.COOKED_BEEF) || left.getCount() != 5 ? "left " + left + " in the player's furnace" : null;
    }

    private String clears() {
        BlockPos plot = base.offset(3, 0, 3);
        give(new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.IRON_AXE));
        onServer(player -> {
            for (int x = -1; x <= 5; x++) for (int z = -1; z <= 5; z++) for (int y = 0; y <= (x + z) / 4; y++) put(plot.offset(x, y, z), Blocks.DIRT);
            tree(plot.offset(1, 0, 1), Blocks.OAK_LOG, Blocks.OAK_LEAVES, 5);
            put(plot.offset(4, 0, 0), Blocks.OAK_PLANKS);
            for (int z = 2; z <= 4; z++) for (int y = 0; y < 4; y++) put(plot.offset(5, y, z), Blocks.COBBLESTONE);
        });
        context.waitTicks(10);
        var volume = SurvivalBlueprint.clearance(false);
        TaskRunner runner = new TaskRunner();
        context.runOnClient(client -> { grind.autoTravel(true); runner.start(List.of(new SurvivalTasks.LevelTask(grind, plot, volume))); });
        for (int tick = 0; tick < 2400 && runner.running(); tick++) { context.runOnClient(client -> runner.tick()); context.waitTick(); }
        String reason = runner.blockedReason();
        return world.getServer().computeOnServer(server -> {
            int left = 0;
            for (var cell : volume) {
                BlockPos pos = plot.offset(cell.x(), cell.y(), cell.z());
                if (!level().getBlockState(pos).canBeReplaced() && !level().getBlockState(pos).is(Blocks.OAK_PLANKS) && !level().getBlockState(pos).is(Blocks.COBBLESTONE)) left++;
            }
            for (int z = 2; z <= 4; z++) for (int y = 0; y < 4; y++) if (!level().getBlockState(plot.offset(5, y, z)).is(Blocks.COBBLESTONE)) return "cut a hole into somebody's wall";
            if (!level().getBlockState(plot.offset(4, 0, 0)).is(Blocks.OAK_PLANKS)) return "dug up a block somebody had placed";
            return left == 0 ? null : left + " blocks still in the way, " + runner.state() + " " + reason;
        });
    }

    /** Grass can be built over, so nobody clears it away, but it stands between the eye and whatever a block could be put against. */
    private String buildsInGrass() {
        BlockPos plot = base.offset(3, 0, 3);
        give(new ItemStack(Items.COBBLESTONE, 32));
        onServer(player -> { for (int x = -4; x <= 8; x++) for (int z = -4; z <= 8; z++) put(plot.offset(x, 0, z), (x + z & 1) == 0 ? Blocks.SHORT_GRASS : Blocks.FERN); });
        context.waitTicks(5);
        var floor = SurvivalBlueprint.house(false).stream().filter(block -> block.y() == 0).toList();
        TaskRunner runner = new TaskRunner();
        context.runOnClient(client -> { grind.autoTravel(true); runner.start(List.of(new SurvivalTasks.BuildTask(grind, plot, floor, "floor"))); });
        for (int tick = 0; tick < 2400 && runner.running(); tick++) { context.runOnClient(client -> runner.tick()); context.waitTick(); }
        long laid = world.getServer().computeOnServer(server -> floor.stream().filter(block -> level().getBlockState(plot.offset(block.x(), block.y(), block.z())).is(Blocks.COBBLESTONE)).count());
        return laid == floor.size() ? null : laid + " of " + floor.size() + " blocks, " + runner.state() + " " + runner.blockedReason();
    }

    /**
     * The trunk goes up through the frame, thick with leaves. Taken away one block at a time, what is left hides the one that is next, and it used to give that up at the top.
     *
     * @param trunk  which block of the frame it stands on, from the west
     * @param lowest how far up its leaves begin
     */
    private String portalInATree(int trunk, int lowest) {
        BlockPos plot = base.offset(4, 0, 4);
        context.runOnClient(client -> grind.reset());
        give(new ItemStack(Items.OBSIDIAN, 14), new ItemStack(Items.FLINT_AND_STEEL), new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.COBBLESTONE, 32));
        onServer(player -> {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 1; y <= 9; y++) if (y >= lowest && Math.abs(x) + Math.abs(z) <= 3) put(plot.offset(trunk + x, y, z), Blocks.SPRUCE_LEAVES);
            for (int y = 0; y <= 8; y++) put(plot.offset(trunk, y, 0), Blocks.SPRUCE_LOG);
        });
        context.waitTicks(10);
        TaskRunner runner = new TaskRunner();
        context.runOnClient(client -> { grind.autoTravel(true); runner.start(List.of(new SurvivalTasks.PortalTask(grind, plot))); });
        for (int tick = 0; tick < 3000 && runner.running(); tick++) { context.runOnClient(client -> runner.tick()); context.waitTick(); }
        boolean lit = world.getServer().computeOnServer(server -> level().getBlockState(plot.offset(1, 1, 0)).is(Blocks.NETHER_PORTAL));
        // What it has built it never takes down again, and the next scene is played in the same place.
        context.runOnClient(client -> grind.reset());
        // Out again before anybody walks into it.
        onServer(player -> { for (int x = 0; x <= 3; x++) for (int y = 0; y <= 4; y++) put(plot.offset(x, y, 0), Blocks.AIR); });
        context.waitTicks(5);
        return lit ? null : "no portal, " + runner.state() + " " + runner.blockedReason();
    }

    /** In the next cell, as near to the middle of it as a journey there ends, and still with a shoulder in the one where the block goes. */
    private String inItsOwnWay() {
        BlockPos cell = base.offset(5, 0, 0);
        context.runOnClient(client -> grind.reset());
        give(new ItemStack(Items.OAK_PLANKS, 8));
        onServer(player -> player.teleportTo(cell.getX() + 1.27, cell.getY(), cell.getZ() + 0.5));
        context.waitTicks(5);
        TaskRunner runner = new TaskRunner();
        context.runOnClient(client -> { grind.autoTravel(true); runner.start(List.of(new SurvivalTasks.PlaceTask(grind, cell, "planks"))); });
        for (int tick = 0; tick < 400 && runner.running(); tick++) { context.runOnClient(client -> runner.tick()); context.waitTick(); }
        return world.getServer().computeOnServer(server -> level().getBlockState(cell).is(Blocks.OAK_PLANKS)) ? null : runner.state() + " " + runner.blockedReason();
    }

    /** It gets up somewhere on cobblestone, and then one of those blocks is where the building goes. Somebody else's stays where it is: see {@link #clears}. */
    private String ownSteps() {
        BlockPos up = base.offset(5, 3, 0);
        give(new ItemStack(Items.COBBLESTONE, 16), new ItemStack(Items.OAK_PLANKS, 8), new ItemStack(Items.STONE_PICKAXE));
        context.waitTicks(5);
        var navigator = context.computeOnClient(client -> ClientServices.require(me.mrhakan.agalarhack.services.nav.Navigator.class));
        context.runOnClient(client -> navigator.go(GrindExecutor.OWNER, me.mrhakan.agalarhack.services.nav.Goal.at(up.getX(), up.getY(), up.getZ())));
        for (int tick = 0; tick < 400 && context.computeOnClient(client -> navigator.active()); tick++) context.waitTick();
        BlockPos step = world.getServer().computeOnServer(server -> {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-2, 1, -4), base.offset(9, 2, 4))) if (level().getBlockState(pos).is(Blocks.COBBLESTONE)) return pos.immutable();
            return null;
        });
        if (step == null) return "did not climb on anything, which proves nothing";
        TaskRunner runner = new TaskRunner();
        context.runOnClient(client -> { grind.autoTravel(true); runner.start(List.of(new SurvivalTasks.PlaceTask(grind, step, "planks"))); });
        for (int tick = 0; tick < 900 && runner.running(); tick++) { context.runOnClient(client -> runner.tick()); context.waitTick(); }
        return world.getServer().computeOnServer(server -> level().getBlockState(step).is(Blocks.OAK_PLANKS)) ? null : "left " + step.subtract(base).toShortString() + " as it was, " + runner.state() + " " + runner.blockedReason();
    }

    /** Stone standing about on all sides, so that nothing on the ground is level, and one large flat roof over the player. */
    private String underARoof() {
        onServer(player -> {
            rubble();
            for (int x = -4; x <= 12; x++) for (int z = -4; z <= 12; z++) put(base.offset(x, 2, z), Blocks.OAK_PLANKS);
        });
        return plot(where -> where.getY() > base.getY() + 1 && within(where, -4, 12) ? "chose the top of the roof" : null);
    }

    /** Level, clear, and somebody's. */
    private String pavedYard() { return yard(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS); }

    /** Cobblestone is made by water and lava as well, but not in the middle of a meadow. */
    private String cobbledYard() { return yard(Blocks.COBBLESTONE, Blocks.DIRT_PATH); }

    private String yard(Block one, Block other) {
        onServer(player -> {
            rubble();
            for (int x = -4; x <= 12; x++) for (int z = -4; z <= 12; z++) {
                put(base.offset(x, -1, z), z % 5 == 0 ? other : one);
                for (int y = 0; y <= 1; y++) put(base.offset(x, y, z), Blocks.AIR);
            }
        });
        return plot(where -> {
            for (var column : SurvivalBlueprint.footprint(SurvivalProgression.Tier.IRON)) if (within(where.offset(column.x(), 0, column.z()), -4, 12)) return "chose the paved yard";
            return null;
        });
    }

    private boolean within(BlockPos pos, int from, int to) {
        return pos.getX() - base.getX() >= from && pos.getX() - base.getX() <= to && pos.getZ() - base.getZ() >= from && pos.getZ() - base.getZ() <= to;
    }

    private void rubble() {
        for (int x = -10; x <= 16; x++) for (int z = -10; z <= 16; z++) for (int y = 0; y <= 1; y++)
            if ((Math.abs(x) > 1 || Math.abs(z) > 1) && (y == 0 ? Math.floorMod(x + 2 * z, 3) != 0 : Math.floorMod(x + 2 * z, 3) == 1)) put(base.offset(x, y, z), Blocks.STONE);
    }

    private String plot(java.util.function.Function<BlockPos, String> wrong) {
        context.waitTicks(10);
        String[] chosen = context.computeOnClient(client -> {
            grind.reset();
            grind.startSurvival(SurvivalProgression.Tier.IRON);
            String[] said = { grind.baseCoordinates(), String.valueOf(grind.blockedReason()) };
            return said;
        });
        try {
            LOGGER.info("    the player at {}, the plot at {}, {}", base.toShortString(), chosen[0], chosen[1]);
            // Nowhere to build is an answer too, but it is one for the player to give.
            if (chosen[1].startsWith("No clear")) {
                context.waitTicks(400);
                return context.computeOnClient(client -> grind.running()) ? "found no plot, and began to build here all the same" : null;
            }
            String[] at = chosen[0].split(" ");
            return wrong.apply(new BlockPos(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2])));
        } finally {
            context.runOnClient(client -> grind.reset());
        }
    }

    /** The planks of its own house are no reason to look for another plot when it is started once more. */
    private String keepsItsPlot() {
        String first = context.computeOnClient(client -> { grind.reset(); grind.startSurvival(SurvivalProgression.Tier.IRON); return grind.baseCoordinates(); });
        String[] at = first.split(" ");
        BlockPos plot = new BlockPos(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2]));
        context.runOnClient(client -> grind.stop());
        onServer(player -> { for (var block : SurvivalBlueprint.house(false)) if (block.item().equals("planks") || block.item().equals("cobblestone"))
            put(plot.offset(block.x(), block.y(), block.z()), block.item().equals("planks") ? Blocks.OAK_PLANKS : Blocks.COBBLESTONE); });
        context.waitTicks(5);
        String second = context.computeOnClient(client -> { grind.startSurvival(SurvivalProgression.Tier.IRON); String now = grind.baseCoordinates() + (grind.running() ? "" : ", paused: " + grind.blockedReason()); grind.reset(); return now; });
        return second.equals(first) ? null : "built at " + first + " and then went to " + second;
    }

    /** With the gear on and the house up, all that is left of a campaign is to put away what is over. Begun once more there is not even that. */
    private String standingHouse() {
        String corner = context.computeOnClient(client -> { grind.reset(); grind.startSurvival(SurvivalProgression.Tier.IRON); String at = grind.baseCoordinates(); grind.stop(); return at; });
        String[] at = corner.split(" ");
        BlockPos plot = new BlockPos(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2]));
        Map<String, Block> blocks = Map.of("cobblestone", Blocks.COBBLESTONE, "planks", Blocks.OAK_PLANKS, "torch", Blocks.TORCH, "chest", Blocks.CHEST, "crafting_table", Blocks.CRAFTING_TABLE, "furnace", Blocks.FURNACE, "oak_door", Blocks.OAK_DOOR);
        onServer(player -> {
            for (var block : SurvivalBlueprint.house(false)) {
                BlockPos pos = plot.offset(block.x(), block.y(), block.z());
                put(pos, blocks.get(block.item()));
                if (block.item().equals("oak_door")) level().setBlock(pos.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        });
        give(new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.IRON_SWORD), new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE),
                new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.SHIELD), new ItemStack(Items.BUCKET), new ItemStack(Items.TORCH, 32), new ItemStack(Items.BREAD, 8), new ItemStack(Items.WHEAT_SEEDS, 20));
        context.waitTicks(5);
        try {
            for (int time = 1; time <= 2; time++) {
                context.runOnClient(client -> grind.startSurvival(SurvivalProgression.Tier.IRON));
                String[] gathered = new String[1];
                String end = finish(time == 1 ? 900 : 20, () -> { if (String.valueOf(grind.currentTask()).contains("gather")) gathered[0] = grind.currentTask(); return true; });
                if (gathered[0] != null) return "went to " + gathered[0];
                if (end != null) return "the " + (time == 1 ? "first" : "second") + " time: " + end;
            }
            return null;
        } finally {
            context.runOnClient(client -> grind.reset());
        }
    }

    /** A log house right beside the player, one post of it without a wall on either side, and the tree in its garden with its leaves on the roof. */
    private String logsFromTheTree() {
        BlockPos house = base.offset(2, 0, -3), garden = base.offset(8, 0, 6);
        Map<BlockPos, Block> before = new LinkedHashMap<>();
        for (int x = 0; x <= 5; x++) for (int y = 0; y <= 4; y++) for (int z = 0; z <= 4; z++) {
            boolean corner = (x == 0 || x == 5) && (z == 0 || z == 4), wall = x == 0 || x == 5 || z == 0 || z == 4;
            Block block = corner && y < 4 || y == 3 && (z == 0 || z == 4) ? Blocks.OAK_LOG : y == 4 || wall && x != 0 ? Blocks.OAK_PLANKS : null;
            if (block != null) before.put(house.offset(x, y, z), block);
        }
        onServer(player -> {
            before.forEach(this::put);
            tree(garden, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 6);
            // Its leaves reach as far as the post at the corner.
            for (int x = 6; x <= 7; x++) for (int z = 2; z <= 6; z++) for (int y = 3; y <= 5; y++) if (level().getBlockState(base.offset(x, y, z)).isAir()) put(base.offset(x, y, z), Blocks.OAK_LEAVES);
        });
        give(new ItemStack(Items.STONE_AXE));
        context.waitTicks(5);
        run("log", 5);
        String end = finish(1500, () -> true);
        int gone = world.getServer().computeOnServer(server -> (int) before.entrySet().stream().filter(block -> !level().getBlockState(block.getKey()).is(block.getValue())).count());
        return gone > 0 ? "took " + gone + " blocks out of the house" : end;
    }

    /** As the game grows them. */
    private void tree(BlockPos at, Block log, Block leaves, int tall) {
        for (int up = tall - 3; up <= tall; up++) {
            int wide = up < tall - 1 ? 2 : 1;
            for (int x = -wide; x <= wide; x++) for (int z = -wide; z <= wide; z++)
                if (Math.abs(x) + Math.abs(z) < 2 * wide && level().getBlockState(at.offset(x, up, z)).isAir()) put(at.offset(x, up, z), leaves);
        }
        for (int up = 0; up < tall; up++) put(at.above(up), log);
    }

    /** Where to put it had been settled, and then something came along. By the time that is dealt with, the player is somewhere else. */
    private String tableAfterAFight() {
        give(new ItemStack(Items.OAK_PLANKS, 5), new ItemStack(Items.STICK, 2), new ItemStack(Items.CRAFTING_TABLE));
        run("wooden_pickaxe", 1);
        boolean settled = false;
        for (int tick = 0; tick < 200 && !settled; tick++) {
            settled = context.computeOnClient(client -> {
                try {
                    var runner = GrindExecutor.class.getDeclaredField("runner");
                    var plan = TaskRunner.class.getDeclaredField("plan");
                    var place = GrindPlaceStationTask.class.getDeclaredField("pendingPlace");
                    for (var field : new java.lang.reflect.Field[] { runner, plan, place }) field.setAccessible(true);
                    var at = (TaskRunner) runner.get(grind);
                    return at.completed() < at.total() && ((List<?>) plan.get(at)).get(at.completed()) instanceof GrindPlaceStationTask task && place.get(task) != null;
                } catch (ReflectiveOperationException gone) { throw new AssertionError(gone); }
            });
            if (!settled) context.waitTick();
        }
        if (!settled) return "never got as far as choosing a place, which proves nothing";
        onServer(player -> player.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 9.5));
        return finish(400, () -> true);
    }

    private String takesOre() {
        stone(8);
        onServer(player -> { for (int x = 1; x <= 6; x += 2) put(base.offset(x, 1, 3), Blocks.COAL_ORE); });
        give(new ItemStack(Items.STONE_PICKAXE));
        context.waitTicks(5);
        Harvester harvester = context.computeOnClient(client -> ClientServices.require(Harvester.class));
        context.runOnClient(client -> {
            harvester.start("test", state -> state.is(Blocks.STONE), stack -> stack.is(Items.COBBLESTONE), 12);
            harvester.alsoTake(state -> state.is(Blocks.COAL_ORE), stack -> stack.is(Items.COAL));
        });
        StringBuilder trail = new StringBuilder();
        for (int tick = 0; tick < 1500 && context.computeOnClient(client -> harvester.active()); tick++) {
            context.waitTick();
            if (tick % 100 != 99) continue;
            String now = context.computeOnClient(client -> client.player.blockPosition().subtract(base).toShortString() + " " + harvester.describe());
            trail.append("\n      ").append(tick).append(": ").append(now);
        }
        context.runOnClient(client -> harvester.stop());
        int coal = count(Items.COAL), stone = count(Items.COBBLESTONE);
        return coal > 0 && stone >= 9 ? null : coal + " coal and " + stone + " cobblestone" + trail;
    }

    /** On a pillar somebody built, as in a bastion: nothing beside one's feet to put a table on, and nothing to dig a niche into. */
    private String noRoomForATable() {
        String template = "netherite_upgrade_smithing_template";
        onServer(player -> {
            for (int y = 0; y < 3; y++) put(base.offset(4, y, 4), Blocks.POLISHED_BLACKSTONE_BRICKS);
            player.teleportTo(base.getX() + 4.5, base.getY() + 3, base.getZ() + 4.5);
        });
        give(new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), new ItemStack(Items.DIAMOND, 7), new ItemStack(Items.NETHERRACK), new ItemStack(Items.CRAFTING_TABLE));
        TaskRunner runner = new TaskRunner();
        context.runOnClient(client -> { grind.autoTravel(true); runner.start(List.of(new SurvivalTasks.TemplateTask(grind, 2))); });
        for (int tick = 0; tick < 1200 && runner.running(); tick++) { context.runOnClient(client -> runner.tick()); context.waitTick(); }
        int copies = context.computeOnClient(client -> grind.items.count(template));
        return copies == 2 ? null : copies + " templates, " + runner.state() + " " + runner.blockedReason() + " / " + runner.failure();
    }

    /** As when a creeper takes both along. The new furnace needs a new table first, and that one's screen closed again. */
    private String stationsGone() {
        BlockPos table = base.offset(-2, 0, 0), furnace = base.offset(-2, 0, 1);
        stone(6);
        onServer(player -> { put(table, Blocks.CRAFTING_TABLE); put(furnace, Blocks.FURNACE); });
        // Enough for twice the batch of eight, because what is in the furnace goes with it.
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.RAW_IRON, 16), new ItemStack(Items.COAL, 4), new ItemStack(Items.OAK_PLANKS, 8));
        run("iron_ingot", 8);
        for (int tick = 0; tick < 600 && count(Items.IRON_INGOT) < 1; tick++) context.waitTick();
        int before = count(Items.IRON_INGOT);
        if (before < 1 || before > 7) return "had " + before + " of 8 ingots when the furnace was to go, which proves nothing";
        onServer(player -> {
            put(table, Blocks.AIR);
            put(furnace, Blocks.AIR);
            for (Entity lying : level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(8))) lying.discard();
        });
        String end = finish(3000, () -> true);
        return end != null ? end : count(Items.IRON_INGOT) >= 8 ? null : "said it was done with " + count(Items.IRON_INGOT) + " ingots";
    }

    private String triesAgain() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE));
        run("cobblestone", 6);
        for (int tick = 0; tick < 400 && count(Items.COBBLESTONE) < 1; tick++) context.waitTick();
        context.runOnClient(client -> client.gui.setScreen(new InventoryScreen(client.player)));
        context.waitTicks(30);
        context.runOnClient(client -> client.player.closeContainer());
        return finish(1500, () -> true);
    }

    /** That the campaign waits for the player to say where is nothing to do with a run that is started after it. */
    private String afterNoPlot() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE));
        java.util.function.Function<Boolean, Boolean> noPlot = set -> context.computeOnClient(client -> {
            try {
                var field = GrindExecutor.class.getDeclaredField("provisionalBase");
                field.setAccessible(true);
                if (set != null) field.setBoolean(grind, set);
                return field.getBoolean(grind);
            } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
        });
        noPlot.apply(true);
        run("cobblestone", 6);
        context.waitTicks(5);
        context.runOnClient(client -> grind.pause("a pause of its own"));
        String end = finish(1500, () -> true);
        boolean still = noPlot.apply(null);
        noPlot.apply(false);
        return end != null ? end : still ? null : "took the going on of a run for a yes to building in the bad place";
    }

    private String behindTheChat() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE));
        run("cobblestone", 6);
        open(client -> new ChatScreen("", false));
        String end = finish(1500, () -> true);
        return end != null ? end : stillOpen(ChatScreen.class);
    }

    /** A stone pickaxe out of what is in the pack takes the pack's own grid, a table put down, and that table's screen. */
    private String behindTheMenu() {
        give(new ItemStack(Items.OAK_LOG, 4), new ItemStack(Items.COBBLESTONE, 3));
        open(client -> me.mrhakan.agalarhack.ui.MenuTools.menu());
        Class<?> menu = context.computeOnClient(client -> client.gui.screen().getClass());
        run("stone_pickaxe", 1);
        String[] other = new String[1];
        String end = finish(2400, () -> {
            var screen = net.minecraft.client.Minecraft.getInstance().gui.screen();
            if (screen == null || screen.getClass() != menu) other[0] = String.valueOf(screen);
            return true;
        });
        return end != null ? end : other[0] != null ? "had this in front of the player instead of the menu: " + other[0]
                : count(Items.STONE_PICKAXE) < 1 ? "said it was done without a pickaxe" : stillOpen(menu);
    }

    private String dangerBehindTheMenu() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.IRON_SWORD), new ItemStack(Items.COOKED_BEEF, 8));
        onServer(player -> { player.getFoodData().setFoodLevel(10); player.getFoodData().setSaturation(0); });
        // Food is a matter for a campaign, or for somebody who is hurt.
        onServer(player -> player.setHealth(6));
        context.waitFor(client -> client.player.getHealth() <= 6, 60);
        open(client -> me.mrhakan.agalarhack.ui.MenuTools.menu());
        Class<?> menu = context.computeOnClient(client -> client.gui.screen().getClass());
        run("cobblestone", 6);
        for (int tick = 0; tick < 600 && count(Items.COOKED_BEEF) == 8; tick++) context.waitTick();
        if (count(Items.COOKED_BEEF) == 8) return "never ate, " + context.computeOnClient(client -> grind.currentTask());
        onServer(player -> {
            player.setHealth(20);
            Mob husk = EntityTypes.HUSK.spawn(player.level(), base.offset(0, 0, -6), EntitySpawnReason.COMMAND);
            husk.setPersistenceRequired();
            husk.setTarget(player);
        });
        String end = finish(2000, () -> true);
        int left = alive(EntityTypes.HUSK);
        return end != null ? end : left > 0 ? "finished with the husk still alive" : stillOpen(menu);
    }

    /** Minecraft opens its pause menu half a second after another window has come to the front, and a world of one's own stands still then. */
    private String anotherWindow() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE));
        boolean before = context.computeOnClient(client -> client.options.pauseOnLostFocus);
        try {
            run("cobblestone", 6);
            context.runOnClient(client -> { client.options.pauseOnLostFocus = true; look(client, false); });
            String end = finish(1500, () -> true);
            if (end != null) return end + ", behind " + context.computeOnClient(client -> String.valueOf(client.gui.screen()));
            // And when there is nothing left to do, the game does what it always does.
            for (int tick = 0; tick < 100 && context.computeOnClient(client -> client.gui.screen() == null); tick++) context.waitTick();
            return context.computeOnClient(client -> client.gui.screen() instanceof PauseScreen) ? null : "the game never paused afterwards, which proves nothing";
        } finally {
            context.runOnClient(client -> { client.options.pauseOnLostFocus = before; look(client, true); client.gui.setScreen(null); });
        }
    }

    private static void look(net.minecraft.client.Minecraft client, boolean at) {
        try {
            var focused = com.mojang.blaze3d.platform.Window.class.getDeclaredField("focused");
            focused.setAccessible(true);
            focused.setBoolean(client.getWindow(), at);
        } catch (ReflectiveOperationException gone) { throw new AssertionError(gone); }
    }

    /** It goes on digging, but for as long as the player is in there nothing is moved about, and nothing takes its place. */
    private String besideTheInventory() {
        stone(6);
        give(new ItemStack(Items.WOODEN_PICKAXE), new ItemStack(Items.OAK_LOG, 3));
        run("stone_pickaxe", 1);
        open(client -> new InventoryScreen(client.player));
        boolean[] gone = new boolean[1];
        for (int tick = 0; tick < 500; tick++) {
            context.waitTick();
            gone[0] |= context.computeOnClient(client -> !(client.gui.screen() instanceof InventoryScreen));
        }
        if (gone[0]) return "closed the player's inventory";
        if (count(Items.OAK_LOG) < 3) return "crafted in the player's inventory while they were in it";
        context.runOnClient(client -> client.player.closeContainer());
        String end = finish(2400, () -> true);
        return end != null ? end : count(Items.STONE_PICKAXE) == 1 ? null : "said it was done without a pickaxe";
    }

    private String pausedGame() {
        stone(6);
        give(new ItemStack(Items.STONE_PICKAXE));
        run("cobblestone", 6);
        context.waitTicks(20);
        open(client -> new PauseScreen(true));
        context.waitTicks(200);
        String now = context.computeOnClient(client -> grind.state() + " behind " + client.gui.screen());
        context.runOnClient(client -> client.gui.setScreen(null));
        if (!now.startsWith("RUNNING behind") || now.endsWith("null")) return "was " + now;
        return finish(1500, () -> true);
    }

    /** Three deep, down to the bedrock, with a stone rim and dry ground all around it. Whoever sinks in it is under water from head to foot. */
    private void pond() {
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, -3, -3), base.offset(3, -1, 3))) {
                boolean wall = Math.abs(pos.getX() - base.getX()) == 3 || Math.abs(pos.getZ() - base.getZ()) == 3;
                player.level().setBlock(pos, (wall ? Blocks.STONE : Blocks.WATER).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        });
    }

    /** What the player reported: meat to cook, in the water, with the furnace at hand. Whoever looks into a furnace does not swim. */
    private String furnaceFromTheWater() {
        pond();
        onServer(player -> { put(base.offset(3, 0, 0), Blocks.FURNACE); player.teleportTo(base.getX() + 1.5, base.getY() - 1, base.getZ() + 0.5); });
        give(new ItemStack(Items.RAW_IRON, 8), new ItemStack(Items.COAL, 2));
        context.waitFor(client -> client.player.isInWater(), 60);
        run("iron_ingot", 8);
        return dry(2400);
    }

    private String fallsInAtTheFurnace() {
        pond();
        onServer(player -> { put(base.offset(4, 0, 1), Blocks.FURNACE); player.teleportTo(base.getX() + 4.5, base.getY(), base.getZ() + 0.5); });
        give(new ItemStack(Items.RAW_IRON, 8), new ItemStack(Items.COAL, 2));
        run("iron_ingot", 8);
        for (int tick = 0; tick < 900 && count(Items.IRON_INGOT) < 1; tick++) context.waitTick();
        if (count(Items.IRON_INGOT) < 1) return "never got to smelting, which proves nothing";
        onServer(player -> player.teleportTo(base.getX() + 2.5, base.getY() - 2, base.getZ() + 0.5));
        return dry(3000);
    }

    /** Waits for the ingots, and minds the air there is to breathe. */
    private String dry(int budget) {
        int[] least = { 300 }, wet = new int[1];
        String end = finish(budget, () -> {
            var client = net.minecraft.client.Minecraft.getInstance();
            if (client.player == null) return true;
            least[0] = Math.min(least[0], client.player.getAirSupply());
            if (client.player.isInWater() && client.player.containerMenu != client.player.inventoryMenu) wet[0]++;
            return true;
        });
        LOGGER.info("    never less than {} of 300 air, {} ticks at the furnace in the water", least[0], wet[0]);
        return end != null ? end + ", with " + least[0] + " air left at the least" : least[0] < 150 ? "nearly drowned, with " + least[0] + " air left"
                : wet[0] > 40 ? "stood in the water at an open furnace for " + wet[0] + " ticks" : null;
    }

    /**
     * Its tools are lost on the other side of the portal, and a ghast has put that out. All there is over there is netherrack, so it lights
     * the portal, goes home for wood and stone, and does not begin with the first goal where it stands.
     */
    private String homeFromTheNether() {
        java.util.function.Function<net.minecraft.client.Minecraft, Boolean> there = client -> client.level != null && client.player != null && client.level.dimension() == net.minecraft.world.level.Level.NETHER;
        var goals = List.of(new SurvivalProgression.Goal(SurvivalProgression.Kind.ITEM, "stone_pickaxe", 1), new SurvivalProgression.Goal(SurvivalProgression.Kind.PORTAL, "Nether portal", 1),
                new SurvivalProgression.Goal(SurvivalProgression.Kind.NETHER, "enter Nether", 1), new SurvivalProgression.Goal(SurvivalProgression.Kind.ITEM, "ancient_debris", 8));
        give(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.FLINT_AND_STEEL), new ItemStack(Items.COOKED_BEEF, 16));
        String at = context.computeOnClient(client -> { grind.reset(); grind.startSurvival(SurvivalProgression.Tier.MAX, goals); String corner = grind.baseCoordinates(); grind.stop(); return corner; });
        String[] corner = at.split(" ");
        BlockPos frame = new BlockPos(Integer.parseInt(corner[0]), Integer.parseInt(corner[1]), Integer.parseInt(corner[2])).offset(SurvivalBlueprint.PORTAL_X, 0, 0);
        onServer(player -> { for (var block : SurvivalBlueprint.portal()) put(frame.offset(block.x(), block.y(), block.z()), Blocks.OBSIDIAN); });
        context.waitTicks(5);
        try {
            context.runOnClient(client -> grind.startSurvival(SurvivalProgression.Tier.MAX, goals));
            for (int tick = 0; tick < 1500 && !context.computeOnClient(there::apply); tick++) context.waitTick();
            if (!context.computeOnClient(there::apply)) return "never got into the Nether, which proves nothing: " + context.computeOnClient(client -> grind.currentTask() + " / " + grind.blockedReason());
            for (int tick = 0; tick < 200 && !context.computeOnClient(client -> String.valueOf(grind.currentTask()).contains("ancient_debris")); tick++) context.waitTick();
            int gone = world.getServer().computeOnServer(server -> {
                ServerPlayer player = serverPlayer();
                player.getInventory().clearContent();
                player.addItem(new ItemStack(Items.FLINT_AND_STEEL));
                player.addItem(new ItemStack(Items.COOKED_BEEF, 16));
                player.inventoryMenu.broadcastChanges();
                int blocks = 0;
                for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-12, -6, -12), player.blockPosition().offset(12, 6, 12)))
                    if (level().getBlockState(pos).is(Blocks.NETHER_PORTAL)) { level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()); blocks++; }
                return blocks;
            });
            if (gone == 0) return "found no portal to put out, which proves nothing";
            context.waitTicks(5);
            context.runOnClient(client -> grind.planAgain());
            StringBuilder trail = new StringBuilder();
            String last = "";
            int tick = 0;
            for (; tick < 1500 && context.computeOnClient(there::apply); tick++) {
                String now = context.computeOnClient(client -> grind.running() ? String.valueOf(grind.currentTask()) : grind.state() + " " + grind.blockedReason());
                if (!now.equals(last)) trail.append("\n      ").append(tick).append(": ").append(last = now);
                context.waitTick();
            }
            if (context.computeOnClient(there::apply)) return "was still in the Nether after " + tick + " ticks" + trail;
            context.waitTicks(20);
            LOGGER.info("    home after {} ticks{}", tick, trail);
            String now = context.computeOnClient(client -> grind.running() ? grind.currentTask() : grind.state() + " " + grind.blockedReason() + " " + grind.failure());
            if (!now.contains("stone_pickaxe")) return "went home for a pickaxe and then did this: " + now;
            var elsewhere = context.computeOnClient(client -> { grind.stop(); return grind.start("ancient_debris", 1); });
            return elsewhere == GrindExecutor.StartResult.ELSEWHERE ? null : "went looking for debris in the Overworld: " + elsewhere;
        } finally {
            context.runOnClient(client -> grind.reset());
            onServer(player -> { if (player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD)
                player.teleportTo(player.level().getServer().overworld(), base.getX() + 0.5, base.getY(), base.getZ() + 0.5, java.util.Set.of(), 0, 0, true); });
            context.waitFor(client -> client.level != null && client.player != null && client.level.dimension() == net.minecraft.world.level.Level.OVERWORLD, 400);
        }
    }

    private void open(java.util.function.Function<net.minecraft.client.Minecraft, Screen> screen) {
        context.runOnClient(client -> client.gui.setScreen(screen.apply(client)));
        context.waitTick();
    }

    private String stillOpen(Class<?> kind) {
        String now = context.computeOnClient(client -> kind.isInstance(client.gui.screen()) ? null : "took the player's screen away and left " + client.gui.screen());
        context.runOnClient(client -> client.gui.setScreen(null));
        return now;
    }

    // ---------------------------------------------------------------- what a scenario is made of

    private void check(String name, Check check) {
        // For working on some of them: -Dagalarhack.life=lava+above. Without it, all of them.
        String only = System.getProperty("agalarhack.life", "");
        if (!only.isEmpty() && java.util.Arrays.stream(only.split("\\+")).noneMatch(name::contains)) return;
        String reason;
        try {
            reset();
            reason = check.run();
        } catch (RuntimeException | AssertionError failure) {
            reason = failure.toString();
        }
        context.runOnClient(client -> grind.stop());
        LOGGER.info("    {}: {}", name, reason == null ? "yes" : "FAILED, " + reason);
        if (reason == null) passed.add(name);
        else failures.put(name, reason);
    }

    private void run(String item, int count) {
        context.waitTicks(5);
        GrindExecutor.StartResult result = context.computeOnClient(client -> { grind.autoTravel(true); return grind.start(item, count); });
        if (result != GrindExecutor.StartResult.STARTED) throw new AssertionError("could not start: " + result);
    }

    /** Waits for the run to end, and says what was wrong when it did not end well. */
    private String finish(int budget, BooleanSupplier watch) {
        for (int tick = 0; tick < budget; tick++) {
            context.waitTick();
            context.runOnClient(client -> watch.getAsBoolean());
            if (context.computeOnClient(client -> !grind.running() && grind.state() != TaskRunner.State.NEEDS_MOVEMENT)) break;
        }
        TaskRunner.State state = context.computeOnClient(client -> grind.state());
        return state == TaskRunner.State.DONE ? null : context.computeOnClient(client -> state + " doing " + grind.currentTask() + " / " + grind.blockedReason() + " / " + grind.failure());
    }

    /** How many of a kind are left. Animals come and go in a world, and are none of this test's business. */
    private int alive(net.minecraft.world.entity.EntityType<?> kind) {
        return world.getServer().computeOnServer(server -> level().getEntitiesOfClass(Mob.class, serverPlayer().getBoundingBox().inflate(40), mob -> mob.getType() == kind && mob.isAlive()).size());
    }

    private int count(net.minecraft.world.item.Item item) { return world.getServer().computeOnServer(server -> serverPlayer().getInventory().countItem(item)); }

    /** A bank of stone two blocks from the player. */
    private void stone(int width) {
        onServer(player -> { for (int x = 0; x < width; x++) for (int y = 0; y < 2; y++) for (int z = 3; z < 6; z++) put(base.offset(x, y, z), Blocks.STONE); });
        context.waitTicks(4);
    }

    private void put(BlockPos pos, Block block) { level().setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }

    private void give(ItemStack... stacks) {
        onServer(player -> {
            for (int i = 0; i < stacks.length; i++) player.getInventory().setItem(i, stacks[i].copy());
            player.inventoryMenu.broadcastChanges();
        });
        context.waitTicks(3);
    }

    private void reset() {
        // Whoever is left dead by one scenario fails every one after it, and none of them says why.
        if (context.computeOnClient(client -> client.player.isDeadOrDying())) {
            context.runOnClient(client -> client.player.respawn());
            context.waitFor(client -> client.player != null && !client.player.isDeadOrDying(), 200);
        }
        context.runOnClient(client -> { grind.stop(); client.gui.setScreen(null); });
        onServer(player -> {
            ServerLevel level = player.level();
            empty(level);
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-10, 0, -10), base.offset(16, 9, 16))) if (!level.getBlockState(pos).isAir()) put(pos, Blocks.AIR);
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-10, -3, -10), base.offset(16, -1, 16))) put(pos, pos.getY() == base.getY() - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setSelectedSlot(0);
            player.clearFire();
            player.setHealth(20);
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(5);
            player.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
            player.inventoryMenu.broadcastChanges();
        });
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(6);
        // Whoever died came back somewhere else, and a monster that was here had gone with its chunk by then. It is back a moment after the player is, and hits them in the next scene.
        for (int tick = 0; tick < 200 && !world.getServer().computeOnServer(server -> settled()); tick++) context.waitTick();
        onServer(player -> empty(player.level()));
        context.waitTicks(2);
    }

    /** Whether everything that lives round here is there. */
    private boolean settled() {
        for (int x = -16; x <= 16; x += 16) for (int z = -16; z <= 16; z += 16) if (!level().areEntitiesLoaded(net.minecraft.world.level.ChunkPos.containing(base.offset(x, 0, z)).pack())) return false;
        return true;
    }

    private static void empty(ServerLevel level) {
        List<Entity> present = new ArrayList<>();
        level.getAllEntities().forEach(present::add);
        for (Entity entity : present) if (!(entity instanceof ServerPlayer)) entity.discard();
    }

    private void onServer(java.util.function.Consumer<ServerPlayer> action) { world.getServer().runOnServer(server -> action.accept(serverPlayer())); }
    private ServerPlayer serverPlayer() { return world.getConnection().getServerPlayer(); }
    private ServerLevel level() { return serverPlayer().level(); }
}
