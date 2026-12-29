package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;
import me.mrhakan.agalarhack.services.PlayerInputOverrides.Key;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whether the navigator knows what is going to happen: its picture of the player's body against the real
 * one, falls it says will hurt this much against how much they do, and dangers that have to be seen coming.
 * And whether it moves its view and fells its trees the way people do.
 */
public final class ForesightGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int LENGTH = 40, WIDTH = 9, DEPTH = 26, HEIGHT = 16;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private BlockPos base;
    private final Map<String, String> failures = new LinkedHashMap<>();
    private final List<String> passed = new ArrayList<>();
    /** Yaw, pitch and place of the player in every tick of the last journey. */
    private final List<double[]> trail = new ArrayList<>();

    private interface Check { String run(); }

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(true).create()) {
            world = opened;
            world.getConnection().waitForChunksRender();
            onServer(player -> {
                var server = player.level().getServer();
                server.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, server);
                server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
                server.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
                server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            });
            BlockPos spawn = context.computeOnClient(client -> client.player.blockPosition());
            base = new BlockPos(spawn.getX() + 8, 100, spawn.getZ() + 8);
            Map<String, Runnable> parts = new LinkedHashMap<>();
            parts.put("body", this::body);
            parts.put("falls", this::falls);
            parts.put("ground", this::ground);
            parts.put("dangers", this::dangers);
            parts.put("people", this::people);
            String only = System.getProperty("agalarhack.courses", "");
            parts.forEach((name, part) -> { if (only.isEmpty() || only.contains(name)) part.run(); });
        }
        LOGGER.info("Foresight courses passed ({}): {}", passed.size(), String.join(", ", passed));
        if (!failures.isEmpty()) {
            StringBuilder report = new StringBuilder("Foresight: " + failures.size() + " courses failed");
            failures.forEach((name, reason) -> report.append("\n  ").append(name).append(": ").append(reason));
            throw new AssertionError(report.toString());
        }
    }

    // ---------------------------------------------------------------- the body in thought and the real one

    private void body() {
        Runnable flat = () -> { };
        twin("walks", flat, 30, tick -> List.of(Key.FORWARD));
        twin("runs", flat, 30, tick -> List.of(Key.FORWARD, Key.SPRINT));
        twin("hops along", flat, 40, tick -> List.of(Key.FORWARD, Key.SPRINT, Key.JUMP));
        twin("goes aslant", flat, 30, tick -> List.of(Key.FORWARD, Key.LEFT, Key.SPRINT));
        twin("walks backwards, then crouches", flat, 40, tick -> tick < 8 ? List.of(Key.FORWARD) : tick < 20 ? List.of(Key.BACKWARD) : List.of(Key.SNEAK, Key.RIGHT));
        twin("runs into a wall", () -> box(5, 1, -WIDTH, 5, 3, WIDTH, Blocks.STONE), 30, tick -> List.of(Key.FORWARD, Key.SPRINT));
        twin("goes up stairs", () -> { for (int i = 0; i < 5; i++) for (int z = -3; z <= 3; z++) set(4 + i, 1 + i, z, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST)); }, 40, tick -> List.of(Key.FORWARD));
        twin("slides on ice", () -> box(3, 0, -WIDTH, 20, 0, WIDTH, Blocks.ICE), 40, tick -> tick < 25 ? List.of(Key.FORWARD, Key.SPRINT) : List.of());
        twin("wades through soul sand", () -> box(3, 0, -WIDTH, 20, 0, WIDTH, Blocks.SOUL_SAND), 40, tick -> List.of(Key.FORWARD));
        twin("runs off a cliff", () -> { box(4, -DEPTH, -WIDTH, LENGTH, 0, WIDTH, Blocks.AIR); box(4, -6, -WIDTH, LENGTH, -6, WIDTH, Blocks.HAY_BLOCK); }, 45, tick -> List.of(Key.FORWARD, Key.SPRINT));
        twin("stops at an edge", () -> box(4, -DEPTH, -WIDTH, LENGTH, 0, WIDTH, Blocks.AIR), 60, tick -> List.of(Key.FORWARD, Key.SNEAK));
    }

    /** Lets the player and the body in thought do the same thing, and compares where they are after every tick. */
    private void twin(String name, Runnable build, int ticks, java.util.function.IntFunction<List<Key>> keys) {
        guarded(name, () -> {
            reset();
            build.run();
            settle();
            context.getInput().lookAt(-90, 0);
            context.waitTicks(3);
            Body[] thought = new Body[1];
            context.runOnClient(client -> thought[0] = navigator().body(navigator().look()));
            double worst = 0;
            int when = 0;
            String parted = "never";
            for (int tick = 0; tick < ticks; tick++) {
                List<Key> held = keys.apply(tick);
                context.runOnClient(client -> { for (Key key : held) PlayerInputOverrides.hold(key); });
                context.waitTick();
                thought[0].tick(new Body.Keys(-90, held.contains(Key.FORWARD) ? 1 : held.contains(Key.BACKWARD) ? -1 : 0, held.contains(Key.LEFT) ? 1 : held.contains(Key.RIGHT) ? -1 : 0,
                        held.contains(Key.JUMP), held.contains(Key.SNEAK), held.contains(Key.SPRINT)));
                double off = context.computeOnClient(client -> client.player.position().distanceTo(new net.minecraft.world.phys.Vec3(thought[0].x, thought[0].y, thought[0].z)));
                if (off > 1e-3 && parted.equals("never")) parted = String.format(Locale.ROOT, "in tick %d, thought %.4f %.4f moving %.4f, %s", tick, thought[0].x - base.getX(), thought[0].y - base.getY(), thought[0].vx, where());
                if (off > worst) { worst = off; when = tick; }
            }
            LOGGER.info("    {}: never more than {} apart, in tick {}; they parted {}", name, String.format(Locale.ROOT, "%.4f", worst), when, parted);
            return worst < 0.12 ? null : String.format(Locale.ROOT, "%.3f blocks apart in tick %d, thought %.3f %.3f %.3f, %s", worst, when, thought[0].x - base.getX(), thought[0].y - base.getY(), thought[0].z - base.getZ(), where());
        });
    }

    // ---------------------------------------------------------------- how much a fall hurts

    private void falls() {
        record Landing(String name, BlockState on, int cushion) { }
        for (Landing one : List.of(new Landing("stone", Blocks.STONE.defaultBlockState(), 0), new Landing("hay", Blocks.HAY_BLOCK.defaultBlockState(), Terrain.SOFT),
                new Landing("slime", Blocks.SLIME_BLOCK.defaultBlockState(), Terrain.BOUNCY), new Landing("honey", Blocks.HONEY_BLOCK.defaultBlockState(), Terrain.SOFT)))
            for (int deep : new int[] { 3, 4, 7, 14 }) guarded("falls " + deep + " onto " + one.name(), () -> {
                reset();
                box(-3, 1, -3, 3, 1, 3, Blocks.AIR);
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) set(x, 0, z, one.on());
                onServer(player -> player.teleportTo(base.getX() + 0.5, base.getY() + 1 + deep, base.getZ() + 0.5));
                double expected = context.computeOnClient(client -> navigator().harm().fall(deep, Terrain.FULL | one.cushion()));
                float health = lowest(40);
                return Math.abs(20 - health - expected) < 0.01 ? null : "took " + (20 - health) + " and was going to take " + expected;
            });
        // Boots that take most of it, and a potion that takes some.
        guarded("falls fourteen in good boots", () -> {
            reset();
            onServer(player -> {
                var enchantments = player.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
                ItemStack boots = new ItemStack(Items.IRON_BOOTS);
                boots.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FEATHER_FALLING), 4);
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, boots);
            });
            context.waitTicks(5);
            onServer(player -> player.teleportTo(base.getX() + 0.5, base.getY() + 15, base.getZ() + 0.5));
            double expected = context.computeOnClient(client -> navigator().harm().fall(14, Terrain.FULL));
            float health = lowest(40);
            onServer(player -> player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, ItemStack.EMPTY));
            return Math.abs(20 - health - expected) < 0.05 && expected < 7 ? null : "took " + (20 - health) + " and was going to take " + expected;
        });
    }

    /** The least health there was in the next so many ticks. On a full stomach some of it is back in no time. */
    private float lowest(int ticks) {
        float least = 20;
        for (int i = 0; i < ticks; i++) { context.waitTick(); least = Math.min(least, world.getServer().<Float, RuntimeException>computeOnServer(server -> serverPlayer().getHealth())); }
        return least;
    }

    // ---------------------------------------------------------------- ground that hurts

    private void ground() {
        for (int up = -2; up <= 1; up++) {
            int high = up;
            course("leaps a gap of two " + (up == 0 ? "level" : up > 0 ? "and up one" : "and down " + -up), 200, () -> {
                box(8, -DEPTH, -WIDTH, LENGTH, 0, WIDTH, Blocks.AIR);
                box(10, high, -WIDTH, 20, high, WIDTH, Blocks.BEDROCK);
            }, () -> to(15, 1 + high, 0), 0);
        }
        for (int up : new int[] { 5, 8 }) {
            int high = up;
            course("gets down from " + high + " up on ledges of its own", 60 + 25 * high, () -> {
                box(-2, 1, -2, 2, high, 2, Blocks.STONE_BRICKS);
                onServer(player -> { player.addItem(new ItemStack(Items.DIRT, 8)); player.teleportTo(base.getX() + 0.5, base.getY() + high + 1, base.getZ() + 0.5); });
            }, () -> to(10, 1, 0), 0);
        }
        course("crosses magma crouching", 420, () -> { box(5, 0, -WIDTH - 1, 9, 0, WIDTH + 1, Blocks.MAGMA_BLOCK); walls(); }, () -> to(14, 1, 0), 0);
        course("jumps down onto hay", 260, () -> {
            box(6, -DEPTH, -WIDTH, LENGTH, 0, WIDTH, Blocks.AIR);
            box(6, -9, -WIDTH, 16, -9, WIDTH, Blocks.BEDROCK);
            box(6, -8, -1, 7, -8, 1, Blocks.HAY_BLOCK);
        }, () -> to(12, -8, 0), 1);
        // From five places, because one way through may be clear of everything by luck.
        for (int start = -2; start <= 2; start++) { int from = start; course("keeps clear of cactus, roses and thorns from " + start, 420, () -> {
            // Slalom posts, each with room to pass on either side.
            for (int i = 0; i < 5; i++) for (int z = -WIDTH; z <= WIDTH; z += 3) {
                Block post = switch ((i + z + WIDTH) % 3) { case 0 -> Blocks.CACTUS; case 1 -> Blocks.SWEET_BERRY_BUSH; default -> Blocks.WITHER_ROSE; };
                set(5 + i * 4, 0, z + i % 3, (post == Blocks.CACTUS ? Blocks.SAND : Blocks.DIRT).defaultBlockState());
                set(5 + i * 4, 1, z + i % 3, post == Blocks.SWEET_BERRY_BUSH ? post.defaultBlockState().setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 3) : post.defaultBlockState());
            }
            onServer(player -> player.teleportTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + from + 0.5));
        }, () -> to(28, 1, -from), 0); }
        guarded("steps on no trap", () -> {
            reset();
            for (int z = -WIDTH; z <= WIDTH; z++) if (z != 6) {
                set(8, 1, z, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
                set(14, 0, z, Blocks.SCULK_SHRIEKER.defaultBlockState());
                set(20, 0, z, Blocks.BRITTLE_ICE.defaultBlockState());
            }
            settle();
            context.waitTicks(5);
            context.runOnClient(client -> navigator().go("test", to(28, 1, 0)));
            List<String> trodden = new ArrayList<>();
            int tick = 0;
            for (; tick < 300 && context.computeOnClient(client -> navigator().active()); tick++) {
                context.waitTick();
                BlockPos at = context.computeOnClient(client -> client.player.onGround() ? BlockPos.containing(client.player.getX(), client.player.getY() + 0.01, client.player.getZ()) : null);
                if (at == null) continue;
                String on = context.computeOnClient(client -> client.level.getBlockState(at).is(Blocks.STONE_PRESSURE_PLATE) ? "a plate" : client.level.getBlockState(at.below()).is(Blocks.SCULK_SHRIEKER) ? "a shrieker"
                        : client.level.getBlockState(at.below()).is(Blocks.BRITTLE_ICE) ? "thin ice" : null);
                if (on != null) trodden.add(on);
            }
            Navigator.State state = context.computeOnClient(client -> navigator().state());
            context.runOnClient(client -> navigator().stop());
            LOGGER.info("    steps on no trap: {} in {} ticks, trod on {}", state, tick, trodden);
            return state == Navigator.State.ARRIVED && trodden.isEmpty() ? null : state + ", trod on " + trodden;
        });
        course("walks a beam over nothing", 420, () -> {
            box(5, -DEPTH, -WIDTH, 25, 0, WIDTH, Blocks.AIR);
            for (int i = 0; i <= 20; i++) set(5 + i, 0, i / 4 % 2 == 0 ? i % 4 : 4 - i % 4, Blocks.BEDROCK.defaultBlockState());
            for (int i = 0; i <= 20; i++) set(5 + i, 0, Math.max(0, (i / 4 % 2 == 0 ? i % 4 : 4 - i % 4) - 1), Blocks.BEDROCK.defaultBlockState());
        }, () -> to(30, 1, 0), 0);
        course("runs on ice beside a drop", 320, () -> {
            box(4, -DEPTH, -WIDTH, 28, 0, WIDTH, Blocks.AIR);
            box(4, 0, 0, 15, 0, 1, Blocks.PACKED_ICE);
            box(15, 0, 0, 16, 0, 8, Blocks.PACKED_ICE);
            box(16, 0, 7, 28, 0, 8, Blocks.PACKED_ICE);
        }, () -> to(32, 1, 5), 0);
        // Half a block from the edge. Lava lets go of twelve hundredths of a block in three ticks and kills in fifty.
        course("gets out of lava and puts itself out", 400, () -> {
            box(6, 0, 3, 10, 0, 7, Blocks.LAVA);
            box(6, -1, 3, 10, -1, 7, Blocks.BEDROCK);
            box(14, 0, 3, 16, 0, 7, Blocks.WATER);
            box(14, -1, 3, 16, -1, 7, Blocks.BEDROCK);
        }, () -> to(30, 1, 0), 16, tick -> { if (tick == 10) onServer(player -> player.teleportTo(base.getX() + 10.2, base.getY() + 0.3, base.getZ() + 5.5)); });
    }

    // ---------------------------------------------------------------- dangers that move

    private void dangers() {
        guarded("gets away from a creeper", () -> {
            float[] left = new float[2];
            for (int moves = 0; moves < 2; moves++) {
                reset();
                onServer(player -> EntityTypes.CREEPER.spawn(player.level(), base.offset(3, 1, 0), EntitySpawnReason.COMMAND).ignite());
                if (moves == 1) context.runOnClient(client -> navigator().go("test", to(30, 1, 0)));
                left[moves] = lowest(60);
                context.runOnClient(client -> navigator().stop());
            }
            LOGGER.info("    gets away from a creeper: {} health left, and {} standing still", left[1], left[0]);
            return left[0] > 10 ? "it hardly hurt somebody standing still, which proves nothing: " + left[0] : left[1] >= 17 ? null : "was left with " + left[1];
        });
        guarded("runs from a creeper, and not off the cliff behind", () -> {
            reset();
            // A ledge three wide with the creeper at the open end of it.
            box(-6, -DEPTH, -WIDTH - 1, LENGTH, 0, WIDTH + 1, Blocks.AIR);
            box(-3, 0, -1, 9, 0, 1, Blocks.BEDROCK);
            onServer(player -> EntityTypes.CREEPER.spawn(player.level(), base.offset(4, 1, 0), EntitySpawnReason.COMMAND).ignite());
            settle();
            context.runOnClient(client -> navigator().go("test", to(9, 1, 0)));
            double lowest = 9;
            // Up to the blast and no further. What that does to somebody on a ledge is another matter.
            for (int tick = 0; tick < 22; tick++) { context.waitTick(); lowest = Math.min(lowest, context.computeOnClient(client -> client.player.getY() - base.getY())); }
            double x = context.computeOnClient(client -> client.player.getX() - base.getX());
            context.runOnClient(client -> navigator().stop());
            LOGGER.info("    runs from a creeper on a ledge: never below {}, at {} in the end", lowest, String.format(Locale.ROOT, "%.1f", x));
            return lowest < 0.9 ? "went over the edge, down to " + lowest : x > -1 ? "did not get away from it, at " + x : null;
        });
        guarded("runs from lit dynamite in the way", () -> {
            reset();
            context.runOnClient(client -> navigator().go("test", to(30, 1, 0)));
            context.waitTicks(10);
            onServer(player -> {
                var tnt = EntityTypes.TNT.spawn(player.level(), base.offset(8, 1, 0), EntitySpawnReason.COMMAND);
                tnt.setFuse(50);
            });
            float health = lowest(80);
            double x = context.computeOnClient(client -> client.player.getX() - base.getX());
            context.runOnClient(client -> navigator().stop());
            LOGGER.info("    runs from lit dynamite: {} health left, at {}", health, Math.round(x));
            if (x < 1.5) return "never got going, at " + x;
            return health >= 18 ? null : "was left with " + health;
        });
        guarded("steps out of the way of arrows", () -> {
            int hit = 0;
            // The first two at somebody who stands still, to see that they are well aimed.
            for (int turn = -2; turn < 8; turn++) {
                reset();
                if (turn >= 0) context.runOnClient(client -> navigator().go("test", to(30, 1, 0)));
                context.waitTicks(4);
                // From fourteen blocks ahead, as a skeleton shoots. Going towards it only means it comes sooner.
                onServer(player -> {
                    var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(player.level(), player.getX() + 14, player.getY() + 1.8, player.getZ(), new ItemStack(Items.ARROW), null);
                    arrow.shoot(-1, 0.083, 0, 1.6F, 0);
                    player.level().addFreshEntity(arrow);
                });
                boolean hurt = lowest(30) < 20;
                double x = context.computeOnClient(client -> client.player.getX() - base.getX());
                context.runOnClient(client -> navigator().stop());
                if (turn < 0 && !hurt) return "the arrow misses somebody who stands still, which proves nothing";
                if (turn >= 0 && x < 1.5) return "never got going, at " + x;
                if (turn >= 0 && hurt) hit++;
            }
            LOGGER.info("    steps out of the way of arrows: hit by {} of 8", hit);
            return hit <= 1 ? null : "was hit by " + hit + " of 8";
        });
        course("puts itself out", 500, () -> {
            box(4, 0, 4, 6, 0, 6, Blocks.WATER);
            box(4, -1, 4, 6, -1, 6, Blocks.BEDROCK);
            onServer(player -> player.igniteForSeconds(12));
        }, () -> to(25, 1, 0), 5);
        course("goes round a zombie that comes at it", 400, () -> onServer(player -> {
            var zombie = EntityTypes.ZOMBIE.spawn(player.level(), base.offset(15, 1, 0), EntitySpawnReason.COMMAND);
            zombie.setBaby(false);
        }), () -> to(32, 1, 0), 6);
        // Not being hit is luck as well. How much room it is given is not: five blocks, and half of that when nobody looks out for it on the run.
        guarded("gives a zombie a wide berth", () -> {
            double sum = 0;
            int runs = 5;
            for (int i = 0; i < runs; i++) {
                reset();
                onServer(player -> EntityTypes.ZOMBIE.spawn(player.level(), base.offset(15, 1, 0), EntitySpawnReason.COMMAND).setBaby(false));
                settle();
                context.waitTicks(5);
                Goal there = to(32, 1, 0);
                context.runOnClient(client -> navigator().go("test", there));
                double nearest = 99;
                for (int tick = 0; tick < 400 && context.computeOnClient(client -> navigator().active()); tick++) {
                    nearest = Math.min(nearest, context.computeOnClient(client -> {
                        double least = 99;
                        for (var entity : client.level.entitiesForRendering()) if (entity.getType() == EntityTypes.ZOMBIE) least = Math.min(least, entity.distanceTo(client.player));
                        return least;
                    }));
                    context.waitTick();
                }
                sum += nearest;
            }
            LOGGER.info("    a zombie got as near as {} blocks on average", String.format(Locale.ROOT, "%.2f", sum / runs));
            return sum / runs > 3.6 ? null : "went past it at " + sum / runs + " blocks";
        });
    }

    // ---------------------------------------------------------------- like a person

    private void people() {
        course("turns its view like a person", 320, () -> {
            for (int i = 0; i < 4; i++) box(6 + i * 6, 1, i % 2 == 0 ? -WIDTH : -WIDTH + 4, 6 + i * 6, 3, i % 2 == 0 ? WIDTH - 4 : WIDTH, Blocks.STONE_BRICKS);
        }, () -> to(32, 1, 0), 0);
        guarded("never snaps its view", () -> {
            double fastest = 0, jerk = 0, before = 0;
            int still = 0;
            for (int i = 1; i < trail.size(); i++) {
                double turned = Math.hypot(net.minecraft.util.Mth.wrapDegrees(trail.get(i)[0] - trail.get(i - 1)[0]), trail.get(i)[1] - trail.get(i - 1)[1]);
                fastest = Math.max(fastest, turned);
                jerk = Math.max(jerk, turned - before);
                before = turned;
                if (turned < 0.05) still++;
            }
            LOGGER.info("    its view: {} degrees a tick at the most, still for {} of {} ticks", String.format(Locale.ROOT, "%.1f", fastest), still, trail.size());
            return fastest > 45 ? "turned " + fastest + " degrees in a tick" : jerk > 25 ? "went off with a jerk of " + jerk : still < trail.size() / 6 ? "was still for only " + still + " of " + trail.size() + " ticks" : null;
        });
        guarded("digs what shows no more than a sliver", () -> {
            for (int turn = 0; turn < 8; turn++) {
                reset();
                // Through a hole in a wall, up at a block of which a quarter shows.
                box(2, 1, -WIDTH, 2, 6, WIDTH, Blocks.BEDROCK);
                box(2, 2, 0, 2, 2, 0, Blocks.AIR);
                set(4, 3, 0, Blocks.HAY_BLOCK.defaultBlockState());
                onServer(player -> player.teleportTo(base.getX() + 1.5, base.getY() + 1, base.getZ() + 0.5));
                settle();
                context.waitTicks(5);
                context.runOnClient(client -> harvester().start("test", state -> state.is(Blocks.HAY_BLOCK), stack -> false, 1));
                int tick = 0;
                while (tick++ < 160 && context.computeOnClient(client -> harvester().active())) context.waitTick();
                String how = context.computeOnClient(client -> harvester().describe());
                int dug = context.computeOnClient(client -> harvester().dug());
                context.runOnClient(client -> harvester().stop());
                if (dug < 1) return "left it in turn " + turn + ": " + how;
            }
            return null;
        });
        quickly();
        for (int tall : new int[] { 4, 6 }) guarded("fells a tree of " + tall + " from the bottom up", () -> {
            reset();
            box(8, 1, 2, 8, tall, 2, Blocks.OAK_LOG);
            box(7, tall, 1, 9, tall + 1, 3, Blocks.OAK_LEAVES);
            box(8, 1, 2, 8, tall, 2, Blocks.OAK_LOG);
            settle();
            context.waitTicks(10);
            context.runOnClient(client -> harvester().start("test", state -> state.is(BlockTags.OVERWORLD_NATURAL_LOGS), stack -> stack.is(Items.OAK_LOG), tall));
            List<Integer> order = new ArrayList<>();
            boolean crouched = false, underneath = false;
            double near = 99, fastest = 0;
            float yaw = Float.NaN, pitch = 0;
            int tick = 0;
            for (; tick < 1000 && context.computeOnClient(client -> harvester().active()); tick++) {
                context.waitTick();
                float[] view = context.computeOnClient(client -> new float[] { client.player.getYRot(), client.player.getXRot() });
                if (!Float.isNaN(yaw)) fastest = Math.max(fastest, Math.hypot(net.minecraft.util.Mth.wrapDegrees(view[0] - yaw), view[1] - pitch));
                yaw = view[0];
                pitch = view[1];
                boolean low = context.computeOnClient(client -> client.player.isShiftKeyDown());
                double away = context.computeOnClient(client -> Math.hypot(client.player.getX() - base.getX() - 8.5, client.player.getZ() - base.getZ() - 2.5));
                for (int y = 1; y <= tall; y++) {
                    int up = y;
                    if (order.contains(y) || !context.computeOnClient(client -> client.level.getBlockState(base.offset(8, up, 2)).isAir())) continue;
                    if (order.isEmpty()) near = away;
                    if (y == 1 && low) crouched = true;
                    if (y > 2 && away < 0.6 && view[1] < -50) underneath = true;
                    order.add(y);
                }
            }
            int carried = world.getServer().computeOnServer(server -> serverPlayer().getInventory().countItem(Items.OAK_LOG));
            context.runOnClient(client -> harvester().stop());
            LOGGER.info("    fells a tree of {}: order {}, first from {} away, crouched {}, underneath {}, {} degrees a tick at the most, {} logs in {} ticks", tall, order, String.format(Locale.ROOT, "%.1f", near), crouched, underneath, Math.round(fastest), carried, tick);
            if (carried < tall) return "has " + carried + " of " + tall + " logs after " + tick + " ticks, order " + order + ", " + context.<String, RuntimeException>computeOnClient(client -> harvester().describe());
            for (int i = 0; i < order.size(); i++) if (order.get(i) != i + 1) return "took them in the order " + order;
            return !crouched ? "did not crouch for the lowest" : near > 2.4 ? "began from " + near + " blocks away" : !underneath ? "never stood where the trunk was and looked up" : fastest > 50.5 ? "turned " + fastest + " degrees in a tick" : null;
        });
    }

    /** With {@code natural} off it has to work as it always has. */
    private void quickly() {
        var pathfinder = (me.mrhakan.agalarhack.module.movement.Pathfinder) me.mrhakan.agalarhack.AgalarHackClient.moduleManager.getModule("Pathfinder");
        context.runOnClient(client -> pathfinder.settings.setSetting("natural", false));
        try {
            course("finds its way with natural off", 260, () -> {
                for (int i = 0; i < 3; i++) box(6 + i * 6, 1, i % 2 == 0 ? -WIDTH : -WIDTH + 4, 6 + i * 6, 3, i % 2 == 0 ? WIDTH - 4 : WIDTH, Blocks.STONE_BRICKS);
            }, () -> to(24, 1, 0), 0);
            guarded("fells a tree with natural off", () -> {
                reset();
                box(8, 1, 2, 8, 5, 2, Blocks.OAK_LOG);
                settle();
                context.waitTicks(10);
                context.runOnClient(client -> harvester().start("test", state -> state.is(BlockTags.OVERWORLD_NATURAL_LOGS), stack -> stack.is(Items.OAK_LOG), 5));
                int tick = 0;
                while (tick++ < 900 && context.computeOnClient(client -> harvester().active())) context.waitTick();
                int carried = world.getServer().computeOnServer(server -> serverPlayer().getInventory().countItem(Items.OAK_LOG));
                context.runOnClient(client -> harvester().stop());
                LOGGER.info("    fells a tree with natural off: {} logs in {} ticks", carried, tick);
                return carried == 5 ? null : carried + " of 5 logs after " + tick + " ticks";
            });
        } finally {
            context.runOnClient(client -> pathfinder.settings.setSetting("natural", true));
        }
    }

    // ---------------------------------------------------------------- running a course

    private void course(String name, int budget, Runnable build, java.util.function.Supplier<Goal> goal, double most) { course(name, budget, build, goal, most, tick -> { }); }

    /** @param most how much health it may cost */
    private void course(String name, int budget, Runnable build, java.util.function.Supplier<Goal> goal, double most, java.util.function.IntConsumer during) {
        guarded(name, () -> {
            reset();
            build.run();
            settle();
            context.waitTicks(5);
            Goal to = goal.get();
            context.runOnClient(client -> navigator().go("test", to));
            Navigator.State state = Navigator.State.SEARCHING;
            StringBuilder went = new StringBuilder();
            trail.clear();
            float least = 20;
            int tick = 0;
            for (; tick < budget; tick++) {
                during.accept(tick);
                context.waitTick();
                trail.add(context.computeOnClient(client -> new double[] { client.player.getYRot(), client.player.getXRot(), client.player.getX(), client.player.getZ() }));
                float health = world.getServer().<Float, RuntimeException>computeOnServer(server -> serverPlayer().getHealth());
                if (health < least) went.append(" [hurt by ").append(world.getServer().<String, RuntimeException>computeOnServer(server -> serverPlayer().getLastDamageSource() == null ? "?" : serverPlayer().getLastDamageSource().getMsgId())).append(' ').append(where()).append(']');
                least = Math.min(least, health);
                state = context.computeOnClient(client -> navigator().state());
                if (state == Navigator.State.ARRIVED || state == Navigator.State.FAILED) break;
                if (tick % (most > 0 ? 8 : 20) == 0) went.append(' ').append(where()).append(nearby()).append(';');
            }
            String now = where(), problem = context.computeOnClient(client -> navigator().problem() + ", feared " + navigator().feared());
            context.runOnClient(client -> navigator().stop());
            LOGGER.info("    {}: {} in {} ticks, {} health at the least{}", name, state, tick, least, least < 20 ? "; on the way:" + went : "");
            if (state != Navigator.State.ARRIVED) return state + " (" + problem + ") after " + tick + " ticks, " + now + "; on the way:" + went;
            return least >= 20 - most ? null : "was down to " + least + " health; on the way:" + went;
        });
    }

    /** So that there is no going round what is in the middle. */
    private void walls() { box(3, 1, -WIDTH - 1, 12, 4, -WIDTH - 1, Blocks.BEDROCK); box(3, 1, WIDTH + 1, 12, 4, WIDTH + 1, Blocks.BEDROCK); }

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

    /** Where the nearest monster is, if there is one. */
    private String nearby() {
        return context.computeOnClient(client -> {
            for (Entity entity : client.level.entitiesForRendering()) if (entity instanceof net.minecraft.world.entity.monster.Enemy)
                return String.format(Locale.ROOT, " (%s at %.1f %.1f)", entity.getType().getDescription().getString(), entity.getX() - base.getX(), entity.getZ() - base.getZ());
            return "";
        });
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
        // Dead on the client, nothing would move any more, and nothing after this would mean anything.
        if (context.computeOnClient(client -> client.player.isDeadOrDying())) {
            context.runOnClient(client -> client.player.respawn());
            context.waitFor(client -> client.player != null && client.player.isAlive() && !client.player.isDeadOrDying(), 200);
            settle();
        }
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

    /** Without telling the neighbours, so that cactus stands on anything and lava stays put. */
    private static void put(ServerLevel level, BlockPos pos, BlockState state) { level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }
    private void set(int x, int y, int z, BlockState state) { onServer(player -> put(player.level(), base.offset(x, y, z), state)); }
    private void box(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        onServer(player -> { for (BlockPos pos : BlockPos.betweenClosed(base.offset(x0, y0, z0), base.offset(x1, y1, z1))) put(player.level(), pos, block.defaultBlockState()); });
    }

    private static Navigator navigator() { return ClientServices.require(Navigator.class); }
    private static Harvester harvester() { return ClientServices.require(Harvester.class); }
}
