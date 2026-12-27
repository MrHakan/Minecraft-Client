package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import me.mrhakan.agalarhack.likeness.Crowd;
import me.mrhakan.agalarhack.likeness.Habit;
import me.mrhakan.agalarhack.likeness.Twice;
import me.mrhakan.agalarhack.likeness.Walk;
import me.mrhakan.agalarhack.services.ClientServices;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whether the navigator walks like one of the people whose walking was recorded: the same round twice, and others, over country nobody
 * made for it, held against {@link Crowd}.
 *
 * <p>The limits come from how far people are from each other, and people miss one or two of them as well. So it fails when a
 * habit is further off than that of anybody recorded, or when more of them are over their limit at once than people have. Either is a
 * finding about the navigator: it goes into {@link #FOUND} and into docs/HUMAN_PLAY.md, and the limits stay what they are.
 */
public final class LikenessGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int LEG = 110, VIEW = 6, ROUNDS = 6, STRIDE = 96;

    /** In what the navigator is known not to be like anybody yet. {@code LikenessTest} says when the strokes are put right, because there chance has no say in it. This list may only ever get shorter. */
    private static final Set<Habit> FOUND = EnumSet.noneOf(Habit.class);

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        int before = context.computeOnClient(client -> client.options.renderDistance().get());
        context.runOnClient(client -> client.options.renderDistance().set(VIEW));
        try (TestSingleplayerContext opened = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(LikenessGameTest::ordinary).create()) {
            world = opened;
            context.waitFor(client -> loadedAround(client, 3), 6000);
            onServer(player -> {
                var server = player.level().getServer();
                server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().clearContent();
            });
            context.waitTicks(20);
            BlockPos start = inland();
            if (System.getProperty("agalarhack.likeness", "").equals("twice")) { oneWay(start); return; }
            List<List<Walk.Tick>> rounds = new ArrayList<>(List.of(round(start, LEG, LEG), round(start, LEG, LEG)));
            // The first two are the same way. After that somewhere else each time, until there is as much walking as the limits are for.
            for (int more = 0; more < ROUNDS - 2 && walked(rounds) < Crowd.TICKS; more++) rounds.add(round(start, more < 2 ? -LEG : LEG, more == 0 || more == 3 ? LEG : -LEG));
            verdict(rounds);
        } finally {
            context.runOnClient(client -> client.options.renderDistance().set(before));
        }
    }

    /** With {@code -Dagalarhack.likeness=twice}: the same round four times, each against each other, and nothing asserted. */
    private void oneWay(BlockPos start) {
        List<List<Walk.Tick>> rounds = new ArrayList<>();
        for (int i = 0; i < 4; i++) rounds.add(round(start, LEG, LEG));
        List<Double> all = new ArrayList<>();
        for (int i = 0; i < rounds.size(); i++) for (int j = i + 1; j < rounds.size(); j++) all.addAll(Twice.gaps(rounds.get(i), rounds.get(j)));
        double[] apart = all.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        LOGGER.info("TWICE {} legs in common of about {}, {} blocks apart in the middle, {} to {} for half of them; {} ticks a round", apart.length, 6 * 3 * LEG / 12,
                String.format(Locale.ROOT, "%.2f", apart[apart.length / 2]), String.format(Locale.ROOT, "%.2f", apart[apart.length / 4]), String.format(Locale.ROOT, "%.2f", apart[apart.length * 3 / 4]),
                rounds.stream().mapToInt(List::size).sum() / rounds.size());
        for (Crowd.Score score : Crowd.recorded().compare(Habit.of(rounds.stream().flatMap(round -> Walk.stretches(round).stream()).toList()))) LOGGER.info("  {}", score);
    }

    private static int walked(List<List<Walk.Tick>> rounds) { return rounds.stream().flatMap(round -> Walk.stretches(round).stream()).mapToInt(List::size).sum(); }

    /** The nearest place with nothing but dry land as far as the rounds go. Most of this world is water, and swimming is no walking. */
    private BlockPos inland() {
        BlockPos found = world.getServer().computeOnServer(server -> {
            ServerLevel level = server.overworld();
            for (int ring = 0; ring <= 60; ring++) for (int x = -ring; x <= ring; x++) for (int z = -ring; z <= ring; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != ring || !dry(level, x * STRIDE, z * STRIDE)) continue;
                // Until there is a chunk its ground is at the bottom of the world.
                level.getChunk(x * STRIDE >> 4, z * STRIDE >> 4);
                return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x * STRIDE, 0, z * STRIDE));
            }
            return null;
        });
        if (found == null) throw new AssertionError("There is no dry land of that size in this world");
        LOGGER.info("Walking about at {}, in {}", found.toShortString(), world.getServer().computeOnServer(server -> server.overworld().getBiome(found).unwrapKey().map(Object::toString).orElse("?")));
        return found;
    }

    private static boolean dry(ServerLevel level, int x, int z) {
        for (int dx = -LEG - 16; dx <= LEG + 16; dx += 18) for (int dz = -LEG - 16; dz <= LEG + 16; dz += 18) {
            var biome = level.getUncachedBiome(x + dx, 64, z + dz);
            if (!(biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS) || biome.is(Biomes.FOREST) || biome.is(Biomes.FLOWER_FOREST) || biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.SAVANNA) || biome.is(Biomes.MEADOW) || biome.is(Biomes.TAIGA))) return false;
        }
        return true;
    }

    private void verdict(List<List<Walk.Tick>> rounds) {
        List<List<Walk.Tick>> walks = rounds.stream().flatMap(round -> Walk.stretches(round).stream()).toList();
        int ticks = walked(rounds);
        List<Crowd.Score> scores = Crowd.recorded().compare(Habit.of(walks));
        LOGGER.info("Walking against people, from {} ticks of {}:", ticks, rounds.stream().mapToInt(List::size).sum());
        for (Crowd.Score score : scores) LOGGER.info("  {}", score);
        double[] apart = Twice.gaps(rounds.get(0), rounds.get(1)).stream().mapToDouble(Double::doubleValue).sorted().toArray();
        double middle = apart.length == 0 ? Double.NaN : apart[apart.length / 2];
        // Five people came past somewhere often enough. That is too few for a limit, and so are two rounds for a figure: they give 0.34 to 0.53. Half of the least of anybody is asked for, which it was far from while every journey went the same way.
        LOGGER.info("  the same way twice: {} blocks apart over {} legs, people {}", String.format(Locale.ROOT, "%.2f", middle), apart.length, java.util.Arrays.toString(Crowd.recorded().beside()));

        if (apart.length > 5 && middle < Crowd.recorded().beside()[0] / 2) throw new AssertionError("Went the same way twice, only " + middle + " blocks beside the first");
        if (ticks < Crowd.TICKS) throw new AssertionError("Only " + ticks + " ticks of walking, and the limits are for " + Crowd.TICKS);
        Set<Habit> over = EnumSet.noneOf(Habit.class), off = EnumSet.noneOf(Habit.class);
        for (Crowd.Score score : scores) { if (!score.human()) over.add(score.habit()); if (score.nobody()) off.add(score.habit()); }
        LOGGER.info("  over the limit in {} habits, and 95 in 100 people are in at most {}: {}. Like nobody in {}", over.size(), Crowd.recorded().most(), over, off);
        for (Habit known : FOUND) if (!off.contains(known)) LOGGER.warn("  *** {} IS NO LONGER LIKE NOBODY. If it stays so, take it off FOUND in LikenessGameTest ***", known);
        off.removeAll(FOUND);
        over.removeAll(FOUND);
        if (!off.isEmpty() || over.size() > Crowd.recorded().most()) throw new AssertionError("Like nobody in " + off + " and over the limit in " + over + ", besides what is known, " + FOUND + ":\n  "
                + String.join("\n  ", scores.stream().map(Crowd.Score::toString).toList()));
    }

    /** Out, across and home again. */
    private List<Walk.Tick> round(BlockPos start, int east, int south) {
        onServer(player -> { player.teleportTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5); player.setHealth(20); player.getFoodData().setFoodLevel(20); player.getFoodData().setSaturation(5); });
        context.waitTicks(20);
        context.waitFor(client -> loadedAround(client, 3), 6000);
        List<Walk.Tick> ticks = new ArrayList<>();
        walk(ticks, start.getX() + east, start.getZ());
        walk(ticks, start.getX() + east, start.getZ() + south);
        walk(ticks, start.getX(), start.getZ());
        LOGGER.info("  {} of {} ticks of this round are walking", walked(List.of(ticks)), ticks.size());
        return ticks;
    }

    private void walk(List<Walk.Tick> into, int x, int z) {
        onServer(player -> { player.setHealth(20); player.getFoodData().setFoodLevel(20); player.getFoodData().setSaturation(5); });
        context.runOnClient(client -> navigator().go("likeness", Goal.column(x, z)));
        int before = into.size();
        while (into.size() - before < 3000) {
            context.waitTick();
            boolean going = context.computeOnClient(client -> {
                var player = client.player;
                var keys = player.input.keyPresses;
                boolean free = client.gui.screen() == null && !client.gameMode.isDestroying() && !player.isUsingItem() && !player.isInWater();
                into.add(new Walk.Tick(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(), free, keys.forward(), keys.jump()));
                return navigator().active();
            });
            if (!going) break;
        }
        Navigator.State state = context.computeOnClient(client -> navigator().state());
        String problem = context.computeOnClient(client -> navigator().problem());
        context.runOnClient(client -> navigator().stop());
        LOGGER.info("  to {} {}: {} in {} ticks", x, z, state, into.size() - before);
        String times = context.computeOnClient(client -> navigator().times().toString());
        LOGGER.info("    {}", times);
        if (state != Navigator.State.ARRIVED) throw new AssertionError("Did not get to " + x + " " + z + ": " + state + ", " + problem);
    }

    private static boolean loadedAround(net.minecraft.client.Minecraft client, int chunks) {
        if (client.level == null || client.player == null) return false;
        int x = client.player.getBlockX() >> 4, z = client.player.getBlockZ() >> 4;
        for (int dx = -chunks; dx <= chunks; dx++) for (int dz = -chunks; dz <= chunks; dz++) if (client.level.getChunkSource().getChunkNow(x + dx, z + dz) == null) return false;
        return true;
    }

    private static void ordinary(WorldCreationUiState settings) {
        settings.setSeed("agalar");
        settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
        settings.setDifficulty(Difficulty.PEACEFUL);
        var normal = settings.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL);
        settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(normal));
    }

    private static Navigator navigator() { return ClientServices.require(Navigator.class); }
    private void onServer(java.util.function.Consumer<ServerPlayer> action) { world.getServer().runOnServer(server -> action.accept(world.getConnection().getServerPlayer())); }
}
