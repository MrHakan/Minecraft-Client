package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Executes every current GrindBook goal. CraftingPlan remains the inventory-only planner; this
 * executor adds the needed tools and stations, performs bounded resource scans, and uses vanilla
 * block and container interactions to realize each step.
 */
public final class GrindExecutor {
    static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("agalarhack-autogrind");
    static final String OWNER = "autogrind";
    static final int PRIORITY = 50;
    private static final int MAX_GOAL = 512;
    static final int SCAN_HORIZONTAL = 6;
    static final int SCAN_VERTICAL = 4;
    static final int SCAN_STEPS_PER_TICK = 512;
    static final double MAX_REACH = 4.5;
    static final int PICKUP_GRACE_TICKS = 60;
    static final double PICKUP_HORIZONTAL_REACH = 1.75;
    static final double PICKUP_VERTICAL_REACH = 2.5;
    static final int HOTBAR_PENDING = -2;

    public enum StartResult { STARTED, ALREADY_SATISFIED, BUSY, NO_WORLD, INVALID,
        /** Part of it is only found in another dimension; {@link #problem()} says which. */
        ELSEWHERE }

    enum Station {
        TABLE(Blocks.CRAFTING_TABLE, GrindBook.CRAFTING_TABLE),
        FURNACE(Blocks.FURNACE, GrindBook.FURNACE);

        final Block block;
        final String item;
        Station(Block block, String item) { this.block = block; this.item = item; }
    }

    final Minecraft client;
    final InventoryService inventory;
    final ScannerService scanner;
    final RotationService rotations;
    final Navigator navigator;
    final Harvester harvester;
    /** Whether tasks may walk anywhere by themselves. Without it they pause and say where to go. */
    boolean autoTravel = true;
    Map<String, Integer> campaignReserves = Map.of();
    boolean survival;
    private boolean changingDimension;
    private int transitionWait;
    private SurvivalTasks survivalTasks;
    private BlockPos survivalBase;
    /** True while the base is the unsearched default because no plot fit; a restart searches again. */
    private boolean provisionalBase;
    private ClientLevel homeWorld;
    /** What has been done at this base so far, so that a plan made anew does not begin at the beginning. */
    final Set<SurvivalProgression.Goal> reached = new java.util.HashSet<>();
    private final Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, Set<BlockPos>> protectedBlocks = new LinkedHashMap<>();
    private final TaskRunner runner = new TaskRunner();
    private LocalPlayer ownerPlayer;
    private ClientLevel ownerLevel;
    final GrindTravel travel = new GrindTravel(this);
    final GrindStations stations = new GrindStations(this);
    final GrindReach reach = new GrindReach(this);
    final GrindItems items = new GrindItems(this);
    final GrindStorage storage = new GrindStorage(this);
    final GrindGuard guard = new GrindGuard(this);
    final GrindRevival revival = new GrindRevival(this);

    /** What {@code .grind run} was asked for, so that it can be planned again after a death. */
    private String runTarget;
    private int runWanted;
    /** Ticks until a pause is tried again by itself, and how often that may still come to nothing. */
    private int retryIn;
    private final GrindPatience patience = new GrindPatience();
    private boolean held;
    /** How often a campaign has been begun again without getting further than before. */
    private int startedOver, furthest;
    private static final int MAX_STARTED_OVER = 3;
    /** Whether the guard has the controls while everything else waits, and for how many more ticks they are the player's. */
    private boolean guarding;
    private int theirs;
    private static final int THEIRS = 100;
    /** Getting something to eat, which comes before the work, and until when there is no use in looking for any again. */
    TaskRunner foraging;
    private int noFood, clock;
    private static final int LOOK_FOR_FOOD_AGAIN = 6000, SAFER_SOON = 600;
    /** Said once, and not again every time it has looked, until it has had something to eat. */
    private boolean saidHungry;
    /** Set by a task that waits for room in the pack: whether there is any by now. */
    private java.util.function.BooleanSupplier room;

    public GrindExecutor(Minecraft client, InventoryService inventory, ScannerService scanner,
            RotationService rotations, Navigator navigator, Harvester harvester) {
        this.navigator = navigator;
        this.harvester = harvester;
        navigator.keep(this::protectedBlock);
        harvester.leave(pos -> protectedBlock(pos) || harvester.owns(OWNER) && somebodys(pos));
        navigator.promised(this::promised);
        navigator.placed(pos -> { if (navigator.owns(OWNER) && client.level != null) steps.computeIfAbsent(client.level.dimension(), ignored -> new java.util.HashSet<>()).add(pos.immutable()); });
        this.client = client;
        this.inventory = inventory;
        this.scanner = scanner;
        this.rotations = rotations;
    }

    /** Starts a complete execution plan derived from the same live inventory snapshot as the planner. */
    public StartResult start(String requestedTarget, int wanted) {
        if (!runnerActive()) { revival.reset(); noFood = 0; }
        return plan(requestedTarget, wanted);
    }

    private StartResult plan(String requestedTarget, int wanted) {
        String target = GrindBook.knows(requestedTarget) ? requestedTarget : GrindBook.generic(requestedTarget);
        if (!GrindBook.knows(target) || wanted < 1 || wanted > MAX_GOAL) return StartResult.INVALID;
        if (runner.running() || runner.state() == TaskRunner.State.NEEDS_MOVEMENT) return StartResult.BUSY;
        runner.cancel();
        releaseControls();
        stations.closeOwnedStationMenu();
        if (client == null || client.player == null || client.level == null || client.gameMode == null) {
            return StartResult.NO_WORLD;
        }

        survival = false;
        runTarget = target;
        runWanted = wanted;
        Map<String, Integer> have = items.planningInventory(target);
        try {
            if (CraftingPlan.plan(target, wanted, have, GrindBook.recipes()).isEmpty()) {
                runner.start(List.of());
                return StartResult.ALREADY_SATISFIED;
            }
            List<GrindExecutionPlan.Step> execution = GrindExecutionPlan.plan(target, wanted, have, stations.near(Station.TABLE), stations.near(Station.FURNACE));
            problem = execution.stream().filter(step -> step.action() == GrindExecutionPlan.Action.GATHER && whereFor(step.item()) != null)
                    .map(step -> noneHere(step.item())).findFirst().orElse(null);
            if (problem != null) return StartResult.ELSEWHERE;
            List<TaskRunner.Task> tasks = createTasks(execution, have);
            ownerPlayer = client.player;
            ownerLevel = client.level;
            stations.ownedStationMenuId = -1;
            runner.start(tasks);
            return StartResult.STARTED;
        } catch (RuntimeException failure) {
            ownerPlayer = null;
            ownerLevel = null;
            LOGGER.error("AutoGrind could not build an execution plan for {} x{}", target, wanted, failure);
            return StartResult.INVALID;
        }
    }

    /** Why the last request could not be started, when it was for {@link StartResult#ELSEWHERE}. */
    public String problem() { return problem; }
    private String problem;

    /** Where to go for something raw, or null when it can be had in this dimension. */
    GrindBook.Realm whereFor(String raw) {
        var here = client.level.dimension();
        return GrindBook.whereFor(raw, here == net.minecraft.world.level.Level.OVERWORLD ? GrindBook.Realm.OVERWORLD : here == net.minecraft.world.level.Level.NETHER ? GrindBook.Realm.NETHER
                : here == net.minecraft.world.level.Level.END ? GrindBook.Realm.END : GrindBook.Realm.OTHER, survival || raw.equals(GrindBook.COBBLESTONE) && raw.equals(runTarget));
    }

    /** Sets off through the campaign's portal. False when there is no campaign, and so no portal to count on. */
    boolean sendTo(GrindBook.Realm realm) { return survival && survivalTasks != null && survivalTasks.cross(realm == GrindBook.Realm.NETHER); }

    String noneHere(String raw) {
        String there = whereFor(raw) == GrindBook.Realm.NETHER ? "the Nether" : "the Overworld";
        return "There is no " + GrindBook.title(raw).toLowerCase(java.util.Locale.ROOT) + " in this dimension. Go to " + there + " for it first.";
    }

    /** What a building of the campaign is still made of. */
    Map<String, Integer> lacking(SurvivalProgression.Goal building) { return survivalTasks == null ? SurvivalBlueprint.materials(building.count() > 1) : survivalTasks.lacking(building); }

    public StartResult startSurvival(SurvivalProgression.Tier tier) { return startSurvival(tier, SurvivalProgression.goals(tier)); }

    /** Part of a campaign. The plot is chosen for the whole tier all the same. */
    StartResult startSurvival(SurvivalProgression.Tier tier, List<SurvivalProgression.Goal> goals) {
        if (runner.running() || runner.state() == TaskRunner.State.NEEDS_MOVEMENT) return StartResult.BUSY;
        if (client.player == null || client.level == null || client.gameMode == null) return StartResult.NO_WORLD;
        if (client.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return StartResult.INVALID;
        stop();
        survival = true;
        campaignReserves = Map.of();
        autoTravel = true;
        ownerPlayer = client.player;
        ownerLevel = client.level;
        String plotProblem = null;
        boolean newWorld = survivalBase == null || homeWorld != client.level;
        if (newWorld || provisionalBase) {
            BlockPos fallback = client.player.blockPosition().offset(2, 0, 0).immutable();
            BlockPos plot = choosePlot(tier, fallback);
            survivalBase = plot != null ? plot : fallback; homeWorld = client.level;
            provisionalBase = plot == null;
            if (newWorld) { storage.clear(); steps.clear(); }
            reached.clear();
            if (plot == null) {
                plotProblem = "No clear, level spot within " + GrindPlot.SEARCH_RADIUS + " blocks for the "
                        + tier.name().toLowerCase(java.util.Locale.ROOT) + " campaign's buildings; move to open, level ground and start again, or .grind resume to build at "
                        + coordinates(fallback) + " anyway.";
            }
        }
        survivalTasks = new SurvivalTasks(this, tier, survivalBase, goals);
        runner.start(survivalTasks.tasks());
        if (plotProblem != null) {
            runner.pause(plotProblem);
            tell(NotificationService.Type.WARNING, "AutoGrind needs you: " + plotProblem);
        }
        return StartResult.STARTED;
    }

    /** The nearest plot that fits the tier's buildings, or {@code null}; reads loaded chunks only, once. */
    private BlockPos choosePlot(SurvivalProgression.Tier tier, BlockPos fallback) {
        long started = System.nanoTime();
        LoadedTerrain terrain = new LoadedTerrain(fallback.getY());
        var footprint = SurvivalBlueprint.footprint(tier);
        var plot = GrindPlot.choose(terrain, footprint, fallback.getX(), fallback.getY(), fallback.getZ());
        // None is level. The one with the least to dig away, then.
        if (plot == null) plot = GrindPlot.chooseRough(terrain, footprint, fallback.getX(), fallback.getY(), fallback.getZ());
        LOGGER.info("AutoGrind build plot search: {} after reading {} columns in {} ms", plot == null ? "none" : plot,
                terrain.columns.size(), (System.nanoTime() - started) / 1_000_000);
        return plot == null ? null : new BlockPos(plot.x(), plot.y(), plot.z());
    }

    /** Column tops from loaded chunks, each read once per search. */
    private final class LoadedTerrain implements GrindPlot.Terrain {
        final Map<Long, int[]> columns = new HashMap<>();
        private final Map<Long, Integer> depths = new HashMap<>();
        private final int feetY;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        LoadedTerrain(int feetY) { this.feetY = feetY; }

        public int top(int x, int z) { return column(x, z)[0]; }
        public boolean solid(int x, int z) { return column(x, z)[1] != 0; }
        public int hill(int x, int z) {
            LevelChunk chunk = scanner.loadedChunk(x >> 4, z >> 4);
            int y = top(x, z);
            if (chunk == null || y == GrindPlot.UNKNOWN) return y;
            for (int least = feetY + GrindPlot.SCAN_BOTTOM; y > least; y--) {
                BlockState state = chunk.getBlockState(cursor.set(x, y, z));
                if (!state.is(net.minecraft.tags.BlockTags.LOGS) && !state.is(net.minecraft.tags.BlockTags.LEAVES) && !(state.canBeReplaced() && state.getFluidState().isEmpty())) break;
            }
            return y;
        }
        /** Nor is anything left standing on what somebody built, so the block under the floor counts as well. */
        public boolean diggable(int x, int z, int from) { return from - 1 >= depths.computeIfAbsent(BlockPos.asLong(x, 0, z), key -> depth(x, z)); }

        /** The lowest one of the blocks from the top down that may all be dug away. */
        private int depth(int x, int z) {
            LevelChunk chunk = scanner.loadedChunk(x >> 4, z >> 4);
            int top = column(x, z)[0], y = top;
            if (chunk == null) return Integer.MAX_VALUE;
            for (; y >= Math.min(top, hill(x, z)) - GrindPlot.MAX_CUT; y--) {
                BlockState state = chunk.getBlockState(cursor.set(x, y, z));
                if (!state.getFluidState().isEmpty() || !state.canBeReplaced() && !buildings.mayGo(cursor.immutable())) break;
            }
            return y + 1;
        }

        private int[] column(int x, int z) {
            return columns.computeIfAbsent(BlockPos.asLong(x, 0, z), key -> scan(x, z));
        }

        private int[] scan(int x, int z) {
            LevelChunk chunk = scanner.loadedChunk(x >> 4, z >> 4);
            if (chunk == null) return new int[]{GrindPlot.UNKNOWN, 0};
            int top = Math.min(feetY + GrindPlot.SCAN_TOP, client.level.getMaxY());
            int bottom = Math.max(feetY + GrindPlot.SCAN_BOTTOM, client.level.getMinY());
            for (int y = top; y >= bottom; y--) {
                BlockState state = chunk.getBlockState(cursor.set(x, y, z));
                boolean fluid = !state.getFluidState().isEmpty();
                if (state.canBeReplaced() && !fluid) continue;
                // Cobbled ground is a yard or a road, with nothing on top of it.
                return new int[]{y, !fluid && !Buildings.cobbled(state) && ground(state) && ground(chunk.getBlockState(cursor.set(x, y - 1, z))) ? 1 : 0};
            }
            return new int[]{GrindPlot.UNKNOWN, 0};
        }

        /** A roof or a paved yard is as level as any meadow, and somebody's. With nothing below it, stone is a roof as well. */
        private boolean ground(BlockState state) { return Navigator.isNatural(state) && !state.getCollisionShape(client.level, cursor).isEmpty(); }
    }
    public void autoTravel(boolean enabled) { autoTravel = enabled; if (!enabled) travel.cancelAutomation(); }
    public boolean autoTravel() { return autoTravel; }
    public String survivalTier() { return survival && survivalTasks != null ? survivalTasks.tier.name().toLowerCase(java.util.Locale.ROOT) : null; }

    /** Resume a task paused for direct reach, an open screen, or a missing free inventory slot. */
    public boolean resume() {
        patience.anew();
        return goOn();
    }

    /** Stops where it is until {@link #resume}. Unlike a pause of its own, this one is never tried again by itself. */
    public boolean hold() {
        // Waiting by itself it still defends the player, and may go on at any moment. That can be stopped as well.
        if (!runner.running() && (held || runner.state() != TaskRunner.State.NEEDS_MOVEMENT)) return false;
        pause("Paused by you; .grind resume goes on.");
        held = true;
        return true;
    }

    boolean held() { return held; }

    /** Whether this pause will be tried again without the player doing anything. */
    public boolean retries() {
        // Where to build when there is no good place is for the player to say, and so is what to take out of a full pack.
        return runner.state() == TaskRunner.State.NEEDS_MOVEMENT && !held && !(survival && provisionalBase) && room == null && patience.left();
    }

    /** Whether a run is under way, also while it waits a moment before it tries something again. */
    boolean atWork() { return runner.running() || retries() || changingDimension || revival.active(); }

    private boolean goOn() {
        held = false;
        room = null;
        boolean resumed = runner.resume();
        // Resuming the no-plot pause accepts the default corner; a later restart must not move it.
        if (resumed && survival) provisionalBase = false;
        return resumed;
    }

    /** Advances one task tick on the client thread. Container clicks remain owned by InventoryService. */
    public void tick() {
        if (revival.tick()) return;
        if (!runner.running() && runner.state() != TaskRunner.State.NEEDS_MOVEMENT) return;
        if (changingDimension) {
            if (client.player == null || client.level == null) { if (++transitionWait > 200) stop(); return; }
            if (client.level == ownerLevel) { if (++transitionWait > 200) stop(); return; }
            ownerLevel = client.level; ownerPlayer = client.player;
            if (client.level.dimension() == net.minecraft.world.level.Level.OVERWORLD) homeWorld = client.level;
            changingDimension = false; transitionWait = 0;
        }
        if (client.player != null && client.level == ownerLevel && !client.player.isAlive() && revival.begin()) return;
        if (client == null || client.player == null || client.level == null
                || client.player != ownerPlayer || client.level != ownerLevel || !client.player.isAlive()) {
            stop();
            return;
        }
        clock++;
        if (!runner.running()) {
            if (!guardsPause()) tryAgain();
            return;
        }
        guarding = false;
        // Behind the chat or a menu the work goes on. In a paused game nothing does.
        if (OpenScreens.paused(client)) {
            navigator.hold();
            return;
        }
        if (guard.tick()) return;
        if (survival ? survivalTasks.maintain() : (foraging != null || hungry()) && forage()) return;
        String previousTask = runner.currentTask();
        int done = runner.completed();
        runner.tick();
        if (runner.completed() > done) {
            patience.anew();
            if (survival) survivalTasks.passed(runner.completed());
        }
        if (runner.completed() > furthest) { furthest = runner.completed(); startedOver = 0; }
        String nextTask = runner.currentTask();
        TaskRunner.State state = runner.state();
        if (!java.util.Objects.equals(previousTask, nextTask) || state == TaskRunner.State.NEEDS_MOVEMENT
                || state == TaskRunner.State.DONE || state == TaskRunner.State.FAILED) releaseControls();
        if (state == TaskRunner.State.NEEDS_MOVEMENT) {
            // A paused task owns no player controls. The player needs to be free to move and look.
            rotations.release(OWNER);
            if (room != null) tell(NotificationService.Type.WARNING, runner.blockedReason());
        } else if (state == TaskRunner.State.FAILED && (survival || runTarget != null) && autoTravel && ++startedOver <= MAX_STARTED_OVER) {
            // A plan starts from what there is, not from what was done, so it can always be made anew.
            LOGGER.info("AutoGrind begins again from what is carried: {}", runner.failure());
            travel.cancelAutomation();
            stations.closeOwnedStationMenu();
            planAgain();
        } else if (state == TaskRunner.State.DONE || state == TaskRunner.State.FAILED) {
            if (state == TaskRunner.State.DONE) tell(NotificationService.Type.SUCCESS, survival ? "The " + survivalTier() + " campaign is done" : "Got " + (runWanted > 1 ? runWanted + " " : "") + GrindBook.title(runTarget).toLowerCase(java.util.Locale.ROOT));
            else tell(NotificationService.Type.ERROR, "AutoGrind gave up: " + runner.failure());
            inventory.transfers().release(OWNER);
            travel.cancelAutomation();
            stations.closeOwnedStationMenu();
            ownerPlayer = null;
            ownerLevel = null;
        }
    }

    private static final int RETRY_TICKS = 160;

    /**
     * Most of what stops a task passes: a screen closes, a mob walks off, a chunk loads. So a pause is
     * tried again after a while, and only one that keeps coming back is left for the player.
     */
    private void tryAgain() {
        if (room != null) {
            // Not while the player is in there taking things out.
            if (!OpenScreens.packTaken(client) && room.getAsBoolean()) goOn();
            return;
        }
        if (!retries() || OpenScreens.packTaken(client)) { retryIn = RETRY_TICKS / 8; return; }
        String reason = runner.blockedReason();
        if (patience.meets(reason, runner.atHand())) retryIn = RETRY_TICKS;
        if (--retryIn > 0) return;
        retryIn = RETRY_TICKS;
        patience.tryAgain();
        if (retries()) goOn();
        else tell(NotificationService.Type.WARNING, "AutoGrind needs you: " + reason);
    }

    /**
     * Nobody is safer for waiting, so whatever comes at the player meanwhile is seen to as during the work. But not in the
     * pause they asked for themselves, nor while they are at the keys: then it lets go of everything at once.
     *
     * @return true when this tick went into that
     */
    private boolean guardsPause() {
        if (OpenScreens.paused(client)) return false;
        boolean keys = atTheKeys();
        // Whoever has a screen open is there as well. Only the pause menu opens by itself, once nobody looks at the window.
        boolean there = keys || client.gui.screen() != null && !(client.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen);
        theirs = there ? THEIRS : Math.max(0, theirs - 1);
        boolean hands = held || keys || navigator.active() && !navigator.owns(OWNER) || harvester.active() && !harvester.owns(OWNER);
        // To be sure that nobody is there takes a while, and lava and creepers do not wait for it.
        if (!hands && guard.tick(theirs > 0)) return guarding = true;
        // A fight may have been under way when the player asked for the pause.
        if (guarding || (hands || theirs > 0) && guard.doing() != null) {
            if (hands || theirs > 0) guard.reset();
            travel.cancelAutomation();
            navigator.cancel(OWNER);
            releaseControls();
        }
        return guarding = false;
    }

    /** Whether the player walks, jumps, sneaks or hits, by the keys themselves: modules hold some of them down as well. */
    private boolean atTheKeys() {
        var keys = client.options;
        return client.gui.screen() == null && java.util.stream.Stream.of(keys.keyUp, keys.keyDown, keys.keyLeft, keys.keyRight, keys.keyJump, keys.keyShift, keys.keyAttack, keys.keyUse)
                .anyMatch(InputStateService::physicallyDown);
    }

    /** Whether to look for food, because nothing heals without. There is none to be hunted in other dimensions. */
    boolean hungry() { return looksForFood() && guard.needsFood() && client.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && !OpenScreens.stops(client); }

    boolean looksForFood() { return clock >= noFood; }

    /** One tick of getting something to eat. True when the work has to wait for that. */
    boolean forage() {
        if (foraging == null) {
            travel.cancelAutomation();
            foraging = new TaskRunner();
            // The way home from the Nether is not made for one meal.
            foraging.start(List.of(new SurvivalTasks.FoodTask(this, client.level.dimension() == net.minecraft.world.level.Level.NETHER ? 12 : 4)));
        }
        if (foraging.state() == TaskRunner.State.NEEDS_MOVEMENT) foraging.resume();
        foraging.tick();
        if (foraging.running()) return true;
        boolean blocked = foraging.state() == TaskRunner.State.NEEDS_MOVEMENT;
        // It goes on when the player closes what they have open.
        if (blocked && OpenScreens.packTaken(client)) return true;
        String reason = blocked ? foraging.blockedReason() : foraging.failure();
        boolean done = foraging.state() == TaskRunner.State.DONE;
        foraging.cancel();
        foraging = null;
        room = null;
        if (done) return true;
        // Morning comes, and monsters move on.
        boolean dangerous = reason != null && reason.contains(SurvivalTasks.HuntTask.TOO_DANGEROUS);
        if (survival && !dangerous && client.player.getFoodData().getFoodLevel() <= 6) { pause("Out of food and could not find any: " + reason); return true; }
        // Nothing is gained by standing about. What was asked for can still be done, with care.
        noFood = clock + (dangerous ? SAFER_SOON : LOOK_FOR_FOOD_AGAIN);
        LOGGER.info("AutoGrind found nothing to eat: {}", reason);
        if (!saidHungry) tell(NotificationService.Type.WARNING, "Too hungry to heal, and " + (dangerous ? "it is not safe to go hunting" : "found nothing to eat")
                + ". AutoGrind goes on with " + Math.round(client.player.getHealth()) + " health; bring some food");
        saidHungry = true;
        return true;
    }

    private void stopForaging() {
        if (foraging != null) foraging.cancel();
        foraging = null;
    }

    /**
     * For a task that gathers: why it cannot when there is no room left for any of it, or null. In a campaign that is seen to
     * long before. What a single run may throw away nobody has said, so there it waits until the player has made room.
     */
    String packFull(String item) {
        if (survival || items.roomFor(item)) return null;
        return waitForRoom(item, () -> items.roomFor(item));
    }

    /** The same for something that turned out not to go in. There may be room for birch and none for oak. */
    String packFull(net.minecraft.world.item.ItemStack left) {
        if (survival || left.isEmpty() || items.roomFor(left)) return null;
        return waitForRoom(SurvivalTasks.id(left), () -> items.roomFor(left));
    }

    private String waitForRoom(String item, java.util.function.BooleanSupplier until) {
        room = until;
        return "The pack is full, with no room for " + GrindBook.title(item).toLowerCase(java.util.Locale.ROOT) + "; take something out of it and AutoGrind goes on by itself.";
    }

    /** A run may take an hour, and nobody watches it for that. */
    static void tell(NotificationService.Type type, String what) {
        LOGGER.info("AutoGrind: {}", what);
        ClientServices.registry().find(NotificationService.class).ifPresent(notes -> notes.publish(type, what));
    }

    /** Starts whatever was running again from what is carried now. For after a death. */
    void planAgain() {
        String asked = survival && provisionalBase ? runner.blockedReason() : null;
        ownerPlayer = client.player;
        ownerLevel = client.level;
        guard.reset();
        stopForaging();
        room = null;
        if (survival && survivalTasks != null) {
            survivalTasks.cancel();
            survivalTasks = survivalTasks.afresh(survivalBase);
            runner.start(survivalTasks.tasks());
            // It had asked where to build, and a death is no answer.
            if (asked != null) pause(asked);
        } else if (runTarget != null) {
            String target = runTarget;
            int wanted = runWanted;
            runner.cancel();
            if (plan(target, wanted) == StartResult.ELSEWHERE) tell(NotificationService.Type.ERROR, "AutoGrind gave up: " + problem);
        }
    }

    /** A door of whichever wood there is most of. A door is the one thing that cannot be made of a mixture. */
    String door() {
        Map<String, Integer> have = items.carried();
        return GrindBook.WOODS.stream().max(java.util.Comparator.comparingInt(wood ->
                have.getOrDefault(wood + "_door", 0) * 1000 + have.getOrDefault(wood + "_planks", 0) + 4 * have.getOrDefault(wood + "_log", 0))).orElse("oak") + "_door";
    }

    /** Stone on its way to becoming a furnace or a wall is not for bridges. Dirt is, and there is always dirt. */
    private int promised(net.minecraft.world.item.Item item) {
        // Nothing is worth keeping it for with lava over one's head.
        if (client.player != null && client.player.isInLava()) return 0;
        if (!runnerActive() || !GrindBook.COBBLESTONE.equals(GrindBook.generic(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath()))) return 0;
        if (--promiseAge <= 0) {
            promiseAge = 200;
            promisedStone = survival && survivalTasks != null ? survivalTasks.stoneNeeded()
                    : runTarget == null ? 0 : stoneForRun();
        }
        return promisedStone;
    }

    /** What is left of the plan says it. Left out, the last piece for a pickaxe went into climbing out of the hole it came from, time and again. */
    private int stoneForRun() {
        try {
            return GrindExecutionPlan.needs(GrindBook.COBBLESTONE, GrindExecutionPlan.plan(runTarget, runWanted, items.planningInventory(runTarget), stations.near(Station.TABLE), stations.near(Station.FURNACE)));
        } catch (RuntimeException unplannable) {
            return GrindStoragePolicy.reservesFor(runTarget, runWanted).getOrDefault(GrindBook.COBBLESTONE, 0);
        }
    }
    private int promiseAge, promisedStone;

    boolean canEat() { return inventory.findInventory(stack -> SurvivalTasks.safeFood(SurvivalTasks.id(stack))) >= 0; }

    /**
     * One tick of eating until this full.
     *
     * @return true while eating; false when full enough, or with nothing to eat
     */
    boolean eat(int until) {
        var food = client.player.getFoodData();
        int source = food.getFoodLevel() >= until ? -1 : inventory.findInventory(stack -> SurvivalTasks.safeFood(SurvivalTasks.id(stack)));
        if (source < 0) {
            if (bites > 0) inventory.release(OWNER);
            bites = 0;
            return false;
        }
        if (bites++ == 0) { travel.cancelAutomation(); rotations.release(OWNER); }
        // Six seconds without getting one down: something else has the hand. Let go and start over.
        if (bites > 120) { inventory.release(OWNER); bites = 1; return true; }
        int hotbar = items.prepareHotbarItem(SurvivalTasks.id(inventory.stackAt(source)));
        // Between one bite and the next the button stays down, and works whatever one is looking at, such as the furnace this was cooked in.
        if (client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                && !Navigator.isNatural(client.level.getBlockState(hit.getBlockPos()))) PlayerInputOverrides.hold(PlayerInputOverrides.Key.SNEAK);
        if (hotbar >= 0) inventory.select(OWNER, 60, hotbar, true, true);
        saidHungry = false;
        return true;
    }
    private int bites;

    /** Raw materials the rest of the campaign still calls for, worth picking up when they are at hand. */
    Set<String> wantedLater() {
        if (!survival || survivalTasks == null) return Set.of();
        Set<String> later = new java.util.HashSet<>();
        for (var goal : survivalTasks.ahead()) {
            if (goal.kind() == SurvivalProgression.Kind.ITEM) later.addAll(GrindStoragePolicy.reservesFor(goal.item(), 1).keySet());
        }
        later.retainAll(Set.of(GrindBook.COAL, GrindBook.RAW_IRON, "raw_gold", "diamond", "lapis_lazuli"));
        return later;
    }

    /** Cancels the current task and lets the shared transfer controller recover any carried stack. */
    public boolean stop() {
        boolean wasActive = runner.running() || runner.state() == TaskRunner.State.NEEDS_MOVEMENT || revival.active();
        revival.reset();
        guard.reset();
        stopForaging();
        room = null;
        guarding = false;
        theirs = noFood = 0;
        saidHungry = false;
        patience.anew();
        startedOver = furthest = 0;
        held = false;
        runner.cancel();
        if (survivalTasks != null) survivalTasks.cancel();
        loot = null;
        travel.cancelAutomation();
        survival = false;
        changingDimension = false;
        releaseControls();
        inventory.transfers().release(OWNER);
        stations.closeOwnedStationMenu();
        ownerPlayer = null;
        ownerLevel = null;
        return wasActive;
    }

    public void reset() { stop(); survivalBase = null; provisionalBase = false; homeWorld = null; reached.clear(); storage.clear(); protectedBlocks.clear(); steps.clear(); stations.outOfReach.clear(); }
    public boolean running() { return runner.running() || revival.active(); }
    boolean runnerActive() { return runner.running() || runner.state() == TaskRunner.State.NEEDS_MOVEMENT; }
    ClientLevel ownerLevel() { return ownerLevel; }
    /** The search for something only found in chests. One for a whole run, so that a death does not make it forget where it has looked. */
    GrindLootTask loot(String item) {
        if (loot == null || !loot.item.equals(item)) loot = new GrindLootTask(this, item);
        return loot;
    }
    private GrindLootTask loot;

    /** The way back into a dimension through the campaign's own portal, or null when there is none or it comes out too far from there. */
    TaskRunner.Task wayInto(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, BlockPos to, double far) {
        if (!survival || survivalTasks == null || survivalTasks.netherEntry == null || dimension != net.minecraft.world.level.Level.NETHER
                || !survivalTasks.netherEntry.closerThan(to, far)) return null;
        return survivalTasks.new DimensionTask(true);
    }
    public TaskRunner.State state() { return runner.state(); }
    public String currentTask() {
        if (revival.active()) return revival.doing();
        if ((runner.running() || guarding) && guard.doing() != null) return guard.doing();
        if (runner.running() && survival && survivalTasks != null && survivalTasks.crossing() != null) return survivalTasks.crossing() + " for " + (foraging != null ? "food" : runner.currentTask());
        if (runner.running() && foraging != null) return "find food: " + foraging.currentTask();
        return runner.running() && survival && survivalTasks != null && survivalTasks.storageWork != null
                ? "inventory recovery: " + survivalTasks.storageWork.currentTask() : runner.currentTask();
    }
    /** One line of the plan being worked through. */
    public record PlanLine(String title, boolean done, boolean current) { }

    /** The plan as a player thinks of it: a campaign's goals, or the steps to one item. */
    public List<PlanLine> planLines() {
        List<PlanLine> lines = new ArrayList<>();
        int now = runner.completed();
        if (survival && survivalTasks != null) {
            var goals = survivalTasks.taskGoals;
            for (int from = 0; from < goals.size(); ) {
                int to = from + 1;
                // A goal may be several tasks, such as making something and then putting it on.
                while (to < goals.size() && goals.get(to) == goals.get(from)) to++;
                lines.add(new PlanLine(SurvivalProgression.title(goals.get(from)), now >= to || survivalTasks.needless.get(from), now >= from && now < to));
                from = to;
            }
            return lines;
        }
        List<String> names = runner.names();
        for (int i = 0; i < names.size(); i++) lines.add(new PlanLine(names.get(i), i < now, i == now));
        return lines;
    }
    public boolean campaign() { return survival; }
    /** Everything it knows how to get, simple things first. */
    public List<String> known() { return GrindBook.all(); }
    /** What the player has on them, counted the way plans count it. */
    public Map<String, Integer> carriedNow() { return items.planningInventory(""); }
    public int completed() { return runner.completed(); }
    public int total() { return runner.total(); }
    public String failure() { return runner.failure(); }
    public String blockedReason() { return runner.blockedReason(); }

    public void worldChanged() {
        if (revival.active() || revival.begin()) return;
        if (survival && survivalTasks != null && survivalTasks.expectingDimension) {
            travel.cancelAutomation(); releaseControls(); inventory.transfers().release(OWNER);
            stations.ownedStationMenuId = -1; stations.craftingTablePos = null; stations.furnacePos = null;
            changingDimension = true; transitionWait = 0;
        } else reset();
    }
    public String baseCoordinates() { return survivalBase == null ? "unset" : coordinates(survivalBase); }
    void pause(String reason) { travel.cancelAutomation(); releaseControls(); inventory.transfers().release(OWNER); stations.closeOwnedStationMenu(); runner.pause(reason); }

    /** ClientLevel.hasChunk always returns true in 26.4; use the shared non-loading lookup. */
    boolean loaded(BlockPos pos) { return scanner.loadedChunk(pos.getX() >> 4, pos.getZ() >> 4) != null; }
    void protect(BlockPos pos) { protectedBlocks.computeIfAbsent(client.level.dimension(), ignored -> new java.util.HashSet<>()).add(pos.immutable()); }
    boolean protectedBlock(BlockPos pos) { return client.level != null && protectedBlocks.getOrDefault(client.level.dimension(), Set.of()).contains(pos); }
    void registerStorage(List<BlockPos> chests) {
        if (survival && survivalTasks != null) storage.register(chests);
    }

    private void releaseControls() {
        rotations.release(OWNER);
        inventory.release(OWNER);
    }

    List<TaskRunner.Task> createTasks(List<GrindExecutionPlan.Step> plan,
            Map<String, Integer> startingInventory) {
        List<TaskRunner.Task> tasks = new ArrayList<>(plan.size());
        Map<String, Integer> simulated = new LinkedHashMap<>(startingInventory);
        for (int index = 0; index < plan.size(); index++) {
            GrindExecutionPlan.Step step = plan.get(index);
            GrindExecutionPlan.Step next = index + 1 < plan.size() ? plan.get(index + 1) : null;
            switch (step.action()) {
                case GATHER -> {
                    int goal = simulated.getOrDefault(step.item(), 0) + step.count();
                    tasks.add(step.item().equals("netherite_upgrade_smithing_template")
                            ? new SurvivalTasks.TemplateTask(this, goal)
                            : SurvivalTasks.hunted(step.item()) ? new SurvivalTasks.HuntTask(this, step.item(), goal)
                            : new GrindGatherTask(this, step.item(), goal));
                    simulated.merge(step.item(), step.count(), Integer::sum);
                }
                case CRAFT -> {
                    tasks.add(new GrindOffhandTask(this, ingredients(step.item())));
                    int goal = simulated.getOrDefault(step.item(), 0) + step.count();
                    tasks.add(new GrindCraftTask(this, step.item(), goal, step.needsTable()));
                    simulateRecipe(simulated, step.item(), step.count());
                }
                case PLACE_TABLE -> {
                    tasks.add(new GrindPlaceStationTask(this, Station.TABLE));
                    simulated.merge(GrindBook.CRAFTING_TABLE, -1, Integer::sum);
                }
                case OPEN_TABLE -> {
                    if (next != null && next.action() == GrindExecutionPlan.Action.CRAFT) {
                        tasks.add(new GrindOffhandTask(this, ingredients(next.item())));
                    }
                    tasks.add(new GrindOpenStationTask(this, Station.TABLE));
                }
                case PLACE_FURNACE -> {
                    tasks.add(new GrindPlaceStationTask(this, Station.FURNACE));
                    simulated.merge(GrindBook.FURNACE, -1, Integer::sum);
                }
                case OPEN_FURNACE -> {
                    tasks.add(new GrindOffhandTask(this, next == null ? Set.of(GrindBook.COAL) : ingredients(next.item())));
                    tasks.add(new GrindOpenStationTask(this, Station.FURNACE));
                }
                case SMITH -> {
                    int goal = simulated.getOrDefault(step.item(), 0) + step.count();
                    tasks.add(new SurvivalTasks.SmithTask(this, step.item(), goal));
                    simulateRecipe(simulated, step.item(), step.count());
                }
                case SMELT -> {
                    CraftingPlan.Recipe recipe = GrindBook.recipes().get(step.item());
                    int batches = step.count() / recipe.yield();
                    int rawIron = recipe.ingredients().getOrDefault(GrindBook.smeltInput(step.item()), 0) * batches;
                    int fuel = recipe.ingredients().getOrDefault(GrindBook.COAL, 0) * batches;
                    int goal = simulated.getOrDefault(step.item(), 0) + step.count();
                    tasks.add(new GrindSmeltTask(this, step.item(), goal, rawIron, fuel));
                    simulateRecipe(simulated, step.item(), step.count());
                }
            }
        }
        return List.copyOf(tasks);
    }

    private static Set<String> ingredients(String item) {
        CraftingPlan.Recipe recipe = GrindBook.recipes().get(item);
        return recipe == null ? Set.of() : Set.copyOf(recipe.ingredients().keySet());
    }

    private static void simulateRecipe(Map<String, Integer> inventory, String item, int outputCount) {
        CraftingPlan.Recipe recipe = GrindBook.recipes().get(item);
        if (recipe == null) return;
        int batches = outputCount / recipe.yield();
        recipe.ingredients().forEach((ingredient, count) ->
                inventory.merge(ingredient, -count * batches, Integer::sum));
        inventory.merge(item, outputCount, Integer::sum);
    }

    static boolean isTarget(String generic, net.minecraft.world.level.block.state.BlockState state) {
        if (GrindBook.LOG.equals(generic)) return state.is(BlockTags.LOGS);
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return switch (generic) {
            case GrindBook.COBBLESTONE -> path.equals("stone") || path.equals("cobblestone")
                    || path.equals("deepslate") || path.equals("cobbled_deepslate") || path.equals("blackstone");
            case GrindBook.COAL -> path.equals("coal_ore") || path.endsWith("_coal_ore");
            case GrindBook.RAW_IRON -> path.equals("iron_ore") || path.endsWith("_iron_ore");
            case "diamond" -> path.equals("diamond_ore") || path.equals("deepslate_diamond_ore");
            case "raw_gold" -> path.equals("gold_ore") || path.equals("deepslate_gold_ore");
            case "ancient_debris", "obsidian", "netherrack", "sugar_cane" -> path.equals(generic);
            case "lapis_lazuli" -> path.equals("lapis_ore") || path.equals("deepslate_lapis_ore");
            case "flint" -> path.equals("gravel");
            case "wheat" -> state.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop && crop.isMaxAge(state);
            default -> generic.endsWith("_log") && path.equals(generic);
        };
    }

    /** {@link #isTarget}, less what is likely to be part of somebody's house. For gathering unattended. */
    static boolean isSource(String generic, BlockState state) {
        return switch (generic) {
            case GrindBook.LOG -> state.is(BlockTags.OVERWORLD_NATURAL_LOGS) || state.is(Blocks.CRIMSON_STEM) || state.is(Blocks.WARPED_STEM);
            case GrindBook.COBBLESTONE -> state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE) || state.is(Blocks.BLACKSTONE);
            default -> isTarget(generic, state);
        };
    }

    /** Whether a log or a stone is part of a house, or may be. Ore is not what houses are built of. */
    private boolean somebodys(BlockPos pos) {
        BlockState state = client.level.getBlockState(pos);
        return (isSource(GrindBook.LOG, state) || isSource(GrindBook.COBBLESTONE, state)) && buildings.holds(pos);
    }
    /** What it has put down to climb or walk on. Cobblestone of its own looked like somebody's wall to it afterwards, and where a building was to go it waited for the player to clear that away. */
    private final Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, Set<BlockPos>> steps = new HashMap<>();
    private boolean ownStep(BlockPos pos) { return client.level != null && steps.getOrDefault(client.level.dimension(), Set.of()).contains(pos); }
    final Buildings buildings = new Buildings(this::protectedBlock, this::ownStep);

    static String coordinates(BlockPos pos) {
        return pos == null ? "unknown" : pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

}
