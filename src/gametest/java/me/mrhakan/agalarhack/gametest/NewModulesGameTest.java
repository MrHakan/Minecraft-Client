package me.mrhakan.agalarhack.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToDoubleFunction;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.FriendManager;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.module.player.AntiAfk;
import me.mrhakan.agalarhack.module.player.MiddleClickFriend;
import me.mrhakan.agalarhack.module.render.LogoutSpots;
import me.mrhakan.agalarhack.module.render.Radar;
import me.mrhakan.agalarhack.module.render.TntTimer;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.ui.hud.HudInfoProvider;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Every module added since 2.1, doing its job in a world.
 *
 * <p>Wherever the job is a difference - jumping higher, falling slower - the same thing is measured
 * with the module off first. A number on its own says little: a player who rose three blocks may have
 * been climbing something. All of them run before any is reported, because a batch that stops at its
 * first failure has to be run once per mistake.
 */
public final class NewModulesGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final UUID PROBE = UUID.fromString("0f0a7c52-6a1b-4a7e-8a55-3d2b9c1e7f10");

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
                var rules = player.level().getServer().getGameRules();
                rules.set(GameRules.RANDOM_TICK_SPEED, 0, player.level().getServer());
                rules.set(GameRules.ADVANCE_TIME, false, player.level().getServer());
            });
            base = context.computeOnClient(client -> client.player.blockPosition()).offset(40, 0, 40);
            Map<String, Runnable> parts = new LinkedHashMap<>();
            parts.put("movement", this::movement);
            parts.put("combat", this::combat);
            parts.put("explosions", this::explosions);
            parts.put("hunting", this::hunting);
            parts.put("supply", this::supply);
            parts.put("player", this::player);
            parts.put("world", this::world);
            parts.put("render", this::render);
            parts.put("mended", this::mended);
            parts.put("typed", this::typed);
            // For working on one of them: -Dagalarhack.modules=explosions. Without it, all of them.
            String only = System.getProperty("agalarhack.modules", "");
            parts.forEach((name, part) -> { if (only.isEmpty() || only.contains(name)) part.run(); });
        }
        LOGGER.info("New modules verified in a running game ({}): {}", passed.size(), String.join(", ", passed));
        if (!failures.isEmpty()) {
            StringBuilder report = new StringBuilder("New modules: " + failures.size() + " failed");
            failures.forEach((name, reason) -> report.append("\n  ").append(name).append(": ").append(reason));
            throw new AssertionError(report.toString());
        }
    }

    // ---------------------------------------------------------------- supply

    private void chat(String command) { context.runOnClient(client -> me.mrhakan.agalarhack.managers.CommandManager.handleChat(AgalarHackClient.prefix + command)); }
    private String busy() { return context.computeOnClient(client -> me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.services.Errands.class).doing()); }
    private int carried(net.minecraft.world.item.Item item) { return world.getServer().computeOnServer(server -> serverPlayer().getInventory().countItem(item)); }

    private int stored(int x, int y, int z, net.minecraft.world.item.Item item) {
        return world.getServer().computeOnServer(server -> level().getBlockEntity(base.offset(x, y, z)) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest ? chest.countItem(item) : -1);
    }

    private void chest(int x, int y, int z, ItemStack... stacks) {
        onServer(player -> {
            player.level().setBlockAndUpdate(base.offset(x, y, z), Blocks.CHEST.defaultBlockState());
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) player.level().getBlockEntity(base.offset(x, y, z));
            for (int slot = 0; slot < stacks.length; slot++) chest.setItem(slot, stacks[slot]);
        });
        settle();
    }

    private void supply() {
        check("AutoTrade", () -> {
            set("AutoTrade", "buy", "bread, mending");
            onServer(player -> {
                for (int i = 0; i < 2; i++) {
                    var villager = EntityTypes.VILLAGER.spawn(player.level(), base.offset(i == 0 ? -4 : 4, 0, 9), EntitySpawnReason.COMMAND);
                    villager.setNoAi(true);
                    var offers = new net.minecraft.world.item.trading.MerchantOffers();
                    if (i == 0) {
                        offers.add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.WHEAT, 20), new ItemStack(Items.EMERALD), 16, 2, 0));
                        offers.add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, 1), new ItemStack(Items.COOKIE, 18), 16, 2, 0));
                    } else {
                        var mending = new net.minecraft.world.item.enchantment.EnchantmentInstance(player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING), 1);
                        offers.add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, 5), net.minecraft.world.item.enchantment.EnchantmentHelper.createBook(mending), 1, 2, 0));
                        offers.add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, 1), new ItemStack(Items.BREAD, 6), 2, 2, 0));
                    }
                    villager.setOffers(offers);
                }
                player.addItem(new ItemStack(Items.WHEAT, 64));
                player.addItem(new ItemStack(Items.WHEAT, 64));
                player.addItem(new ItemStack(Items.WHEAT, 17));
            });
            settle();
        }, () -> {
            // They are a moment behind the ground they stand on.
            context.waitFor(client -> java.util.stream.StreamSupport.stream(client.level.entitiesForRendering().spliterator(), false)
                    .filter(entity -> entity instanceof net.minecraft.world.entity.npc.villager.Villager).count() == 2, 400);
            chat("trade 20");
            int tick = 0;
            while (tick++ < 500 && busy() != null) context.waitTick();
            chat("trade stop");
            // 145 wheat is seven trades. Five of the emeralds go for the book and two for bread; none for cookies.
            String got = carried(Items.WHEAT) + " wheat, " + carried(Items.EMERALD) + " emeralds, " + carried(Items.ENCHANTED_BOOK) + " books, " + carried(Items.BREAD) + " bread, " + carried(Items.COOKIE) + " cookies";
            LOGGER.info("    trading, {} ticks: {}", tick, got);
            return got.equals("5 wheat, 0 emeralds, 1 books, 12 bread, 0 cookies") ? null : "came back with " + got;
        });

        guarded("farm", () -> {
            reset();
            for (int x = -3; x <= 3; x++) for (int z = 2; z <= 12; z++) {
                boolean water = x == 0 && z % 4 == 3;
                int cx = x, cz = z;
                onServer(player -> {
                    player.level().setBlock(base.offset(cx, -1, cz), water ? Blocks.WATER.defaultBlockState() : Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmlandBlock.MOISTURE, 7), Block.UPDATE_CLIENTS);
                    // Ripe for the most part, with some that are not and some bare.
                    if (!water && cz < 11) player.level().setBlock(base.offset(cx, 0, cz), ((CropBlock) Blocks.WHEAT).getStateForAge(cx == 3 ? 3 : 7), Block.UPDATE_CLIENTS);
                });
            }
            chest(5, 0, 6);
            give(Items.WHEAT_SEEDS, 20);
            chat("farm 14");
            double farthest = 0;
            boolean wet = false;
            String ground = "";
            int tick = 0, bare = 99, ripe = 99;
            while (tick++ < 1600 && (bare > 0 || ripe > 0 || stored(5, 0, 6, Items.WHEAT) < 40)) {
                // Now and then one goes into the water. Whoever climbs in after it tramples the field on the way out.
                if (tick % 60 < 10 && tick < 400) onServer(player -> player.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(player.level(), base.getX() + 0.5, base.getY() - 0.5, base.getZ() + 3.5, new ItemStack(Items.WHEAT), 0, 0, 0)));
                for (int one = 0; one < 10; one++) { context.waitTick(); wet |= context.computeOnClient(client -> client.player.isInWater()); }
                tick += 9;
                // There is always something in the air. Whoever sets out for where that is goes looking for a way into the sky.
                if (tick < 400) onServer(player -> player.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(player.level(), player.getX() + 1.5, base.getY() + 10, player.getZ(), new ItemStack(Items.WHEAT), 0, 0, 0)));
                farthest = Math.max(farthest, context.computeOnClient(client -> client.player.position().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(base))));
                bare = ripe = 0;
                for (int x = -3; x <= 3; x++) for (int z = 2; z <= 12; z++) {
                    if (x == 0 && z % 4 == 3) continue;
                    BlockState state = block(x, 0, z);
                    if (!(state.getBlock() instanceof CropBlock crop)) { bare++; ground = x + " " + z + " is " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block(x, -1, z).getBlock()).getPath(); }
                    else if (crop.isMaxAge(state)) ripe++;
                }
            }
            chat("farm stop");
            int wheat = stored(5, 0, 6, Items.WHEAT), seeds = carried(Items.WHEAT_SEEDS);
            LOGGER.info("    farming, {} ticks: {} bare, {} ripe, {} wheat in the chest, {} seeds left to plant, never more than {} blocks away", tick, bare, ripe, wheat, seeds, Math.round(farthest));
            if (wet) return "climbed into the water of its field";
            if (farthest > 24) return "wandered " + Math.round(farthest) + " blocks away from its field";
            return bare == 0 && ripe == 0 && wheat >= 40 ? null : bare + " places bare, of which " + ground + ", " + ripe + " still ripe and " + wheat + " wheat in the chest after " + tick + " ticks";
        });

        // It used to go from one chest to the next for ever, and say nothing.
        guarded("farm with every chest full", () -> {
            reset();
            for (int x = -3; x <= 3; x++) for (int z = 3; z <= 8; z++) {
                int cx = x, cz = z;
                onServer(player -> {
                    player.level().setBlock(base.offset(cx, -1, cz), Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmlandBlock.MOISTURE, 7), Block.UPDATE_CLIENTS);
                    player.level().setBlock(base.offset(cx, 0, cz), ((CropBlock) Blocks.WHEAT).getStateForAge(7), Block.UPDATE_CLIENTS);
                });
            }
            ItemStack[] stone = java.util.stream.Stream.generate(() -> new ItemStack(Items.STONE_BRICKS, 64)).limit(27).toArray(ItemStack[]::new);
            chest(5, 0, 5, stone);
            chest(5, 0, 8, stone);
            onServer(player -> { for (int slot = 0; slot < 34; slot++) player.getInventory().setItem(slot, new ItemStack(Items.STONE_BRICKS, 64)); });
            give(Items.WHEAT_SEEDS, 20);
            chat("farm 12");
            int opened = 0;
            boolean open = false, said = false;
            for (int tick = 0; tick < 900; tick++) {
                context.waitTick();
                boolean now = context.computeOnClient(client -> client.player.containerMenu != client.player.inventoryMenu);
                if (now && !open) opened++;
                open = now;
                said |= context.computeOnClient(client -> ChatView.contains(client, "The pack is full, and nothing more of it goes into the chests here"));
            }
            int before = carried(Items.WHEAT);
            onServer(player -> { for (int slot = 0; slot < 6; slot++) player.getInventory().setItem(slot, ItemStack.EMPTY); player.inventoryMenu.broadcastChanges(); });
            context.waitTicks(200);
            int after = carried(Items.WHEAT) + carried(Items.WHEAT_SEEDS);
            chat("farm stop");
            LOGGER.info("    farming with full chests: {} opened, {}, {} wheat and then {} of everything", opened, said ? "said so" : "said nothing", before, after);
            return opened == 0 ? "never looked into a chest, which proves nothing" : opened > 4 ? "looked into chests " + opened + " times" : !said ? "never said a word" : after < before + 25 ? "did not go on with room in the pack" : null;
        });

        guarded("kit", () -> {
            reset();
            give(Items.GOLDEN_APPLE, 12); give(Items.FIREWORK_ROCKET, 100); give(Items.IRON_SWORD, 1);
            chat("kit save test-kit");
            onServer(player -> { player.getInventory().clearContent(); player.addItem(new ItemStack(Items.GOLDEN_APPLE, 2)); player.addItem(new ItemStack(Items.DIRT, 40)); player.addItem(new ItemStack(Items.STONE_SHOVEL)); });
            chest(-4, 0, 6, new ItemStack(Items.FIREWORK_ROCKET, 64), new ItemStack(Items.COBBLESTONE, 64));
            chest(4, 0, 8, new ItemStack(Items.FIREWORK_ROCKET, 64), new ItemStack(Items.GOLDEN_APPLE, 64), new ItemStack(Items.IRON_SWORD));
            settle();
            chat("kit swap test-kit");
            int tick = 0;
            while (tick++ < 700 && busy() != null) context.waitTick();
            chat("kit stop");
            int dirt = Math.max(stored(-4, 0, 6, Items.DIRT), stored(4, 0, 8, Items.DIRT));
            String got = carried(Items.GOLDEN_APPLE) + " apples, " + carried(Items.FIREWORK_ROCKET) + " rockets, " + carried(Items.IRON_SWORD) + " sword, " + carried(Items.STONE_SHOVEL) + " shovel, " + carried(Items.DIRT) + " dirt, " + dirt + " dirt put away";
            LOGGER.info("    kit, {} ticks: {}", tick, got);
            boolean short_ = context.computeOnClient(client -> ChatView.contains(client, "You have the kit test-kit"));
            chat("kit delete test-kit");
            return carried(Items.GOLDEN_APPLE) >= 12 && carried(Items.FIREWORK_ROCKET) >= 100 && carried(Items.IRON_SWORD) == 1 && carried(Items.STONE_SHOVEL) == 1 && carried(Items.DIRT) == 0 && dirt == 40 && short_ ? null : "came back with " + got + ", said so: " + short_;
        });
    }

    // ---------------------------------------------------------------- movement

    private void movement() {
        compare("AirJump", () -> { }, () -> {
            press(InputConstants.KEY_SPACE, 2);
            return highest(2, () -> press(InputConstants.KEY_SPACE, 2), 14);
        }, (off, on) -> on > off + 0.5);

        compare("HighJump", () -> { }, () -> highest(0, () -> press(InputConstants.KEY_SPACE, 3), 14), (off, on) -> on > off + 0.4);

        compare("LongJump", () -> { }, () -> {
            double start = value(client -> client.player.getZ());
            context.getInput().holdKey(options -> options.keyUp);
            context.waitTicks(10);
            press(InputConstants.KEY_SPACE, 2);
            context.waitTicks(12);
            context.getInput().releaseKey(options -> options.keyUp);
            return value(client -> client.player.getZ()) - start;
        }, (off, on) -> on > off + 0.8);

        compare("Glide", () -> raise(20), () -> fall(25), (off, on) -> on < off / 2);

        compare("AntiVoid", () -> onServer(player -> player.teleportTo(base.getX() + 0.5, player.level().getMinY() - 12, base.getZ() + 0.5)),
                () -> fall(20), (off, on) -> on < 1 && off > 5);

        compare("AutoSneak", () -> { }, () -> {
            context.waitTicks(5);
            return value(client -> client.player.isShiftKeyDown() ? 1 : 0);
        }, (off, on) -> off == 0 && on == 1);

        compare("AutoSwim", () -> {
            box(-3, 0, -3, 3, 7, 3, Blocks.GLASS);
            box(-2, 0, -2, 2, 6, 2, Blocks.WATER);
            raise(0);
        }, () -> {
            context.waitTicks(60);
            return value(client -> client.player.getY() - base.getY());
        }, (off, on) -> on > off + 3);

        compare("BunnyHop", () -> { }, () -> walk(40, client -> client.player.onGround() ? 0 : 1), (off, on) -> off == 0 && on > 15);

        compare("FastClimb", () -> {
            box(-1, 0, 2, 1, 14, 2, Blocks.STONE);
            for (int y = 0; y < 14; y++) set(0, y, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }, () -> {
            walk(35, client -> 0);
            return value(client -> client.player.getY() - base.getY());
        }, (off, on) -> off > 1 && on > off * 1.5);

        compare("Spider", () -> box(-1, 0, 2, 1, 14, 2, Blocks.STONE), () -> {
            walk(40, client -> 0);
            return value(client -> client.player.getY() - base.getY());
        }, (off, on) -> off < 0.1 && on > 2);

        compare("NoJumpDelay", () -> box(-1, 2, -1, 1, 2, 1, Blocks.STONE), () -> {
            int jumps = 0;
            boolean grounded = true;
            context.getInput().holdKey(InputConstants.KEY_SPACE);
            for (int tick = 0; tick < 40; tick++) {
                context.waitTick();
                boolean now = context.computeOnClient(client -> client.player.onGround());
                if (grounded && !now) jumps++;
                grounded = now;
            }
            context.getInput().releaseKey(InputConstants.KEY_SPACE);
            return jumps;
        }, (off, on) -> on > off);

        compare("ReverseStep", () -> {
            box(-1, 0, -1, 1, 1, 1, Blocks.STONE);
            raise(2);
        }, () -> walk(25, client -> client.player.onGround() ? 0 : 1), (off, on) -> on < off);

        compare("InventoryMove", () -> { }, () -> {
            double start = value(client -> client.player.getZ());
            context.runOnClient(client -> client.gui.setScreen(new InventoryScreen(client.player)));
            context.waitTicks(3);
            context.getInput().holdKeyFor(options -> options.keyUp, 25);
            double moved = value(client -> client.player.getZ()) - start;
            context.runOnClient(client -> client.player.closeContainer());
            return moved;
        }, (off, on) -> off < 0.1 && on > 2);
    }

    // ---------------------------------------------------------------- combat

    private void combat() {
        compare("AutoClicker", () -> {
            mob(2);
            context.getInput().lookAt(0, 10);
        }, () -> {
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(60);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            return world.getServer().computeOnServer(server -> level().getEntitiesOfClass(Mob.class, serverPlayer().getBoundingBox().inflate(8))
                    .stream().mapToDouble(LivingEntity::getHealth).findFirst().orElse(0));
        }, (off, on) -> on < off - 2);

        compare("BowRelease", () -> {
            give(Items.BOW, 1);
            give(Items.ARROW, 16);
            context.getInput().lookAt(0, -20);
        }, () -> {
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(55);
            double shot = world.getServer().computeOnServer(server ->
                    (double) level().getEntitiesOfClass(AbstractArrow.class, serverPlayer().getBoundingBox().inflate(120)).size());
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            return shot;
        }, (off, on) -> off == 0 && on >= 2);

        compare("Velocity", () -> { }, () -> {
            double start = value(client -> client.player.getX());
            onServer(player -> {
                player.setDeltaMovement(1.2, 0.4, 0);
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            });
            context.waitTicks(20);
            return Math.abs(value(client -> client.player.getX()) - start);
        }, (off, on) -> off > 2 && on < 0.2);
    }

    // ---------------------------------------------------------------- explosions

    private void explosions() {
        guarded("damage prediction", this::predictionMatchesVanilla);

        compare("CrystalAura", () -> {
            arena(true);
            mob(5);
            give(Items.END_CRYSTAL, 32);
            set("CrystalAura", "maxSelfDamage", 12.0);
        }, () -> fight(60), (off, on) -> off > 15 && on == 0);

        check("CrystalAura", () -> {
            // Without armour every crystal that would hurt the husk hurts the player far more.
            arena(false);
            mob(3);
            give(Items.END_CRYSTAL, 32);
            set("CrystalAura", "maxSelfDamage", 6.0);
        }, () -> {
            float lowest = 20;
            for (int tick = 0; tick < 60; tick++) { context.waitTick(); lowest = Math.min(lowest, (float) value(client -> client.player.getHealth())); }
            return lowest < 14 ? "took " + (20 - lowest) + " damage with 6 allowed" : null;
        });

        compare("AnchorAura", () -> {
            arena(true);
            mob(5);
            give(Items.RESPAWN_ANCHOR, 8);
            give(Items.GLOWSTONE, 16);
            give(Items.IRON_SWORD, 1);
            set("AnchorAura", "maxSelfDamage", 12.0);
        }, () -> fight(100), (off, on) -> off > 15 && on == 0);

        BlockPos home = base;
        onServer(player -> {
            ServerLevel end = player.level().getServer().getLevel(net.minecraft.world.level.Level.END);
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(390, 89, 390), new BlockPos(410, 89, 416))) end.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
            player.teleportTo(end, 400.5, 90, 400.5, java.util.Set.of(), 0, 0, true);
        });
        base = new BlockPos(400, 90, 400);
        context.waitFor(client -> client.level != null && client.level.dimension() == net.minecraft.world.level.Level.END && client.player != null && client.player.isAlive(), 600);
        world.getConnection().waitForChunksRender();
        compare("BedAura", () -> {
            arena(true);
            mob(5);
            give(Items.BED.pick(net.minecraft.world.item.DyeColor.RED), 1);
            give(Items.BED.pick(net.minecraft.world.item.DyeColor.WHITE), 1);
            give(Items.BED.pick(net.minecraft.world.item.DyeColor.BLUE), 1);
            give(Items.BED.pick(net.minecraft.world.item.DyeColor.LIME), 1);
            set("BedAura", "maxSelfDamage", 12.0);
        }, () -> fight(140), (off, on) -> off > 15 && on < 5);
        onServer(player -> player.teleportTo(player.level().getServer().overworld(), home.getX() + 0.5, home.getY(), home.getZ() + 0.5, java.util.Set.of(), 0, 0, true));
        base = home;
        context.waitFor(client -> client.level != null && client.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && client.player != null && client.player.isAlive(), 600);
        world.getConnection().waitForChunksRender();

        check("Surround", () -> {
            // At the edge of a block, standing in two.
            onServer(player -> player.teleportTo(base.getX() + 0.95, base.getY(), base.getZ() + 0.5));
            give(Items.OBSIDIAN, 32);
        }, () -> {
            context.waitTicks(20);
            int[][] around = { { -1, 0 }, { 2, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { 1, -1 } };
            int open = 0;
            for (int[] side : around) if (!block(side[0], 0, side[1]).is(Blocks.OBSIDIAN)) open++;
            return open > 0 ? open + " of the 6 sides still open" : !block(0, 0, 0).isAir() || !block(1, 0, 0).isAir() ? "walled in its own feet" : null;
        });

        check("AutoTrap", () -> {
            mob(3);
            give(Items.OBSIDIAN, 32);
            set("AutoTrap", "shape", "full");
        }, () -> {
            context.waitTicks(60);
            List<String> open = new ArrayList<>();
            for (int y = 0; y < 2; y++) for (Direction side : Direction.Plane.HORIZONTAL) if (block(side.getStepX(), y, 3 + side.getStepZ()).isAir()) open.add(side + " " + y);
            if (block(0, 2, 3).isAir()) open.add("above");
            return open.isEmpty() ? null : open.size() + " of the 9 sides still open, " + open + ", around " + context.computeOnClient(client -> client.level.getEntitiesOfClass(LivingEntity.class,
                    client.player.getBoundingBox().inflate(12)).stream().map(entity -> entity.getType().toShortString() + " " + entity.position() + " " + entity.getBbHeight() + " high").toList());
        });

        check("HoleFiller", () -> {
            box(-3, -1, -3, 3, -1, 7, Blocks.OBSIDIAN);
            box(-3, 0, 2, 3, 0, 6, Blocks.OBSIDIAN);
            box(1, 0, 3, 1, 0, 3, Blocks.AIR);
            onServer(player -> husk(player.level(), base.offset(0, 1, 4)));
            give(Items.OBSIDIAN, 8);
        }, () -> {
            until(90, () -> block(1, 0, 3).is(Blocks.OBSIDIAN));
            return block(1, 0, 3).is(Blocks.OBSIDIAN) ? null : "the hole beside the target is still open";
        });

        compare("AutoGapple", () -> {
            give(Items.GOLDEN_APPLE, 3);
            onServer(player -> { player.setHealth(8); player.getFoodData().setFoodLevel(10); });
        }, () -> {
            context.waitTicks(50);
            return world.getServer().computeOnServer(server -> (double) serverPlayer().getAbsorptionAmount());
        }, (off, on) -> off == 0 && on > 0);

        check("AutoTotem", () -> {
            // An earlier test in the group leaves it holding one at all times.
            set("AutoTotem", "mode", "health");
            set("AutoTotem", "health", 4.0);
            set("AutoTotem", "otherwise", "golden_apple");
            give(Items.TOTEM_OF_UNDYING, 1);
            give(Items.GOLDEN_APPLE, 3);
        }, () -> {
            holds(Items.GOLDEN_APPLE);
            if (!offhand().is(Items.GOLDEN_APPLE)) return "held " + offhand() + " while nothing was wrong";
            onServer(player -> player.level().addFreshEntity(new net.minecraft.world.entity.boss.enderdragon.EndCrystal(player.level(), base.getX() + 0.5, base.getY(), base.getZ() + 3.5)));
            context.waitTicks(12);
            if (!offhand().is(Items.TOTEM_OF_UNDYING)) return "held " + offhand() + " next to a crystal that would have killed";
            onServer(player -> player.level().getEntitiesOfClass(net.minecraft.world.entity.boss.enderdragon.EndCrystal.class, player.getBoundingBox().inflate(9)).forEach(Entity::discard));
            holds(Items.GOLDEN_APPLE);
            return offhand().is(Items.GOLDEN_APPLE) ? null : "still held " + offhand() + " after the crystal was gone";
        });
        set("AutoTotem", "otherwise", "leave");
    }

    private void holds(net.minecraft.world.item.Item item) { for (int tick = 0; tick < 100 && !offhand().is(item); tick++) context.waitTick(); }

    private ItemStack offhand() { return world.getServer().computeOnServer(server -> serverPlayer().getOffhandItem().copy()); }

    /** An obsidian floor, which is what crystals stand on and what explosions leave alone. */
    private void arena(boolean armoured) {
        box(-6, -1, -6, 6, -1, 14, Blocks.OBSIDIAN);
        if (armoured) armour();
    }

    private void armour() {
        onServer(player -> {
            var blast = player.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.BLAST_PROTECTION);
            var worn = java.util.Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD, Items.NETHERITE_HELMET, net.minecraft.world.entity.EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE,
                    net.minecraft.world.entity.EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, net.minecraft.world.entity.EquipmentSlot.FEET, Items.NETHERITE_BOOTS);
            worn.forEach((slot, item) -> {
                ItemStack stack = new ItemStack(item);
                stack.enchant(blast, 4);
                player.setItemSlot(slot, stack);
            });
        });
        context.waitFor(client -> client.player.getArmorValue() == 20, 60);
    }

    /** What the target has left after so many ticks, or a hundred when the player did not live to see it. */
    private double fight(int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            context.waitTick();
            if (!context.computeOnClient(client -> client.player.isAlive())) return 100;
        }
        return world.getServer().computeOnServer(server -> level().getEntitiesOfClass(Mob.class, serverPlayer().getBoundingBox().inflate(12))
                .stream().filter(LivingEntity::isAlive).mapToDouble(LivingEntity::getHealth).max().orElse(0));
    }

    private record Blast(String name, int distance, boolean armoured, boolean wall, net.minecraft.world.Difficulty difficulty) { }

    /** Predicts a crystal, sets it off, and compares with the health that is actually gone. */
    private String predictionMatchesVanilla() {
        var normal = net.minecraft.world.Difficulty.NORMAL;
        List<String> wrong = new ArrayList<>();
        for (Blast blast : List.of(new Blast("in the open", 9, false, false, normal), new Blast("on hard", 10, false, false, net.minecraft.world.Difficulty.HARD),
                new Blast("on easy", 7, false, false, net.minecraft.world.Difficulty.EASY), new Blast("in armour", 4, true, false, normal),
                new Blast("behind a low wall", 8, false, true, normal), new Blast("in armour and close", 2, true, false, normal))) {
            reset();
            onServer(player -> player.level().getServer().setDifficulty(blast.difficulty(), true));
            arena(blast.armoured());
            if (blast.wall()) box(-1, 0, 2, 1, 0, 2, Blocks.OBSIDIAN);
            // Hurt again within half a second, only the difference would count.
            context.waitTicks(25);
            net.minecraft.world.phys.Vec3 center = net.minecraft.world.phys.Vec3.atBottomCenterOf(base.offset(0, 0, blast.distance()));
            float predicted = context.computeOnClient(client -> me.mrhakan.agalarhack.services.combat.Blasts.damage(client.player, net.minecraft.world.phys.Vec3.ZERO, center,
                    me.mrhakan.agalarhack.services.combat.BlastMath.CRYSTAL, java.util.Set.of()));
            float taken = world.getServer().computeOnServer(server -> {
                var crystal = new net.minecraft.world.entity.boss.enderdragon.EndCrystal(level(), center.x, center.y, center.z);
                level().addFreshEntity(crystal);
                serverPlayer().setHealth(20);
                crystal.hurtServer(level(), level().damageSources().generic(), 1);
                return 20 - serverPlayer().getHealth();
            });
            LOGGER.info("    a crystal {}: {} predicted, {} taken", blast.name(), format(predicted), format(taken));
            if (Math.abs(predicted - taken) > 0.05) wrong.add(blast.name() + " " + format(predicted) + " instead of " + format(taken));
        }
        onServer(player -> player.level().getServer().setDifficulty(normal, true));
        return wrong.isEmpty() ? null : "predicted " + String.join(", ", wrong);
    }

    // ---------------------------------------------------------------- looking for bases

    private void hunting() {
        check("NewChunks", () -> { }, () -> {
            var chunks = (me.mrhakan.agalarhack.module.world.NewChunks) context.computeOnClient(client -> module("NewChunks"));
            int cx = base.getX() >> 4, cz = base.getZ() + 40 >> 4;
            // A spring that has not run yet, the way it is in country that was just made.
            onServer(player -> player.level().setBlockAndUpdate(new BlockPos((cx << 4) + 8, base.getY(), (cz << 4) + 8), Blocks.WATER.defaultBlockState()));
            for (int tick = 0; tick < 300 && context.computeOnClient(client -> chunks.kind(cx, cz) == null); tick++) context.waitTick();
            var fresh = context.computeOnClient(client -> chunks.kind(cx, cz));
            if (fresh != me.mrhakan.agalarhack.module.world.NewChunks.Kind.NEW) return "called a chunk whose spring had just begun to run " + fresh;
            // Until it has run out as far as it will, as it has where somebody was long ago. Then away until it is forgotten, and back.
            context.waitTicks(60);
            onServer(player -> player.teleportTo(base.getX() + 900.5, base.getY(), base.getZ() + 0.5));
            context.waitTicks(20);
            context.waitFor(client -> client.level.getChunkSource().getChunkNow(cx, cz) == null, 400);
            raise(0);
            // The client may have kept the old one, and shows that until the server has sent it anew.
            for (int tick = 0; tick < 400 && context.computeOnClient(client -> chunks.kind(cx, cz) != me.mrhakan.agalarhack.module.world.NewChunks.Kind.OLD); tick++) context.waitTick();
            var known = context.computeOnClient(client -> chunks.kind(cx, cz));
            if (known == me.mrhakan.agalarhack.module.world.NewChunks.Kind.OLD) return null;
            int running = context.computeOnClient(client -> {
                int count = 0;
                for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(cx << 4, base.getY() - 2, cz << 4), new BlockPos((cx << 4) + 15, base.getY() + 2, (cz << 4) + 15))) {
                    var fluid = client.level.getFluidState(pos);
                    if (!fluid.isEmpty() && !fluid.isSource()) count++;
                }
                return count;
            });
            return "called a chunk it came back to " + known + ", with " + running + " blocks of running water in it";
        });
        world.getConnection().waitForChunksRender();

        compare("Xray", () -> {
            // One ore in the middle of a block of stone, where it is dark and behind a wall.
            box(-4, 0, 3, 4, 8, 9, Blocks.STONE);
            box(0, 1, 5, 0, 1, 5, Blocks.DIAMOND_ORE);
            context.getInput().lookAt(base.offset(0, 1, 5));
        }, () -> {
            context.waitTicks(20);
            world.getConnection().waitForChunksRender();
            return cyan(context.takeScreenshot("xray"));
        }, (off, on) -> off < 20 && on > 200);

        guarded("search", () -> {
            reset();
            BlockPos stash = base.offset(150, 0, -150);
            onServer(player -> {
                for (int i = 0; i < 12; i++) {
                    level().getChunkAt(stash.offset(i * 2, 0, 0));
                    level().setBlock(stash.offset(i * 2, 0, 0), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
                player.addItem(new ItemStack(Items.FIREWORK_ROCKET, 64));
            });
            settle();
            var scout = context.computeOnClient(client -> ClientServices.require(me.mrhakan.agalarhack.services.Scout.class));
            context.runOnClient(client -> me.mrhakan.agalarhack.managers.CommandManager.handleChat(AgalarHackClient.prefix + "search 200 160"));
            if (!context.computeOnClient(client -> scout.searching())) return "did not set off";
            int tick = 0;
            for (; tick < 3000 && context.computeOnClient(client -> scout.searching()); tick++) context.waitTick();
            var finds = context.computeOnClient(client -> scout.finds());
            String progress = context.computeOnClient(client -> scout.progress());
            context.runOnClient(client -> scout.stop());
            LOGGER.info("    search: {} in {} ticks, found {}", progress, tick, finds);
            float health = (float) value(client -> client.player.getHealth());
            if (finds.size() != 1 || Math.hypot(finds.getFirst().x() - stash.getX() - 11, finds.getFirst().z() - stash.getZ()) > 32) return "found " + finds + ", with twelve chests at " + stash;
            boolean saved = context.computeOnClient(client -> ClientServices.require(me.mrhakan.agalarhack.services.WaypointService.class).all().stream().anyMatch(waypoint -> waypoint.name().startsWith("stash")));
            return !saved ? "saved no waypoint" : tick >= 3000 ? "was still flying after three thousand ticks" : health < 16 ? "came down with " + health + " health" : null;
        });
        onServer(player -> player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY));
    }

    /** Pixels in the colour of diamonds, which neither stone nor sky nor grass has. */
    private static double cyan(java.nio.file.Path shot) {
        try {
            var image = javax.imageio.ImageIO.read(shot.toFile());
            int count = 0;
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                if (y > 60 && g > 150 && b > 150 && r < g - 50 && b - g < 25) count++;
            }
            return count;
        } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }

    // ---------------------------------------------------------------- player

    private void player() {
        check("AntiAfk", () -> set("AntiAfk", "interval", 5.0), () -> {
            float before = context.computeOnClient(client -> client.player.getYRot());
            context.waitTicks(112);
            float after = context.computeOnClient(client -> client.player.getYRot());
            int idle = context.computeOnClient(client -> ((AntiAfk) module("AntiAfk")).idleTicks());
            return before != after ? null : "did nothing in 112 ticks of standing still (idle for " + idle + ")";
        });

        check("AutoMine", () -> {
            set(0, 1, 2, Blocks.DIRT.defaultBlockState());
            context.getInput().lookAt(0, 0);
        }, () -> {
            until(180, () -> block(0, 1, 2).isAir());
            return block(0, 1, 2).isAir() ? null : "the block in front was still there after nine seconds";
        });
        require("AutoMine", !context.computeOnClient(client -> client.options.keyAttack.isDown()), "left the attack button held after switching off");

        check("ChestStealer", () -> {
            set(0, 0, 2, Blocks.CHEST.defaultBlockState());
            onServer(player -> {
                ChestBlockEntity chest = (ChestBlockEntity) player.level().getBlockEntity(base.offset(0, 0, 2));
                for (int slot = 0; slot < 6; slot++) chest.setItem(slot * 3, new ItemStack(Items.DIAMOND, 5));
                player.openMenu(chest);
            });
            context.waitTicks(3);
        }, () -> {
            until(120, () -> context.computeOnClient(client -> client.gui.screen() == null));
            int left = world.getServer().computeOnServer(server -> ((ChestBlockEntity) level().getBlockEntity(base.offset(0, 0, 2))).countItem(Items.DIAMOND));
            int taken = world.getServer().computeOnServer(server -> serverPlayer().getInventory().countItem(Items.DIAMOND));
            boolean open = context.computeOnClient(client -> client.gui.screen() != null);
            return left == 0 && taken == 30 && !open ? null : left + " diamonds left in the chest, " + taken + " of 30 taken, " + (open ? "still open" : "closed");
        });

        compare("FastBreak", () -> {
            onServer(player -> player.setGameMode(GameType.CREATIVE));
            box(0, 0, 0, 0, 24, 0, Blocks.DIRT);
            raise(25);
            context.getInput().lookAt(0, 90);
        }, () -> {
            double from = value(client -> client.player.getY());
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(50);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            return from - value(client -> client.player.getY());
        }, (off, on) -> on > off);

        compare("FastPlace", () -> {
            set("FastPlace", "delay", 0.0);
            give(Items.STONE, 64);
            box(-1, 0, 4, 1, 3, 4, Blocks.OBSIDIAN);
            context.getInput().lookAt(0, 0);
        }, () -> {
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(5);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(3);
            return world.getServer().computeOnServer(server -> 64.0 - serverPlayer().getInventory().countItem(Items.STONE));
        }, (off, on) -> on > off);

        check("MiddleClickFriend", () -> { }, () -> {
            FriendManager friends = ClientServices.require(FriendManager.class);
            boolean[] seen = new boolean[2];
            context.runOnClient(client -> {
                MiddleClickFriend module = (MiddleClickFriend) module("MiddleClickFriend");
                module.toggleFriend("SomeProbe");
                seen[0] = friends.isFriend("SomeProbe");
                module.toggleFriend("SomeProbe");
                seen[1] = friends.isFriend("SomeProbe");
            });
            return seen[0] && !seen[1] ? null : "added=" + seen[0] + " still a friend after the second click=" + seen[1];
        });

        armourAndWings();
        weaponInHand();
        keys();
    }

    private void armourAndWings() {
        guarded("AutoArmor leaves wings on, and what is cursed alone", () -> {
            reset();
            onServer(player -> {
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
                var cursed = new ItemStack(Items.NETHERITE_BOOTS);
                cursed.enchant(player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.BINDING_CURSE), 1);
                for (ItemStack stack : new ItemStack[] { new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS), cursed, new ItemStack(Items.IRON_BOOTS) }) player.addItem(stack);
            });
            settle();
            toggle("AutoArmor", true);
            // The boots come last, so by then it has had every chance to go for the wings.
            until(100, () -> worn(net.minecraft.world.entity.EquipmentSlot.FEET).is(Items.IRON_BOOTS));
            context.waitTicks(20);
            String with = worn(net.minecraft.world.entity.EquipmentSlot.CHEST) + ", " + worn(net.minecraft.world.entity.EquipmentSlot.LEGS) + ", " + worn(net.minecraft.world.entity.EquipmentSlot.FEET);
            onServer(player -> player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY));
            until(60, () -> worn(net.minecraft.world.entity.EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE));
            String without = worn(net.minecraft.world.entity.EquipmentSlot.CHEST).toString();
            toggle("AutoArmor", false);
            onServer(player -> { for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) player.setItemSlot(slot, ItemStack.EMPTY); });
            settle();
            LOGGER.info("    armour: {} with wings on, then {}", with, without);
            return with.equals("1 minecraft:elytra, 1 minecraft:iron_leggings, 1 minecraft:iron_boots") && without.equals("1 minecraft:iron_chestplate") ? null : "wore " + with + ", and without the wings " + without;
        });
    }

    private ItemStack worn(net.minecraft.world.entity.EquipmentSlot slot) { return context.computeOnClient(client -> client.player.getItemBySlot(slot).copy()); }
    private int selected() { return context.computeOnClient(client -> client.player.getInventory().getSelectedSlot()); }
    /** As the mouse wheel does it. */
    private void scrollTo(int slot) { context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot)); }

    private void weaponInHand() {
        guarded("AutoWeapon lets one eat in front of a monster", () -> {
            reset();
            give(Items.IRON_SWORD, 1);
            give(Items.BREAD, 8);
            onServer(player -> { player.getFoodData().setFoodLevel(8); player.getFoodData().setSaturation(0); });
            mob(2);
            scrollTo(1);
            toggle("AutoWeapon", true);
            until(20, () -> selected() == 0);
            if (selected() != 0) return "did not take the sword for the monster in front";
            scrollTo(1);
            context.waitTicks(3);
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            until(80, () -> context.computeOnClient(client -> client.player.getFoodData().getFoodLevel()) > 8);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            int food = context.computeOnClient(client -> client.player.getFoodData().getFoodLevel());
            until(40, () -> selected() == 0);
            int after = selected();
            toggle("AutoWeapon", false);
            LOGGER.info("    eating: food 8 to {}, then slot {}", food, after);
            return food <= 8 ? "the bread was taken out of the hand" : after != 0 ? "did not take the sword again afterwards" : null;
        });

        guarded("AutoWeapon leaves the hand alone in front of an animal until it is hit", () -> {
            reset();
            give(Items.IRON_SWORD, 1);
            give(Items.WHEAT, 8);
            onServer(player -> {
                var cow = EntityTypes.COW.create(player.level(), EntitySpawnReason.COMMAND);
                cow.snapTo(base.getX() + 0.5, base.getY(), base.getZ() + 2.5, 0, 0);
                cow.setNoAi(true);
                player.level().addFreshEntity(cow);
            });
            settle();
            scrollTo(1);
            context.getInput().lookAt(0, 20);
            context.waitTicks(3);
            if (!context.computeOnClient(client -> client.hitResult instanceof net.minecraft.world.phys.EntityHitResult)) return "the crosshair is not on the cow, so this shows nothing";
            toggle("AutoWeapon", true);
            context.waitTicks(20);
            int looked = selected();
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            until(20, () -> selected() == 0);
            int hit = selected();
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            toggle("AutoWeapon", false);
            LOGGER.info("    a cow: slot {} when looked at, {} when hit", looked, hit);
            return looked != 1 ? "took the wheat out of the hand" : hit != 0 ? "did not take the sword for the hit" : null;
        });
    }

    private void keys() {
        guarded("a module's key works while running with Ctrl or sneaking with Shift", () -> {
            reset();
            bind("AntiAfk", "key.keyboard.j", 0);
            StringBuilder said = new StringBuilder();
            for (int held : new int[] { InputConstants.KEY_LCONTROL, InputConstants.KEY_LSHIFT }) said.append(switched(held, "AntiAfk")).append(' ');
            // With another one on Ctrl+J, that is what Ctrl+J is for.
            bind("SessionTimer", "key.keyboard.j", 2);
            said.append(switched(InputConstants.KEY_LCONTROL, "AntiAfk")).append(' ').append(switched(InputConstants.KEY_LCONTROL, "SessionTimer")).append(' ');
            said.append(switched(InputConstants.KEY_LSHIFT, "AntiAfk")).append(' ').append(switched(InputConstants.KEY_LSHIFT, "SessionTimer"));
            for (String name : new String[] { "AntiAfk", "SessionTimer" }) { bind(name, "none", 0); toggle(name, false); }
            LOGGER.info("    J with Ctrl and with Shift: {}", said);
            return said.toString().equals("true true false true true false") ? null : "wanted true true false true true false, and it was " + said;
        });

        guarded("a chat macro that begins with a slash is a command", () -> {
            reset();
            // The one command everybody may use that shows who did what.
            chat("macro add j chat /me waves");
            context.waitTicks(3);
            List<String> heard = java.util.Collections.synchronizedList(new ArrayList<>());
            var listening = AgalarHackClient.EVENTS.subscribe(me.mrhakan.agalarhack.events.ClientEvents.ChatReceived.class, "game-test-macro", 0, event -> heard.add(event.message()));
            context.getInput().holdKeyFor(InputConstants.KEY_J, 3);
            until(40, () -> heard.stream().anyMatch(line -> line.contains("waves")));
            chat("macro remove j");
            listening.close();
            String said = heard.stream().filter(line -> line.contains("waves")).findFirst().orElse("nothing");
            LOGGER.info("    /me waves: {}", said);
            return said.startsWith("* ") && !said.contains("/me") ? null : "what everybody read was: " + said;
        });
    }

    private void bind(String name, String key, int modifiers) { set(name, "keybind", key); set(name, "keyModifiers", (double) modifiers); }

    /** Whether pressing J with that key held switches the module. */
    private boolean switched(int held, String name) {
        boolean before = context.computeOnClient(client -> module(name).isToggled());
        context.getInput().holdKey(held);
        context.waitTicks(2);
        context.getInput().holdKeyFor(InputConstants.KEY_J, 3);
        context.waitTicks(2);
        context.getInput().releaseKey(held);
        context.waitTicks(2);
        return context.computeOnClient(client -> module(name).isToggled()) != before;
    }

    // ---------------------------------------------------------------- world

    private void world() {
        check("AutoFarm", () -> {
            for (int x = -1; x <= 1; x++) {
                set(x, -1, 2, Blocks.FARMLAND.defaultBlockState());
                set(x, 0, 2, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
            }
            give(Items.WHEAT_SEEDS, 16);
        }, () -> {
            until(240, () -> { for (int x = -1; x <= 1; x++) if (!(block(x, 0, 2).getBlock() instanceof CropBlock crop) || crop.getAge(block(x, 0, 2)) != 0) return false; return true; });
            StringBuilder wrong = new StringBuilder();
            for (int x = -1; x <= 1; x++) {
                BlockState state = block(x, 0, 2);
                if (!(state.getBlock() instanceof CropBlock crop) || crop.getAge(state) != 0) wrong.append(' ').append(state);
            }
            return wrong.isEmpty() ? null : "expected three newly planted crops, found" + wrong;
        });

        check("AutoTorch", () -> {
            set("AutoTorch", "undergroundOnly", false);
            give(Items.TORCH, 8);
        }, () -> {
            until(60, () -> block(0, 0, 0).is(Blocks.TORCH));
            return block(0, 0, 0).is(Blocks.TORCH) ? null : "no torch at the player's feet, but " + block(0, 0, 0) + ", and the client has " + context.<String, RuntimeException>computeOnClient(client -> {
                BlockPos at = client.player.blockPosition();
                return client.level.getBlockState(at) + " at " + at.subtract(base).toShortString() + " on " + client.level.getBlockState(at.below()) + ", light " + client.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at)
                        + ", on the ground " + client.player.onGround() + ", slot " + client.player.getInventory().getSelectedSlot() + " with " + client.player.getMainHandItem() + ", screen " + client.gui.screen();
            });
        });

        check("Nuker", () -> {
            box(1, 0, -1, 2, 1, 1, Blocks.DIRT);
            set(-2, 0, 0, Blocks.CHEST.defaultBlockState());
            onServer(player -> player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SHOVEL)));
        }, () -> {
            until(240, () -> { int still = 0; for (int x = 1; x <= 2; x++) for (int y = 0; y <= 1; y++) for (int z = -1; z <= 1; z++) if (!block(x, y, z).isAir()) still++; return still <= 4; });
            int left = 0;
            for (int x = 1; x <= 2; x++) for (int y = 0; y <= 1; y++) for (int z = -1; z <= 1; z++) if (!block(x, y, z).isAir()) left++;
            if (!block(-2, 0, 0).is(Blocks.CHEST)) return "broke the chest it was told to leave";
            if (block(0, -1, 0).isAir()) return "dug below the player's feet";
            return left <= 4 ? null : left + " of 12 dirt blocks still there after twelve seconds";
        });

        compare("Scaffold", () -> {
            set(0, 9, 0, Blocks.STONE.defaultBlockState());
            give(Items.COBBLESTONE, 64);
            raise(10);
        }, () -> {
            double from = value(client -> client.player.getZ());
            walk(60, client -> 0);
            double height = value(client -> client.player.getY()) - base.getY();
            return height > 9.5 ? value(client -> client.player.getZ()) - from : -1;
        }, (off, on) -> off == -1 && on > 4);
    }

    // ---------------------------------------------------------------- render and chat

    private void render() {
        check("EffectTimers", () -> onServer(player -> player.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 1))), () -> {
            context.waitTicks(3);
            return hudLine("EffectTimers", "Speed 2 0:2");
        });
        check("ItemCounter", () -> give(Items.TOTEM_OF_UNDYING, 1), () -> {
            context.waitTicks(3);
            return hudLine("ItemCounter", "Totem of Undying 1");
        });

        check("Radar", () -> mob(10), () -> {
            context.waitTicks(3);
            List<Radar.Dot> dots = context.computeOnClient(client -> ((Radar) module("Radar")).dots());
            if (dots.size() != 1) return "expected one dot for one husk, got " + dots;
            // Ten blocks straight ahead, on a map that reaches 48 and has ahead at the top.
            Radar.Dot dot = dots.getFirst();
            return Math.abs(dot.x()) < 0.03 && Math.abs(dot.y() + 10 / 48.0) < 0.03 ? null : "the husk ahead was drawn at " + dot;
        });
        check("Keystrokes", () -> { }, () -> {
            context.getInput().holdKey(options -> options.keyUp);
            context.waitTicks(2);
            context.runOnClient(client -> module("Radar").setToggled(true, false));
            context.waitTicks(2);
            context.takeScreenshot("visual-new-hud");
            context.runOnClient(client -> module("Radar").setToggled(false, false));
            context.getInput().releaseKey(options -> options.keyUp);
            return context.computeOnClient(client -> module("Keystrokes").isToggled()) ? null : "switched itself off while drawing";
        });

        check("LogoutSpots", () -> { }, () -> {
            onServer(player -> {
                var probe = net.fabricmc.fabric.api.entity.FakePlayer.get(player.level(), new com.mojang.authlib.GameProfile(PROBE, "LogoutProbe"));
                probe.setPos(player.getX(), player.getY(), player.getZ() + 4);
                player.level().getServer().getPlayerList().broadcastAll(
                        net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(probe)));
                player.level().addNewPlayer(probe);
            });
            context.waitFor(client -> client.level.getPlayerByUUID(PROBE) != null, 100);
            context.waitTicks(3);
            if (!context.computeOnClient(client -> ((LogoutSpots) module("LogoutSpots")).spots().isEmpty())) return "marked a player who was still there";
            onServer(player -> {
                if (player.level().getPlayerByUUID(PROBE) instanceof ServerPlayer probe) player.level().removePlayerImmediately(probe, Entity.RemovalReason.DISCARDED);
                player.level().getServer().getPlayerList().broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(PROBE)));
            });
            context.waitTicks(10);
            context.takeScreenshot("visual-new-logout");
            List<LogoutSpots.Spot> spots = context.computeOnClient(client -> ((LogoutSpots) module("LogoutSpots")).spots());
            return spots.size() == 1 && spots.getFirst().name().equals("LogoutProbe")
                    && Math.abs(spots.getFirst().position().z - base.getZ() - 4.5) < 0.6 ? null : "spots after the logout: " + spots;
        });

        check("TntTimer", () -> onServer(player -> {
            PrimedTnt tnt = new PrimedTnt(player.level(), base.getX() + 0.5, base.getY(), base.getZ() + 4.5, null);
            tnt.setFuse(400);
            player.level().addFreshEntity(tnt);
        }), () -> {
            context.waitTicks(8);
            context.takeScreenshot("visual-new-tnt");
            List<Integer> fuses = context.computeOnClient(client -> ((TntTimer) module("TntTimer")).lit().stream().map(PrimedTnt::getFuse).toList());
            return fuses.size() == 1 && fuses.getFirst() > 300 && fuses.getFirst() < 400 ? null : "fuses seen: " + fuses;
        });

        check("NoWeather", () -> { }, () -> {
            onServer(player -> player.level().getServer().setWeatherParameters(0, 6000, true, false));
            context.waitTicks(130);
            double hidden = value(client -> client.level.getRainLevel(1));
            context.runOnClient(client -> module("NoWeather").setToggled(false, false));
            double back = value(client -> client.level.getRainLevel(1));
            onServer(player -> player.level().getServer().setWeatherParameters(6000, 0, false, false));
            return hidden == 0 && back > 0.5 ? null : "rain level " + hidden + " while hidden, " + back + " after switching off";
        });

        compare("Zoom", () -> set("Zoom", "hold", false), () -> {
            context.waitTicks(25);
            return value(client -> client.gameRenderer.mainCamera().getFov());
        }, (off, on) -> Math.abs(on * 4 - off) < 1.5);

        check("NameProtect", () -> { }, () -> {
            String name = context.computeOnClient(client -> client.player.getGameProfile().name());
            onServer(player -> player.sendSystemMessage(Component.literal("raspberry says hi to " + name + "!")));
            context.waitTicks(5);
            String drawn = context.computeOnClient(client -> {
                var line = ChatView.find(client, "raspberry says hi");
                return line == null ? "<nothing>" : line.getString();
            });
            return drawn.contains("hi to You!") && !drawn.contains(name) ? null : "chat drew \"" + drawn + "\"";
        });
    }

    // ---------------------------------------------------------------- what players found wrong

    private void mended() {
        check("AutoGapple", () -> {
            // The enchanted one is in the first slot, where it used to be taken from.
            give(Items.ENCHANTED_GOLDEN_APPLE, 1);
            give(Items.GOLDEN_APPLE, 3);
            onServer(player -> { player.setHealth(9); player.getFoodData().setFoodLevel(10); });
            settle();
        }, () -> {
            until(80, () -> carried(Items.GOLDEN_APPLE) + carried(Items.ENCHANTED_GOLDEN_APPLE) < 4);
            context.waitTicks(80);
            String left = carried(Items.GOLDEN_APPLE) + " golden and " + carried(Items.ENCHANTED_GOLDEN_APPLE) + " enchanted";
            LOGGER.info("    apples left of 3 and 1: {}", left);
            return left.equals("2 golden and 1 enchanted") ? null : "one golden apple was enough, and there are " + left + " left";
        });

        check("AutoEat", () -> {
            for (var item : new net.minecraft.world.item.Item[] { Items.ROTTEN_FLESH, Items.SPIDER_EYE, Items.CHORUS_FRUIT, Items.PUFFERFISH }) give(item, 4);
            onServer(player -> { player.getFoodData().setFoodLevel(6); player.getFoodData().setSaturation(0); });
            settle();
        }, () -> {
            context.waitTicks(80);
            int bad = carried(Items.ROTTEN_FLESH) + carried(Items.SPIDER_EYE) + carried(Items.CHORUS_FRUIT) + carried(Items.PUFFERFISH);
            give(Items.BREAD, 4);
            until(100, () -> carried(Items.BREAD) < 4);
            return bad != 16 ? "ate " + (16 - bad) + " of what does harm" : carried(Items.BREAD) == 4 ? "did not eat the bread" : null;
        });

        guarded("markers stay while the player walks", this::markersStay);
        guarded("a session goes on through a death and another dimension", this::sessionGoesOn);

        check("ChestStealer", () -> { }, this::stealsFromChestsOnly);

        check("AutoTool", () -> {
            set(0, 1, 2, Blocks.STONE.defaultBlockState());
            give(Items.DIAMOND_PICKAXE, 1);
            onServer(player -> {
                ItemStack quick = new ItemStack(Items.IRON_PICKAXE);
                quick.enchant(player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 5);
                player.addItem(quick);
            });
            settle();
            context.getInput().lookAt(0, 0);
        }, () -> {
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            until(5, () -> selected() == 1);
            int taken = selected();
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            return taken == 1 ? null : "dug with slot " + taken + " and not with the iron pickaxe that is four times as fast";
        });

        check("Nuker", () -> {
            box(1, 0, -1, 2, 1, 1, Blocks.DIRT);
            give(Items.DIAMOND_SWORD, 1);
            give(Items.DIAMOND_SHOVEL, 1);
        }, () -> {
            until(20, () -> selected() == 1);
            int taken = selected();
            toggle("Nuker", false);
            context.waitTicks(3);
            return taken != 1 ? "dug dirt with the sword" : selected() != 0 ? "did not give the sword back" : null;
        });

        check("Nametags", () -> set("Nametags", "hideVanillaTag", true), () -> {
            appear("TagProbe", 4);
            context.waitTicks(5);
            boolean without = vanillaTag();
            set("Nametags", "hideVanillaTag", false);
            context.runOnClient(client -> module("ESP").setToggled(true, false));
            context.waitTicks(5);
            boolean with = vanillaTag();
            context.getInput().lookAt(0, 0);
            context.waitTicks(3);
            context.takeScreenshot("mended-nametag-esp");
            context.runOnClient(client -> module("ESP").setToggled(false, false));
            vanish(true);
            return without ? "the game's own name tag was still there" : !with ? "the name tag is gone with the setting off" : null;
        });

        check("AntiAfk", () -> {
            set("AntiAfk", "interval", 5.0);
            set("AntiAfk", "jump", false);
            box(-1, -2, -1, 1, -1, 1, Blocks.OBSIDIAN);
            context.getInput().lookAt(0, 90);
        }, () -> {
            float start = context.computeOnClient(client -> client.player.getYRot());
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(112);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            float digging = context.computeOnClient(client -> client.player.getYRot()) - start;
            context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false)));
            for (int i = 0; i < 12; i++) { press(InputConstants.KEY_A, 1); context.waitTicks(9); }
            context.runOnClient(client -> client.gui.setScreen(null));
            float writing = context.computeOnClient(client -> client.player.getYRot()) - start;
            context.waitTicks(105);
            float once = context.computeOnClient(client -> client.player.getYRot()) - start;
            context.waitTicks(100);
            float twice = context.computeOnClient(client -> client.player.getYRot()) - start;
            set("AntiAfk", "jump", true);
            LOGGER.info("    turned {} while digging, {} while writing, {} the first time alone and {} the second", digging, writing, once, twice);
            return digging != 0 ? "turned while the player was digging" : writing != 0 ? "turned while the player was writing"
                    : Math.abs(once) != 12 || twice != 0 ? "turned by " + once + " and then stood at " + twice + ", where one way and back was wanted" : null;
        });

        guarded("ChatMentions knows who speaks", this::mentions);

        check("InventoryMove", () -> { }, () -> {
            context.runOnClient(client -> {
                client.player.getRecipeBook().setOpen(net.minecraft.world.inventory.RecipeBookType.CRAFTING, true);
                client.gui.setScreen(new InventoryScreen(client.player));
            });
            context.waitTicks(3);
            // The key for the chat puts one into the search.
            press(InputConstants.KEY_T, 1);
            context.waitTicks(2);
            boolean typing = context.computeOnClient(client -> client.gui.screen().isInputCaptured());
            double start = value(client -> client.player.getZ());
            context.getInput().holdKeyFor(options -> options.keyUp, 20);
            double moved = value(client -> client.player.getZ()) - start;
            context.runOnClient(client -> {
                client.player.closeContainer();
                client.player.getRecipeBook().setOpen(net.minecraft.world.inventory.RecipeBookType.CRAFTING, false);
            });
            return !typing ? "the search does not have the keys, so this shows nothing" : Math.abs(moved) > 0.05 ? "walked " + format(moved) + " blocks while something was typed" : null;
        });

        check("Flight", () -> { }, () -> {
            context.waitTicks(3);
            onServer(player -> player.setGameMode(GameType.CREATIVE));
            settle();
            toggle("Flight", false);
            boolean creative = context.computeOnClient(client -> client.player.getAbilities().mayfly);
            toggle("Flight", true);
            context.waitTicks(3);
            onServer(player -> player.setGameMode(GameType.SURVIVAL));
            settle();
            toggle("Flight", false);
            boolean survival = context.computeOnClient(client -> client.player.getAbilities().mayfly || client.player.getAbilities().flying);
            return !creative ? "took away the flying of creative mode" : survival ? "left the flying of creative mode behind in survival" : null;
        });

        for (String held : new String[] { "", "SafeWalk" }) check("Step", () -> {
            box(-1, 0, -2, 1, 0, 0, Blocks.STONE);
            raise(1);
            set("Step", "height", 1.0);
            if (!held.isEmpty()) toggle(held, true);
        }, () -> {
            context.waitTicks(5);
            if (held.isEmpty()) context.getInput().holdKey(options -> options.keyShift);
            walk(50, client -> 0);
            context.getInput().releaseKey(options -> options.keyShift);
            double height = value(client -> client.player.getY()) - base.getY(), far = value(client -> client.player.getZ()) - base.getZ() - 0.5;
            if (!held.isEmpty()) toggle(held, false);
            LOGGER.info("    at the edge with Step and {}: {} high, {} further", held.isEmpty() ? "Shift" : held, format(height), format(far));
            return height < 0.99 ? "dropped off the edge" : far < 0.4 ? "did not get to the edge, so this shows nothing" : null;
        });

        check("CrystalAura", () -> {
            arena(true);
            mob(5);
            give(Items.END_CRYSTAL, 32);
            set("CrystalAura", "maxSelfDamage", 12.0);
            set("CrystalAura", "rotation", "CLIENT");
        }, () -> {
            int tick = 0;
            while (tick++ < 100 && fight(1) > 0) { }
            int used = 32 - carried(Items.END_CRYSTAL);
            set("CrystalAura", "rotation", "NONE");
            LOGGER.info("    CrystalAura, turning to everything: {} ticks and {} crystals", tick, used);
            // Turning to the next place instead of the crystal that stands there, it filled the floor with them first.
            return tick > 100 ? "did not get the husk in a hundred ticks" : used > 6 ? "put down " + used + " crystals before it hit any" : null;
        });

        guarded("PlayerAlerts tells of leaving alone", () -> {
            reset();
            set("PlayerAlerts", "enter", false);
            set("PlayerAlerts", "leave", true);
            toggle("Notifications", true);
            toggle("PlayerAlerts", true);
            appear("AlertProbe", 4);
            context.waitTicks(3);
            boolean came = said("entered visual range");
            vanish(true);
            context.waitTicks(5);
            boolean left = said("left visual range: AlertProbe");
            toggle("PlayerAlerts", false);
            set("PlayerAlerts", "enter", true);
            set("PlayerAlerts", "leave", false);
            return came ? "told of somebody coming" : !left ? "did not tell of somebody leaving" : null;
        });

        set("Sprint", "omni", true);
        compare("Sprint", () -> { }, () -> {
            double from = value(client -> client.player.getX());
            context.getInput().holdKeyFor(options -> options.keyLeft, 30);
            return Math.abs(value(client -> client.player.getX()) - from);
        }, (off, on) -> on > off * 1.2);
        set("Sprint", "omni", false);

        compare("FastClimb", () -> {
            box(0, 0, 1, 0, 14, 1, Blocks.STONE);
            onServer(player -> {
                for (int y = 0; y <= 14; y++) player.level().setBlock(base.offset(0, y, 0), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
            });
            raise(12);
            context.getInput().lookAt(0, 80);
        }, () -> fall(30), (off, on) -> on > off * 1.4 && on < 10);

        check("CombatHistory", () -> set("CombatHistory", "entries", 1.0), () -> {
            for (var type : List.of(EntityTypes.HUSK, EntityTypes.COW)) {
                onServer(player -> {
                    var mob = type.create(player.level(), EntitySpawnReason.COMMAND);
                    mob.snapTo(base.getX() + 0.5, base.getY(), base.getZ() + 3.5, 0, 0);
                    mob.setNoAi(true);
                    player.level().addFreshEntity(mob);
                });
                settle();
                context.runOnClient(client -> {
                    for (Entity entity : client.level.entitiesForRendering()) if (entity.getType() == type) AgalarHackClient.TARGET_TRACKER.set((LivingEntity) entity);
                });
                context.waitTicks(3);
            }
            List<String> one = context.computeOnClient(client -> ((HudInfoProvider) module("CombatHistory")).getHudLines().stream().map(line -> line.text()).toList());
            set("CombatHistory", "entries", 8.0);
            context.waitTicks(2);
            List<String> all = context.computeOnClient(client -> ((HudInfoProvider) module("CombatHistory")).getHudLines().stream().map(line -> line.text()).toList());
            LOGGER.info("    fights: {} and {}", one, all);
            return one.size() == 1 && all.size() == 2 && all.getFirst().startsWith("Cow 10 HP") && all.getLast().startsWith("Husk 20 HP") ? null : "showed " + one + ", and " + all + " with room for eight";
        });
    }

    private boolean said(String fragment) {
        return context.computeOnClient(client -> ClientServices.require(me.mrhakan.agalarhack.services.NotificationService.class).visible().stream().anyMatch(notice -> notice.text().contains(fragment)));
    }

    /** Whether the game would write the probe's name over their head by itself. */
    private boolean vanillaTag() {
        return context.computeOnClient(client -> {
            var probe = client.level.getPlayerByUUID(PROBE);
            return client.getEntityRenderDispatcher().getRenderer(probe).createRenderState(probe, 1).nameTag != null;
        });
    }

    /** Somebody else in the world, in the list of players as well. */
    private void appear(String name, int ahead) {
        onServer(player -> {
            var probe = net.fabricmc.fabric.api.entity.FakePlayer.get(player.level(), new com.mojang.authlib.GameProfile(PROBE, name));
            probe.setPos(player.getX(), player.getY(), player.getZ() + ahead);
            player.level().getServer().getPlayerList().broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(probe)));
            player.level().addNewPlayer(probe);
        });
        context.waitFor(client -> client.level.getPlayerByUUID(PROBE) != null, 100);
        context.waitTicks(3);
    }

    /** @param out out of the list of players as well, which is what sets a logout apart from walking away */
    private void vanish(boolean out) {
        onServer(player -> {
            if (player.level().getPlayerByUUID(PROBE) instanceof ServerPlayer probe) player.level().removePlayerImmediately(probe, Entity.RemovalReason.DISCARDED);
            if (out) player.level().getServer().getPlayerList().broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(PROBE)));
        });
        settle();
    }

    private String markersStay() {
        reset();
        // An ore, a hole in obsidian and the dark under a roof, all of them beside the way.
        box(3, 0, 3, 3, 0, 3, Blocks.DIAMOND_ORE);
        box(-5, 0, 3, -3, 0, 5, Blocks.OBSIDIAN);
        box(-4, 0, 4, -4, 0, 4, Blocks.AIR);
        box(4, 3, 4, 6, 3, 8, Blocks.STONE);
        onServer(player -> player.level().getServer().clockManager().setTotalTicks(player.level().registryAccess().getOrThrow(net.minecraft.world.clock.WorldClocks.OVERWORLD), 18000));
        settle();
        Map<String, java.util.function.Supplier<Integer>> found = new LinkedHashMap<>();
        found.put("BlockESP", () -> ((me.mrhakan.agalarhack.module.render.BlockESP) module("BlockESP")).getMatches().size());
        found.put("HoleESP", () -> ((me.mrhakan.agalarhack.module.render.HoleESP) module("HoleESP")).results().size());
        found.put("SpawnESP", () -> ((me.mrhakan.agalarhack.module.render.SpawnESP) module("SpawnESP")).results().size());
        Map<String, Integer> least = new LinkedHashMap<>();
        found.keySet().forEach(name -> toggle(name, true));
        until(200, () -> context.computeOnClient(client -> found.values().stream().allMatch(count -> count.get() > 0)));
        context.waitTicks(40);
        found.forEach((name, count) -> least.put(name, context.computeOnClient(client -> count.get())));
        Map<String, Integer> before = Map.copyOf(least);
        context.getInput().holdKey(options -> options.keyUp);
        for (int tick = 0; tick < 50; tick++) {
            context.waitTick();
            found.forEach((name, count) -> least.merge(name, context.computeOnClient(client -> count.get()), Math::min));
        }
        context.getInput().releaseKey(options -> options.keyUp);
        // And a block set beside them, which used to do the same to two of them.
        for (int tick = 0; tick < 10; tick++) {
            if (tick == 2) onServer(player -> player.level().setBlockAndUpdate(base.offset(0, 0, -5), Blocks.STONE.defaultBlockState()));
            context.waitTick();
            found.forEach((name, count) -> least.merge(name, context.computeOnClient(client -> count.get()), Math::min));
        }
        double walked = value(client -> client.player.getZ()) - base.getZ();
        found.keySet().forEach(name -> toggle(name, false));
        LOGGER.info("    markers before {} and at the least {} over {} blocks", before, least, format(walked));
        if (walked < 7) return "walked only " + format(walked) + " blocks, so this shows nothing";
        List<String> gone = least.entrySet().stream().filter(entry -> before.get(entry.getKey()) == 0 || entry.getValue() < Math.min(before.get(entry.getKey()), entry.getKey().equals("SpawnESP") ? 100 : 1)).map(entry -> entry.getKey() + " from " + before.get(entry.getKey()) + " to " + entry.getValue()).toList();
        return gone.isEmpty() ? null : "markers went out on the way: " + gone;
    }

    private String sessionGoesOn() {
        reset();
        set("SessionTimer", "showSeconds", true);
        for (String name : new String[] { "SessionTimer", "Breadcrumbs", "LogoutSpots" }) toggle(name, true);
        appear("LogoutProbe", 4);
        vanish(true);
        walk(30, client -> 0);
        long since = System.nanoTime();
        while (System.nanoTime() - since < 4_000_000_000L) context.waitTicks(5);
        int points = crumbs();
        StringBuilder wrong = new StringBuilder();
        BlockPos home = base;
        dimension(net.minecraft.world.level.Level.END, new BlockPos(400, 90, 400));
        int there = crumbs();
        dimension(net.minecraft.world.level.Level.OVERWORLD, home);
        if (there >= points) wrong.append(" the End had the overworld's trail,");
        stillThere("after the End", points, wrong);
        onServer(player -> player.kill(player.level()));
        context.waitFor(client -> !client.player.isAlive(), 100);
        context.waitTicks(3);
        context.runOnClient(client -> client.player.respawn());
        context.waitFor(client -> client.player != null && client.player.isAlive(), 200);
        onServer(player -> player.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5));
        settle();
        stillThere("after a death", points, wrong);
        boolean apart = context.computeOnClient(client -> ((me.mrhakan.agalarhack.module.render.Breadcrumbs) module("Breadcrumbs")).points().stream().filter(me.mrhakan.agalarhack.services.BreadcrumbTrail.Point::apart).count() >= 2);
        if (!apart) wrong.append(" a line goes from the place of the death to the place of the return,");
        for (String name : new String[] { "SessionTimer", "Breadcrumbs", "LogoutSpots" }) toggle(name, false);
        set("SessionTimer", "showSeconds", false);
        return wrong.isEmpty() ? null : wrong.toString().trim();
    }

    private void dimension(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> where, BlockPos to) {
        onServer(player -> {
            ServerLevel level = player.level().getServer().getLevel(where);
            level.setBlockAndUpdate(to.below(), Blocks.OBSIDIAN.defaultBlockState());
            player.teleportTo(level, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
        });
        context.waitFor(client -> client.level != null && client.level.dimension() == where && client.player != null && client.player.isAlive(), 600);
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
    }

    private int crumbs() { return context.computeOnClient(client -> ((me.mrhakan.agalarhack.module.render.Breadcrumbs) module("Breadcrumbs")).points().size()); }

    private void stillThere(String when, int points, StringBuilder wrong) {
        String clock = context.computeOnClient(client -> ((HudInfoProvider) module("SessionTimer")).getHudLines().getFirst().text());
        int spots = context.computeOnClient(client -> ((LogoutSpots) module("LogoutSpots")).spots().size()), now = crumbs();
        LOGGER.info("    {}: {}, {} points of {} and {} spots", when, clock, now, points, spots);
        if (clock.matches("Session: 00:00:0[0-3]")) wrong.append(' ').append(when).append(" the clock said ").append(clock).append(',');
        if (now < points) wrong.append(' ').append(when).append(" only ").append(now).append(" of ").append(points).append(" points of the trail were left,");
        if (spots != 1) wrong.append(' ').append(when).append(" there were ").append(spots).append(" spots,");
    }

    private String stealsFromChestsOnly() {
        // A menu of a server is a chest that stands nowhere, under a name of its own.
        var menu = new net.minecraft.world.SimpleContainer(27);
        onServer(player -> {
            for (int slot = 0; slot < 5; slot++) menu.setItem(slot * 2, new ItemStack(Items.DIAMOND));
            player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, who) -> net.minecraft.world.inventory.ChestMenu.threeRows(id, inventory, menu), Component.literal("Choose a game")));
        });
        settle();
        context.waitTicks(40);
        int left = world.getServer().computeOnServer(server -> menu.countItem(Items.DIAMOND));
        boolean open = context.computeOnClient(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>);
        context.runOnClient(client -> client.player.closeContainer());
        settle();
        if (left != 5 || !open) return "took " + (5 - left) + " things out of a server's menu" + (open ? "" : " and closed it");

        // A chest that somebody has named on an anvil, looked into.
        set(0, 0, 2, Blocks.CHEST.defaultBlockState());
        onServer(player -> {
            ChestBlockEntity chest = (ChestBlockEntity) player.level().getBlockEntity(base.offset(0, 0, 2));
            chest.applyComponents(net.minecraft.core.component.DataComponentMap.EMPTY, net.minecraft.core.component.DataComponentPatch.builder().set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Loot")).build());
            for (int slot = 0; slot < 4; slot++) chest.setItem(slot, new ItemStack(Items.DIAMOND, 64));
            // Room for two of the four.
            for (int slot = 0; slot < 34; slot++) player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        });
        settle();
        context.getInput().lookAt(base.offset(0, 0, 2));
        context.waitTicks(2);
        onServer(player -> player.openMenu((ChestBlockEntity) player.level().getBlockEntity(base.offset(0, 0, 2))));
        settle();
        String title = context.computeOnClient(client -> client.gui.screen() == null ? "nothing" : client.gui.screen().getTitle().getString());
        until(40, () -> carried(Items.DIAMOND) == 128);
        context.waitTicks(15);
        int taken = carried(Items.DIAMOND);
        open = context.computeOnClient(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>);
        // With room again it goes on, and closes what is empty then.
        onServer(player -> { for (int slot = 0; slot < 4; slot++) player.getInventory().setItem(slot, ItemStack.EMPTY); });
        until(60, () -> context.computeOnClient(client -> client.gui.screen() == null));
        boolean closed = context.computeOnClient(client -> client.gui.screen() == null);
        int all = carried(Items.DIAMOND);
        LOGGER.info("    a chest called {}: {} taken, {}, then {} and {}", title, taken, open ? "open" : "closed", all, closed ? "closed" : "open");
        return !title.equals("Loot") ? "the chest was called " + title + ", so this shows nothing" : taken != 128 ? "took " + taken + " diamonds where 128 have room" : !open ? "closed a chest with two stacks in it"
                : all != 256 || !closed ? "had " + all + " of 256 diamonds with room for all, and the chest was " + (closed ? "closed" : "open") : null;
    }

    private String mentions() {
        reset();
        // Another test in the group leaves it at a keyword and nothing else.
        set("ChatMentions", "ownName", true);
        set("ChatMentions", "keywords", "");
        set("ChatMentions", "sound", false);
        set("ChatMentions", "cooldown", 0.0);
        toggle("Notifications", true);
        toggle("ChatMentions", true);
        appear("MentionProbe", 4);
        String me = context.computeOnClient(client -> client.player.getGameProfile().name());
        Map<String, Boolean> lines = new LinkedHashMap<>();
        lines.put("[VIP] " + me + " \u00bb hi all", false);
        lines.put("[12:30] [Owner] " + me + ": hi all", false);
        lines.put(me + " joined the game", false);
        lines.put("Teleported " + me + " to MentionProbe", false);
        lines.put("[VIP] MentionProbe \u00bb come here, " + me, true);
        StringBuilder wrong = new StringBuilder();
        lines.forEach((line, wanted) -> {
            context.runOnClient(client -> ClientServices.require(me.mrhakan.agalarhack.services.NotificationService.class).clear());
            onServer(player -> player.sendSystemMessage(Component.literal(line)));
            settle();
            if (said("mentioned in chat") != wanted) wrong.append(wanted ? " not told of \"" : " told of \"").append(line).append("\",");
        });
        toggle("ChatMentions", false);
        vanish(true);
        return wrong.isEmpty() ? null : wrong.toString().trim();
    }

    // ---------------------------------------------------------------- commands

    private void typed() {
        guarded("names with spaces", () -> {
            reset();
            var waypoints = context.computeOnClient(client -> ClientServices.require(me.mrhakan.agalarhack.services.WaypointService.class));
            var navigator = context.computeOnClient(client -> ClientServices.require(me.mrhakan.agalarhack.services.nav.Navigator.class));
            String name = context.computeOnClient(client -> {
                int x = client.player.getBlockX(), y = client.player.getBlockY(), z = client.player.getBlockZ() + 12;
                String death = me.mrhakan.agalarhack.services.DeathWaypoints.nameFor(x, y, z);
                waypoints.add(me.mrhakan.agalarhack.services.Waypoint.of(death, x, y, z, "minecraft:overworld"));
                return death;
            });
            chat("goto " + name);
            boolean going = context.computeOnClient(client -> navigator.active());
            chat("goto stop");
            chat("waypoint color " + name + " 00ff00");
            chat("waypoint hide " + name);
            var changed = context.computeOnClient(client -> waypoints.find(name, "minecraft:overworld").orElseThrow());
            chat("waypoint remove " + name);
            boolean gone = context.computeOnClient(client -> waypoints.find(name, "minecraft:overworld").isEmpty());
            return !going ? ".goto " + name + " did not set off" : changed.visible() || changed.color() != 0xFF00FF00 ? "could not be hidden and coloured: " + changed : !gone ? ".waypoint remove " + name + " did not" : null;
        });

        guarded("a text setting of several words", () -> {
            reset();
            chat("set ChatMentions keywords raid, come here ,base");
            String set = context.computeOnClient(client -> module("ChatMentions").getStringSetting("keywords", ""));
            chat("set Step height 1.5 2");
            double height = context.computeOnClient(client -> module("Step").getNumberSetting("height", 0));
            context.runOnClient(client -> module("ChatMentions").settings.setSetting("keywords", ""));
            return !set.equals("raid, come here ,base") ? "kept \"" + set + "\"" : height == 1.5 ? "took the first of two numbers" : null;
        });

        guarded("a schematic with a space in its name", () -> {
            reset();
            var builder = context.computeOnClient(client -> ClientServices.require(me.mrhakan.agalarhack.services.builder.Builder.class));
            StringBuilder wrong = new StringBuilder();
            context.runOnClient(client -> {
                try {
                    var folder = me.mrhakan.agalarhack.commands.impl.Build.folder();
                    java.nio.file.Files.createDirectories(folder);
                    var root = new net.minecraft.nbt.CompoundTag();
                    var size = new net.minecraft.nbt.ListTag();
                    for (int i = 0; i < 3; i++) size.add(net.minecraft.nbt.IntTag.valueOf(1));
                    root.put("size", size);
                    var state = new net.minecraft.nbt.CompoundTag();
                    state.putString("Name", "minecraft:stone");
                    var palette = new net.minecraft.nbt.ListTag();
                    palette.add(state);
                    root.put("palette", palette);
                    var block = new net.minecraft.nbt.CompoundTag();
                    block.put("pos", new net.minecraft.nbt.ListTag());
                    for (int i = 0; i < 3; i++) block.getListOrEmpty("pos").add(net.minecraft.nbt.IntTag.valueOf(0));
                    block.putInt("state", 0);
                    var blocks = new net.minecraft.nbt.ListTag();
                    blocks.add(block);
                    root.put("blocks", blocks);
                    net.minecraft.nbt.NbtIo.writeCompressed(root, folder.resolve("my little house.nbt"));
                } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
            });
            for (String typed : new String[] { "my little house", "My little house.nbt 5 70 5", "my little house 1 2 3 90", "my little house 180" }) {
                context.runOnClient(client -> builder.unload());
                chat("build " + typed);
                if (!context.computeOnClient(client -> builder.site() != null && builder.site().name.equals("my little house"))) wrong.append(" .build ").append(typed);
            }
            context.runOnClient(client -> builder.unload());
            return wrong.isEmpty() ? null : "not loaded:" + wrong;
        });

        guarded("dots are not a command", () -> {
            reset();
            List<String> heard = java.util.Collections.synchronizedList(new ArrayList<>());
            var listening = AgalarHackClient.EVENTS.subscribe(me.mrhakan.agalarhack.events.ClientEvents.ChatReceived.class, "game-test-dots", 0, event -> heard.add(event.message()));
            for (String line : new String[] { "...", "... goto bed", ".5 stacks", ".nonsense 1 2", "..goto 100 200", ".. goto 100 200", ". goto stop", ".)" }) context.runOnClient(client -> client.player.connection.sendChat(line));
            settle();
            until(20, () -> heard.stream().anyMatch(line -> line.endsWith(" .)")));
            listening.close();
            // What the client itself says to the player is heard as well.
            List<String> said = heard.stream().filter(line -> line.startsWith("<")).map(line -> line.substring(line.indexOf('>') + 2)).toList();
            LOGGER.info("    reached the chat: {}", said);
            return said.equals(List.of("...", "... goto bed", ".5 stacks", ".)")) ? null : "reached the chat: " + said;
        });
    }

    // ---------------------------------------------------------------- running a scenario

    private interface Measure { double run(); }
    private interface Verdict { boolean good(double off, double on); }
    private interface Check { String run(); }

    /** Measures the same thing twice, in the same place, with the module off and then on. */
    private void compare(String name, Runnable prepare, Measure measure, Verdict verdict) {
        guarded(name, () -> {
            reset();
            prepare.run();
            context.waitTicks(2);
            double off = measure.run();
            reset();
            prepare.run();
            toggle(name, true);
            context.waitTicks(2);
            double on = measure.run();
            LOGGER.info("    {}: {} off, {} on", name, format(off), format(on));
            if (!context.computeOnClient(client -> module(name).isToggled())) return "switched itself off";
            return verdict.good(off, on) ? null : format(off) + " with it off, " + format(on) + " with it on";
        });
    }

    private void check(String name, Runnable prepare, Check check) {
        guarded(name, () -> {
            reset();
            prepare.run();
            toggle(name, true);
            return check.run();
        });
    }

    private void guarded(String name, Check check) {
        String reason;
        try {
            reason = check.run();
        } catch (RuntimeException | AssertionError failure) {
            reason = failure.toString();
        }
        if (context.computeOnClient(client -> AgalarHackClient.moduleManager.getModule(name) != null)) toggle(name, false);
        for (int button : new int[] { InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOUSE_BUTTON_RIGHT }) context.getInput().releaseMouse(button);
        context.waitTicks(1);
        if (reason == null) passed.add(name);
        else failures.put(name, reason);
    }

    private void require(String name, boolean condition, String otherwise) { if (!condition) failures.put(name, otherwise); }

    /** An empty flat place, a survival player on it with full health, nothing in hand and nothing in the way. */
    private void reset() {
        context.runOnClient(client -> client.gui.setScreen(null));
        onServer(player -> {
            ServerLevel level = player.level();
            List<Entity> present = new ArrayList<>();
            level.getAllEntities().forEach(present::add);
            for (Entity entity : present) if (!(entity instanceof ServerPlayer)) entity.discard();
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, 0, -6), base.offset(6, 26, 14))) {
                if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // A bed sets fire to the grass further out than that, and what burns there gives light for minutes.
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-20, -1, -20), base.offset(20, 8, 28))) {
                if (level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, -1, -6), base.offset(6, -1, 14))) {
                if (!level.getBlockState(pos).is(Blocks.GRASS_BLOCK)) level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setSelectedSlot(0);
            player.removeAllEffects();
            player.setHealth(20);
            player.getFoodData().setFoodLevel(20);
            player.fallDistance = 0;
            player.setDeltaMovement(0, 0, 0);
            player.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        });
        settle();
        context.runOnClient(client -> {
            client.player.setDeltaMovement(0, 0, 0);
            client.player.getInventory().setSelectedSlot(0);
        });
        context.getInput().lookAt(0, 0);
        context.waitTicks(3);
    }

    /** For what a module does in its own time. A fixed number of ticks is right until the day the machine is busy. */
    private void until(int most, java.util.function.BooleanSupplier done) {
        for (int tick = 0; tick < most && !done.getAsBoolean(); tick++) context.waitTick();
    }

    private void settle() {
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(3);
    }

    // ---------------------------------------------------------------- what a scenario is made of

    private void onServer(java.util.function.Consumer<ServerPlayer> action) { world.getServer().runOnServer(server -> action.accept(serverPlayer())); }
    private ServerPlayer serverPlayer() { return world.getConnection().getServerPlayer(); }
    private ServerLevel level() { return serverPlayer().level(); }

    private void set(int x, int y, int z, BlockState state) {
        onServer(player -> player.level().setBlock(base.offset(x, y, z), state, Block.UPDATE_CLIENTS));
        settle();
    }

    private void box(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        onServer(player -> {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(x0, y0, z0), base.offset(x1, y1, z1))) {
                player.level().setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        });
        settle();
    }

    private BlockState block(int x, int y, int z) { return world.getServer().computeOnServer(server -> level().getBlockState(base.offset(x, y, z))); }

    private void raise(int height) {
        onServer(player -> player.teleportTo(base.getX() + 0.5, base.getY() + height, base.getZ() + 0.5));
        settle();
    }

    private void give(net.minecraft.world.item.Item item, int count) {
        onServer(player -> player.addItem(new ItemStack(item, count)));
        settle();
    }

    private void mob(int ahead) {
        onServer(player -> {
            // A husk, because daylight sets a zombie on fire and the burning would be counted as hits.
            husk(player.level(), base.offset(0, 0, ahead));
        });
        settle();
    }

    /**
     * Made rather than spawned. The game rolls dice for a spawned one: one in twenty is small, and a few of
     * those come riding on a chicken, which is another height to be walled in and another target to hit.
     */
    private static void husk(ServerLevel level, BlockPos where) {
        Mob husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.snapTo(where.getX() + 0.5, where.getY(), where.getZ() + 0.5, 0, 0);
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
    }

    private void press(int key, int ticks) { context.getInput().holdKeyFor(key, ticks); }

    /** The highest point reached above the start, with something done partway. */
    private double highest(int before, Runnable action, int after) {
        double[] top = { value(client -> client.player.getY()) };
        for (int tick = 0; tick < before; tick++) sample(top);
        action.run();
        for (int tick = 0; tick < after; tick++) sample(top);
        return top[0] - base.getY();
    }

    private void sample(double[] top) {
        top[0] = Math.max(top[0], value(client -> client.player.getY()));
        context.waitTick();
    }

    private double fall(int ticks) {
        double from = value(client -> client.player.getY());
        context.waitTicks(ticks);
        return from - value(client -> client.player.getY());
    }

    /** Walks forward and adds up something each tick. */
    private double walk(int ticks, ToDoubleFunction<Minecraft> each) {
        double total = 0;
        context.getInput().holdKey(options -> options.keyUp);
        for (int tick = 0; tick < ticks; tick++) {
            context.waitTick();
            total += value(each);
        }
        context.getInput().releaseKey(options -> options.keyUp);
        return total;
    }

    private double value(ToDoubleFunction<Minecraft> reading) { return context.computeOnClient(client -> reading.applyAsDouble(client)); }

    private String hudLine(String module, String wanted) {
        List<String> lines = context.computeOnClient(client -> ((HudInfoProvider) module(module)).getHudLines().stream().map(line -> line.text()).toList());
        return lines.stream().anyMatch(line -> line.startsWith(wanted)) ? null : "wanted a line starting \"" + wanted + "\", drew " + lines;
    }

    private void toggle(String name, boolean on) { context.runOnClient(client -> module(name).setToggled(on, false)); }

    private void set(String name, String setting, Object value) { context.runOnClient(client -> module(name).settings.setSetting(setting, value)); }

    private static Module module(String name) { return AgalarHackClient.moduleManager.getModule(name); }

    private static String format(double value) { return String.format(Locale.ROOT, "%.2f", value); }
}
