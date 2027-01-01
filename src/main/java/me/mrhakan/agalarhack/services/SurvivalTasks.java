package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** World-aware tasks for the survival campaign. All clicks and aim use existing shared services. */
final class SurvivalTasks {
    static final String OWNER = "autogrind";
    static final int PRIORITY = 50;
    final GrindExecutor grind;
    final SurvivalProgression.Tier tier;
    final BlockPos base;
    BlockPos netherEntry;
    boolean expectingDimension;
    boolean eating;
    TaskRunner storageWork;
    /** The goal each task is for, and the tasks there turned out to be no need for. */
    final List<SurvivalProgression.Goal> taskGoals = new ArrayList<>();
    final java.util.BitSet needless = new java.util.BitSet();
    /** On the way to the dimension where the task at hand has to be done. */
    private DimensionTask crossing;

    private final List<SurvivalProgression.Goal> goals;

    SurvivalTasks(GrindExecutor grind, SurvivalProgression.Tier tier, BlockPos base) { this(grind, tier, base, SurvivalProgression.goals(tier)); }

    /** @param goals what to do, when that is not the whole of the tier */
    SurvivalTasks(GrindExecutor grind, SurvivalProgression.Tier tier, BlockPos base, List<SurvivalProgression.Goal> goals) {
        this.grind = grind; this.tier = tier; this.base = base.immutable(); this.goals = List.copyOf(goals);
    }
    /** The same again from the beginning. What is there already is passed over. */
    SurvivalTasks afresh(BlockPos base) {
        SurvivalTasks again = new SurvivalTasks(grind, tier, base, goals);
        again.netherEntry = netherEntry;
        return again;
    }
    /**
     * What there is to do for each goal, worked out from what has been achieved. A goal with nothing left to do keeps its place
     * in the list, for the plan is shown to the player, and is passed over.
     */
    List<TaskRunner.Task> tasks() {
        List<TaskRunner.Task> tasks = new ArrayList<>();
        taskGoals.clear();
        needless.clear();
        List<SurvivalProgression.Goal> left = SurvivalProgression.left(goals, progress);
        for (int index = 0; index < goals.size(); index++) {
            int first = tasks.size();
            SurvivalProgression.Goal goal = left.get(index).count() > 0 ? left.get(index) : goals.get(index);
            switch (goal.kind()) {
                case ITEM -> { tasks.add(new ItemGoalTask(grind, goal.item(), goal.count(), true)); tasks.add(new EquipTask(grind)); }
                case SUPPLY -> tasks.add(new SupplyTask(grind, goal.item(), left.subList(index + 1, index + 1 + goal.count()).stream().filter(one -> one.count() > 0).toList()));
                case FOOD -> tasks.add(atHome(new FoodTask(grind, goal.count())));
                case HOUSE -> {
                    boolean expanded = goal.count() > 1;
                    // Once it stands, a garden that has grown around it is left alone.
                    if (grind.reached.contains(goal)) tasks.add(new Needless(goal.item()));
                    else tasks.add(atHome(new LevelTask(grind, base, SurvivalBlueprint.clearance(expanded))));
                    tasks.add(atHome(new BuildTask(grind, base, grind.reached.contains(goal) ? open(goal) : SurvivalBlueprint.house(expanded), goal.item())));
                }
                case STORAGE -> {
                    List<BlockPos> chests = goal.count() == 1 ? List.of(base.offset(1, 1, 3))
                            : List.of(base.offset(7, 1, 5), base.offset(9, 1, 5), base.offset(11, 1, 5));
                    tasks.add(atHome(new StorageTask(grind, chests, Map.of(), true)));
                }
                case PORTAL -> tasks.add(atHome(new PortalTask(grind, portal())));
                case NETHER -> tasks.add(new DimensionTask(true));
                case OVERWORLD -> tasks.add(new DimensionTask(false));
                case ENCHANT -> { if (!grind.reached.contains(goal)) tasks.add(atHome(new LevelTask(grind, enchanting(), SurvivalBlueprint.enchantingClearance()))); tasks.add(atHome(new EnchantTask(grind, enchanting()))); tasks.add(new EquipTask(grind)); }
            }
            if (left.get(index).count() == 0) {
                needless.set(first, tasks.size());
                // What was got back after a death still has to be put on.
                for (int task = first; task < tasks.size(); task++) if (!(tasks.get(task) instanceof EquipTask)) tasks.set(task, new Needless(tasks.get(task).name()));
            }
            while (taskGoals.size() < tasks.size()) taskGoals.add(goal);
        }
        return List.copyOf(tasks);
    }

    private BlockPos portal() { return base.offset(SurvivalBlueprint.PORTAL_X, 0, 0); }
    private BlockPos enchanting() { return base.offset(SurvivalBlueprint.ENCHANTING_X, 0, SurvivalBlueprint.ENCHANTING_Z); }

    /** Takes note of the goals behind this task. They count as done from now on, for as long as this base does. */
    void passed(int completed) {
        for (int task = 0; task < Math.min(completed, taskGoals.size()); task++)
            if (!needless.get(task) && (completed == taskGoals.size() || taskGoals.get(completed) != taskGoals.get(task))) grind.reached.add(whole(taskGoals.get(task)));
    }

    /** The goal as it is in the list, whatever has been left of it. */
    private SurvivalProgression.Goal whole(SurvivalProgression.Goal goal) {
        return goals.stream().filter(one -> one.kind() == goal.kind() && one.item().equals(goal.item()) && one.count() >= goal.count())
                .min(java.util.Comparator.comparingInt(SurvivalProgression.Goal::count)).orElse(goal);
    }

    /** The goals from the one at hand on that there is anything left to do for. */
    List<SurvivalProgression.Goal> ahead() {
        List<SurvivalProgression.Goal> ahead = new ArrayList<>();
        for (int task = grind.completed(); task < taskGoals.size(); task++) if (!needless.get(task)) ahead.add(taskGoals.get(task));
        return ahead;
    }

    /** The blocks of a building that are not there. In one that was finished once, whatever stands in place of a block was put there by the player. */
    private List<SurvivalBlueprint.Placement> open(SurvivalProgression.Goal building) {
        List<SurvivalBlueprint.Placement> print = switch (building.kind()) {
            case HOUSE -> SurvivalBlueprint.house(building.count() > 1);
            case PORTAL -> SurvivalBlueprint.portal();
            default -> SurvivalBlueprint.enchantingArea();
        };
        BlockPos at = switch (building.kind()) { case HOUSE -> base; case PORTAL -> portal(); default -> enchanting(); };
        boolean reached = grind.reached.contains(building);
        // Seen from the Nether, or from far off, it has to do what is remembered.
        if (!athome() || print.stream().anyMatch(block -> !grind.loaded(at.offset(block.x(), block.y(), block.z())))) return reached ? List.of() : print;
        return print.stream().filter(block -> {
            BlockPos pos = at.offset(block.x(), block.y(), block.z());
            return !PlaceTask.stands(grind, pos, block.item()) && (!reached || grind.client.level.getBlockState(pos).canBeReplaced());
        }).toList();
    }

    Map<String, Integer> lacking(SurvivalProgression.Goal building) {
        Map<String, Integer> lacking = new java.util.LinkedHashMap<>();
        for (var block : open(building)) lacking.merge(block.item(), 1, Integer::sum);
        return lacking;
    }

    private boolean athome() { return grind.client.level.dimension() == Level.OVERWORLD; }

    private final SurvivalProgression.Progress progress = new SurvivalProgression.Progress() {
        @Override public int carried(String item) { return grind.items.count(item); }
        @Override public int stored(String item) { return grind.storage.stored().getOrDefault(item, 0); }
        @Override public int meals() { return FoodTask.meals(grind); }
        @Override public boolean has(SurvivalProgression.Goal gear) { return gearSatisfied(grind, gear.item(), gear.count()); }
        @Override public boolean reached(SurvivalProgression.Goal goal) { return grind.reached.contains(goal); }
        @Override public Map<String, Integer> lacking(SurvivalProgression.Goal building) { return SurvivalTasks.this.lacking(building); }
        @Override public boolean lit() {
            BlockPos inside = portal().offset(1, 1, 0);
            if (athome() && grind.loaded(inside)) return grind.client.level.getBlockState(inside).is(Blocks.NETHER_PORTAL);
            return grind.reached.stream().anyMatch(goal -> goal.kind() == SurvivalProgression.Kind.PORTAL);
        }
        @Override public int enchanted() {
            int enchanted = 0;
            for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) if (EnchantTask.done(grind.inventory.stackAt(slot))) enchanted++;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) if (EnchantTask.done(grind.inventory.equipped(slot))) enchanted++;
            return enchanted;
        }
    };

    /** In the place of a task that turned out not to be needed. */
    private record Needless(String name) implements TaskRunner.Task {
        @Override public boolean satisfied() { return true; }
        @Override public boolean tick() { return true; }
    }

    /** Something that is done at the base, or with what only the Overworld has. From the Nether it is a way through the portal first. */
    private TaskRunner.Task atHome(TaskRunner.Task task) {
        return new TaskRunner.Task() {
            @Override public String name() { return task.name(); }
            @Override public boolean satisfied() { return (athome() || task instanceof FoodTask) && task.satisfied(); }
            @Override public boolean tick() { return !athome() && cross(false) || task.tick(); }
            @Override public String blockedReason() { return task.blockedReason(); }
            @Override public String failureReason() { return task.failureReason(); }
            @Override public int budgetTicks() { return task.budgetTicks(); }
            @Override public void cancel() { task.cancel(); }
        };
    }

    /** Sets off for the other side of the campaign's own portal. {@link #maintain} sees to it from then on, and the task that asked waits. */
    boolean cross(boolean entering) {
        if (crossing == null || crossing.entering != entering) {
            if (crossing != null) crossing.cancel();
            crossing = null;
            GrindExecutor.LOGGER.info("AutoGrind goes {} for {}", entering ? "into the Nether" : "home to the Overworld", grind.currentTask());
            grind.travel.cancelAutomation();
            crossing = new DimensionTask(entering);
        }
        return true;
    }

    /** What there is to be told about that, or null. */
    String crossing() { return crossing == null ? null : crossing.name(); }

    /** One tick of that. True while it takes. */
    private boolean crosses() {
        if (crossing == null) return false;
        if (crossing.satisfied()) { crossing = null; return false; }
        if (grind.stations.closeOwnedStationMenu()) return true;
        boolean going = crossing.tick();
        String reason = crossing.blockedReason() != null || going ? crossing.blockedReason() : "Could not mend the portal; see to it, then .grind resume.";
        if (reason != null) { crossing.cancel(); crossing = null; grind.pause(reason); }
        return true;
    }

    /**
     * What has to be seen to before the work goes on: something to eat, and room to carry things.
     *
     * @return true when this tick went into that
     */
    boolean maintain() {
        var food = grind.client.player.getFoodData();
        if (!OpenScreens.stops(grind.client)) {
            // Nothing heals below eighteen, so with a wound it is worth eating sooner.
            if (grind.foraging == null && (food.getFoodLevel() <= (grind.client.player.getHealth() < 16 ? 17 : 14) || eating)) {
                if (grind.eat(20)) { eating = true; return true; }
                eating = false;
            }
            if (crosses()) return true;
            // Out of food and running down, or too hungry for a wound to heal. Getting some comes before everything else there is to do.
            if (food.getFoodLevel() <= 6 && !grind.canEat() && grind.looksForFood() || grind.hungry()) return grind.forage();
        }
        // Whatever it cooks at is open meanwhile, and that is no reason to leave off.
        if (grind.foraging != null) return grind.forage();
        return maintainInventory();
    }
    private int freeSlots() {
        int free = 0;
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++)
            if (grind.inventory.stackAt(slot).isEmpty()) free++;
        return free;
    }
    private boolean maintainInventory() {
        if (storageWork == null) {
            if (freeSlots() >= 2 || grind.inventory.transfers().busy()) return false;
            if (OpenScreens.packTaken(grind.client) && !grind.stations.closeOwnedStationMenu()) return false;
            grind.travel.cancelAutomation();
            if (grind.storage.chests().isEmpty() || grind.client.level.dimension() != Level.OVERWORLD) {
                // No chest to take things to. What the campaign has no use for goes over the shoulder.
                int slot = junk();
                if (slot >= 0) { grind.inventory.transfers().dropSlot(OWNER, PRIORITY, InventoryTransfers.menuSlot(slot), true); return true; }
                grind.pause("Inventory nearly full of things worth keeping: free two slots, then .grind resume. Base storage is not built yet or unavailable in this dimension.");
                return true;
            }
            storageWork = new TaskRunner();
            storageWork.start(List.of(new StorageTask(grind, grind.storage.chests(), pressureReserves())));
        }
        if (storageWork.state() == TaskRunner.State.NEEDS_MOVEMENT) storageWork.resume();
        storageWork.tick();
        if (storageWork.state() == TaskRunner.State.NEEDS_MOVEMENT) grind.pause(storageWork.blockedReason());
        else if (storageWork.state() == TaskRunner.State.FAILED) {
            String reason = storageWork.failure(); storageWork = null;
            grind.pause("Base storage failed: " + reason + "; resolve access and .grind resume.");
        } else if (storageWork.state() == TaskRunner.State.DONE) {
            storageWork = null;
            if (freeSlots() < 2) grind.pause("Storage could not free two slots while preserving campaign supplies; free space manually, then .grind resume.");
        }
        return true;
    }
    /** What the goals still open will take in stone, with the houses among them. */
    int stoneNeeded() {
        List<SurvivalProgression.Goal> ahead = ahead();
        int needed = GrindStoragePolicy.remainingReserves(ahead, 0, goal -> gearSatisfied(grind, goal.item(), goal.count())).getOrDefault(GrindBook.COBBLESTONE, 0);
        for (var goal : new java.util.LinkedHashSet<>(ahead)) if (goal.kind() == SurvivalProgression.Kind.HOUSE) needed += lacking(goal).getOrDefault(GrindBook.COBBLESTONE, 0);
        return Math.min(128, needed);
    }
    /** The slot holding what is easiest to do without, or -1 when all of it is wanted. */
    private int junk() {
        Map<String, Integer> reserves = pressureReserves();
        java.util.Set<String> usable = grind.items.carried().keySet();
        int best = -1, least = Integer.MAX_VALUE;
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) {
            ItemStack stack = grind.inventory.stackAt(slot);
            if (stack.isEmpty() || stack.has(DataComponents.CUSTOM_NAME) || stack.isEnchanted()) continue;
            String item = GrindBook.generic(id(stack));
            boolean useless = GrindStoragePolicy.worthless(item) || GrindStoragePolicy.outclassed(item, usable);
            if (!useless && (safeFood(id(stack)) || hunted(id(stack)) || GrindStoragePolicy.category(item) == 1)) continue;
            int keep = Math.max(GrindStoragePolicy.reserve(item), reserves.getOrDefault(item, 0));
            // A stack of dirt is kept for the way: that is what gaps are bridged with.
            if (item.equals("dirt") && grind.items.count(item) - stack.getCount() < 16) continue;
            int worth = useless ? 0 : keep == Integer.MAX_VALUE || grind.items.count(item) - stack.getCount() < keep ? Integer.MAX_VALUE : 1;
            if (worth < least) { least = worth; best = slot; }
        }
        return least == Integer.MAX_VALUE ? -1 : best;
    }
    private Map<String, Integer> pressureReserves() {
        List<SurvivalProgression.Goal> ahead = ahead();
        Map<String, Integer> remaining = GrindStoragePolicy.remainingReserves(ahead, 0,
                goal -> gearSatisfied(grind, goal.item(), goal.count()));
        if (tier == SurvivalProgression.Tier.MAX) {
            // Debris and diamonds gathered earlier are still needed by later smithing/copying.
            int templates = grind.items.count("netherite_upgrade_smithing_template");
            ahead.stream().filter(goal -> goal.item().equals("netherite_upgrade_smithing_template")).findFirst().ifPresent(goal ->
                    remaining.merge("diamond", Math.max(0, goal.count() - Math.max(1, templates)) * 7, Math::max));
            remaining.merge("lapis_lazuli", 24, Math::max);
        }
        grind.campaignReserves.forEach((item, count) -> remaining.merge(item, count, Math::max));
        return Map.copyOf(remaining);
    }
    void cancel() {
        if (storageWork != null) storageWork.cancel();
        if (crossing != null) crossing.cancel();
        storageWork = null; crossing = null; eating = false;
    }
    static String id(ItemStack stack) { return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(); }
    static boolean safeFood(String item) { return GrindBook.food(item); }
    static BlockPos freeStationPosition(GrindExecutor g) {
        BlockPos feet = g.client.player.blockPosition();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos pos = feet.relative(direction);
            if (!g.client.level.getBlockState(pos).isAir() || !g.client.level.getBlockState(pos.above()).isAir()
                    || !g.client.level.getFluidState(pos).isEmpty()
                    || g.client.level.getBlockState(pos.below()).getCollisionShape(g.client.level, pos.below()).isEmpty()) continue;
            return pos;
        }
        return null;
    }
    static boolean hunted(String item) { return Set.of("beef", "porkchop", "chicken", "mutton", "leather").contains(item); }
    static boolean gearSatisfied(GrindExecutor g, String item, int count) {
        if (g.items.count(item) >= count) return true;
        String[] bits = item.split("_", 2);
        if (count != 1 || bits.length != 2) return false;
        List<String> tiers = List.of("wooden", "stone", "iron", "diamond", "netherite");
        int current = tiers.indexOf(bits[0]);
        if (current < 0) return false;
        for (int i = current + 1; i < tiers.size(); i++) if (g.items.count(tiers.get(i) + "_" + bits[1]) > 0) return true;
        return false;
    }

    static class ItemGoalTask implements TaskRunner.Task {
        final GrindExecutor g;
        final String item;
        final int wanted;
        final boolean allowUpgrade;
        /** False where taking stock back would defeat the goal, such as mining coal for experience. */
        boolean useStorage = true;
        TaskRunner work;
        WithdrawTask withdraw;
        int withdrawals;
        int replans;
        String blocked;
        String failure;
        private net.minecraft.resources.ResourceKey<Level> plannedIn;
        ItemGoalTask(GrindExecutor g, String item, int wanted, boolean allowUpgrade) {
            this.g = g; this.item = item; this.wanted = wanted; this.allowUpgrade = allowUpgrade;
        }
        public String name() {
            String step = withdraw != null ? withdraw.name() : work != null ? work.currentTask() : null;
            return "get " + wanted + " " + item + (step != null ? ": " + step : "");
        }
        public boolean satisfied() {
            boolean done = !g.inventory.transfers().owns(OWNER)
                    && (allowUpgrade ? gearSatisfied(g, item, wanted) : g.items.count(item) >= wanted);
            if (done && withdraw != null) { withdraw.cancel(); withdraw = null; }
            if (done && work != null) { work.cancel(); work = null; g.travel.cancelAutomation(); g.stations.closeOwnedStationMenu(); }
            return done;
        }
        public int budgetTicks() { return 240_000; }
        public boolean tick() {
            blocked = null;
            g.campaignReserves = GrindStoragePolicy.reservesFor(item, wanted);
            // On the other side of a portal there are other chests and tables, and what was planned over there says nothing.
            if (plannedIn != g.client.level.dimension()) {
                plannedIn = g.client.level.dimension();
                if (withdraw != null) withdraw.cancel();
                if (work != null) work.cancel();
                withdraw = null; work = null;
            }
            if (withdraw != null) {
                if (!withdraw.satisfied()) { boolean result = withdraw.tick(); blocked = withdraw.blockedReason(); return result; }
                withdraw = null;
            }
            if (work == null || work.state() == TaskRunner.State.DONE) {
                Map<String, Integer> have = g.items.planningInventory(item);
                // Stored supplies first: a trip to base storage beats gathering what is already there.
                if (useStorage && withdrawals < MAX_WITHDRAWALS) {
                    List<BlockPos> chests = g.storage.worthVisiting(item, wanted, have);
                    if (!chests.isEmpty()) {
                        withdrawals++;
                        withdraw = new WithdrawTask(g, item, wanted, chests);
                        return true;
                    }
                }
                work = new TaskRunner();
                work.start(g.createTasks(GrindExecutionPlan.plan(item, wanted, have,
                        g.stations.near(GrindExecutor.Station.TABLE), g.stations.near(GrindExecutor.Station.FURNACE)), have));
            }
            if (work.state() == TaskRunner.State.NEEDS_MOVEMENT) work.resume();
            work.tick();
            if (work.state() == TaskRunner.State.NEEDS_MOVEMENT) blocked = work.blockedReason();
            if (work.state() == TaskRunner.State.FAILED) {
                failure = work.failure();
                // The world changed under the plan. A new one from what is carried now usually works.
                if (g.autoTravel && failure != null && ++replans <= 3 || failure != null && failure.contains("no carried pickaxe") && ++replans <= 3) {
                    GrindExecutor.LOGGER.info("AutoGrind plans {} again: {}", item, failure);
                    work.cancel(); work = null; failure = null; return true;
                }
                return false;
            }
            return true;
        }
        public String blockedReason() { return blocked; }
        public String failureReason() { return failure; }
        public void cancel() {
            if (withdraw != null) withdraw.cancel();
            if (work != null) work.cancel();
            g.travel.cancelAutomation(); g.stations.closeOwnedStationMenu();
        }
    }

    /** A goal re-plans when a sub-plan finishes short; this bounds how often that sends it to storage. */
    static final int MAX_WITHDRAWALS = 3;

    /**
     * Takes back from base storage what a goal needs before it gathers. What to take is worked out
     * again from each chest's live contents once it is open, so a stale record costs a visit, never
     * a wrong click. Renamed, enchanted and nearly broken stacks stay, and a stack only goes into an
     * empty slot while {@link GrindStorage#KEEP_FREE_SLOTS} would remain free.
     *
     * <p>Storage is a shortcut, never a new reason to stop: a chest that cannot be reached or opened
     * is skipped, and whatever was not taken is gathered as before.
     */
    static final class WithdrawTask implements TaskRunner.Task {
        final GrindExecutor g; final String item; final int wanted; final List<BlockPos> chests;
        int chest; int ticks; OpenTask open;
        /** Ticks for the way there, at a walk and with something in it to go round. */
        private final int walk;
        WithdrawTask(GrindExecutor g, String item, int wanted, List<BlockPos> chests) {
            this.g = g; this.item = item; this.wanted = wanted; this.chests = List.copyOf(chests);
            walk = 10 * (int) Math.sqrt(chests.stream().mapToDouble(chest -> chest.distSqr(g.client.player.blockPosition())).max().orElse(0));
        }
        public String name() { return "take stored supplies from chest " + Math.min(chest + 1, chests.size()) + "/" + chests.size(); }
        public boolean satisfied() { return chest >= chests.size() && !g.inventory.transfers().owns(OWNER); }
        public int budgetTicks() { return 2_400 + walk; }
        public boolean tick() {
            if (chest >= chests.size()) return true;
            // Ticked by its goal rather than a TaskRunner, so it enforces its own budget.
            if (++ticks > budgetTicks()) {
                GrindExecutor.LOGGER.info("AutoGrind gave up taking stored supplies for {} after {} ticks", item, budgetTicks());
                g.inventory.transfers().release(OWNER); next(); chest = chests.size(); return true;
            }
            if (g.inventory.transfers().busy()) return true;
            BlockPos pos = chests.get(chest);
            if (open == null) open = new OpenTask(g, pos, ChestMenu.class);
            if (!open.satisfied()) {
                open.tick();
                if (open.blockedReason() != null) {
                    GrindExecutor.LOGGER.info("AutoGrind skipped storage chest {}: {}", GrindExecutor.coordinates(pos), open.blockedReason());
                    next();
                }
                return true;
            }
            ChestMenu menu = (ChestMenu) g.client.player.containerMenu;
            g.storage.observe(pos, menu);
            Map<String, Integer> take = GrindWithdrawal.plan(item, wanted, g.items.planningInventory(item),
                    g.storage.seen(pos), GrindBook.recipes());
            int slots = Math.min(menu.getRowCount() * 9, menu.slots.size());
            for (var entry : take.entrySet()) {
                for (int slot = 0; slot < slots; slot++) {
                    ItemStack stored = menu.getSlot(slot).getItem();
                    if (!GrindStorage.withdrawable(stored) || GrindItems.countStack(stored, entry.getKey()) == 0) continue;
                    int destination = destination(stored);
                    if (destination < 0) { next(); return true; }
                    ItemStack held = g.inventory.stackAt(destination);
                    int room = held.isEmpty() ? stored.getMaxStackSize() : held.getMaxStackSize() - held.getCount();
                    int amount = Math.min(Math.min(entry.getValue(), stored.getCount()), room);
                    int target = InventoryTransfers.chestMenuSlot(destination, menu.getRowCount());
                    List<ContainerTransferController.Click> clicks = new ArrayList<>();
                    clicks.add(new ContainerTransferController.Click(slot, 0));
                    if (amount == stored.getCount() && held.isEmpty()) clicks.add(new ContainerTransferController.Click(target, 0));
                    else {
                        for (int n = 0; n < amount; n++) clicks.add(new ContainerTransferController.Click(target, 1));
                        if (amount < stored.getCount()) clicks.add(new ContainerTransferController.Click(slot, 0));
                    }
                    g.inventory.transfers().beginClicks(OWNER, PRIORITY, menu.containerId, clicks.toArray(ContainerTransferController.Click[]::new), 0);
                    return true;
                }
            }
            next();
            return true;
        }
        /** A partial stack of the same item first, then an empty slot outside the hotbar, then the hotbar. */
        private int destination(ItemStack stored) {
            for (int index = 0; index < InventoryTransfers.INVENTORY_SIZE; index++) {
                ItemStack held = g.inventory.stackAt(index);
                if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, stored) && held.getCount() < held.getMaxStackSize()) return index;
            }
            int free = 0;
            for (int index = 0; index < InventoryTransfers.INVENTORY_SIZE; index++) if (g.inventory.stackAt(index).isEmpty()) free++;
            if (free <= GrindStorage.KEEP_FREE_SLOTS) return -1;
            for (int index = InventoryTransfers.HOTBAR_SIZE; index < InventoryTransfers.INVENTORY_SIZE; index++) if (g.inventory.stackAt(index).isEmpty()) return index;
            for (int index = 0; index < InventoryTransfers.HOTBAR_SIZE; index++) if (g.inventory.stackAt(index).isEmpty()) return index;
            return -1;
        }
        private void next() { g.stations.closeOwnedStationMenu(); chest++; open = null; }
        public void cancel() { g.inventory.transfers().release(OWNER); g.stations.closeOwnedStationMenu(); g.travel.cancelMovement(); }
    }

    static final class EquipTask implements TaskRunner.Task {
        final GrindExecutor g;
        EquipTask(GrindExecutor g) { this.g = g; }
        int candidate() {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                int index = g.inventory.findBestArmor(slot, 0, true, false);
                if (index >= 0) return index;
            }
            if (!g.inventory.equipped(EquipmentSlot.OFFHAND).is(net.minecraft.world.item.Items.SHIELD))
                return g.inventory.findInventory(s -> s.is(net.minecraft.world.item.Items.SHIELD));
            return -1;
        }
        public String name() { return "equip upgrades and shield"; }
        public boolean satisfied() { return candidate() < 0 && !g.inventory.transfers().owns(OWNER); }
        public boolean tick() {
            if (g.stations.closeOwnedStationMenu() || g.inventory.transfers().busy()) return true;
            int source = candidate(); if (source < 0) return true;
            EquipmentSlot slot = InventoryService.equipmentSlotOf(g.inventory.stackAt(source));
            int target = switch (slot == null ? EquipmentSlot.OFFHAND : slot) {
                case HEAD -> 5; case CHEST -> 6; case LEGS -> 7; case FEET -> 8; default -> 45;
            };
            g.inventory.transfers().begin(OWNER, PRIORITY, InventoryTransfers.equipPlan(source, target), 0);
            return true;
        }
        public void cancel() { g.inventory.transfers().release(OWNER); }
    }

    /** Everything raw that a stage needs, fetched before it starts. Its goals then only have to make things. */
    static final class SupplyTask implements TaskRunner.Task {
        final GrindExecutor g; final String stage; final List<SurvivalProgression.Goal> goals;
        ItemGoalTask work; Map<String, Integer> missing; int looked;
        SupplyTask(GrindExecutor g, String stage, List<SurvivalProgression.Goal> goals) { this.g = g; this.stage = stage; this.goals = List.copyOf(goals); }
        private Map<String, Integer> missing() {
            Map<String, Integer> have = g.items.planningInventory("");
            int tier = have.entrySet().stream().filter(entry -> entry.getValue() > 0).mapToInt(entry -> GrindExecutionPlan.pickaxeTier(entry.getKey())).max().orElse(0);
            // Whichever goal takes it goes to the chest for it.
            g.storage.stored().forEach((item, count) -> have.merge(item, count, Integer::sum));
            List<SurvivalProgression.Goal> open = goals.stream().filter(goal -> goal.kind() != SurvivalProgression.Kind.ITEM || !gearSatisfied(g, goal.item(), goal.count())).toList();
            return GrindSupplies.missing(GrindSupplies.asked(open, g::lacking), have, tier);
        }
        public String name() { return "supplies for " + stage + (work == null ? "" : ": " + work.name()); }
        public boolean satisfied() {
            if (work != null || g.inventory.transfers().owns(OWNER)) return false;
            // Worked out again only now and then: it runs the whole planner.
            if (missing == null || --looked <= 0) { missing = missing(); looked = 20; }
            return missing.isEmpty();
        }
        public int budgetTicks() { return 240_000; }
        public boolean tick() {
            if (work == null) {
                if (missing == null || missing.isEmpty()) return true;
                var next = missing.entrySet().iterator().next();
                // No more at once than can be carried; the rest is another entry on the next list.
                work = new ItemGoalTask(g, next.getKey(), g.items.count(next.getKey()) + Math.min(192, next.getValue()), false);
            }
            if (work.satisfied()) { work = null; missing = null; return true; }
            return work.tick();
        }
        public String blockedReason() { return work == null ? null : work.blockedReason(); }
        public String failureReason() { return work == null ? null : work.failureReason(); }
        public void cancel() { if (work != null) work.cancel(); work = null; }
    }

    /** Digs away the hill, trees and grass that stand where a building goes. Never anything somebody built. */
    static final class LevelTask implements TaskRunner.Task {
        final GrindExecutor g; final BlockPos origin; final List<SurvivalBlueprint.Placement> volume;
        List<BlockPos> cells; boolean done; int rounds; String blocked;
        LevelTask(GrindExecutor g, BlockPos origin, List<SurvivalBlueprint.Placement> volume) { this.g = g; this.origin = origin; this.volume = volume; }
        private List<BlockPos> inTheWay() {
            List<BlockPos> found = new ArrayList<>();
            for (var cell : volume) {
                BlockPos pos = origin.offset(cell.x(), cell.y(), cell.z());
                var state = g.client.level.getBlockState(pos);
                // The frame of a portal is as natural as the ground, as far as its kind can tell.
                if (g.loaded(pos) && !state.canBeReplaced() && !state.is(Blocks.OBSIDIAN) && !state.is(Blocks.NETHER_PORTAL) && !g.protectedBlock(pos) && g.buildings.mayGo(pos)) found.add(pos);
            }
            return found;
        }
        public String name() { return "clear the building plot" + (cells == null ? "" : ", " + inTheWay().size() + " blocks left"); }
        public boolean satisfied() { return done; }
        public int budgetTicks() { return 60_000; }
        public boolean tick() {
            blocked = null;
            if (!g.loaded(origin)) { if (!g.travel.moveNear(origin)) blocked = g.travel.movementProblem("Go to the building plot at " + GrindExecutor.coordinates(origin) + "."); return true; }
            if (cells == null) {
                cells = inTheWay();
                if (cells.isEmpty()) { done = true; return true; }
                if (++rounds > 3) { done = true; return true; }
                g.travel.cancelMovement();
            }
            // Leaves drop and sand falls while it works, so it looks once more after every round.
            if (g.travel.clear(cells)) cells = null;
            return true;
        }
        public String blockedReason() { return blocked; }
        public void cancel() { g.travel.cancelAutomation(); cells = null; }
    }

    /**
     * So many meals: hunts whatever animal is nearest until there is meat enough, and then cooks all of
     * it, each kind in one go.
     */
    static final class FoodTask implements TaskRunner.Task {
        static final List<String> MEATS = List.of("beef", "porkchop", "mutton", "chicken");
        final GrindExecutor g; final int wanted;
        HuntTask hunt; ItemGoalTask supply; TaskRunner cooking; int looked; String blocked, failure;
        FoodTask(GrindExecutor g, int wanted) { this.g = g; this.wanted = wanted; }
        private int foodCount() { return meals(g); }
        /** Bread is a meal, and so is anything better. Of berries and the like it takes a few. */
        static int meals(GrindExecutor g) {
            double meals = 0;
            for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) {
                ItemStack stack = g.inventory.stackAt(slot);
                var food = stack.get(DataComponents.FOOD);
                if (food != null && safeFood(id(stack))) meals += stack.getCount() * Math.min(1, food.nutrition() / 5.0);
            }
            return (int) (meals + 1e-6);
        }
        private int raw() { return MEATS.stream().mapToInt(g.items::count).sum(); }
        public String name() {
            String step = supply != null ? supply.name() : cooking != null ? cooking.currentTask() : hunt != null ? hunt.name() : null;
            return "food reserve " + foodCount() + "/" + wanted + (step == null ? "" : ": " + step);
        }
        public boolean satisfied() {
            if (foodCount() < wanted || g.inventory.transfers().owns(OWNER)) return false;
            stop();
            return true;
        }
        public int budgetTicks() { return 70_000; }
        public boolean tick() {
            blocked = null;
            if (supply != null) {
                if (supply.satisfied()) { supply = null; return true; }
                boolean going = supply.tick(); blocked = supply.blockedReason(); failure = supply.failureReason(); return going;
            }
            if (cooking != null) return cook();
            if (foodCount() + raw() >= wanted) { startCooking(); return true; }
            int bread = g.items.count("wheat") / 3;
            if (bread > 0) { supply = new ItemGoalTask(g, "bread", g.items.count("bread") + Math.min(bread, wanted - foodCount()), false); return true; }
            return hunt();
        }
        private boolean hunt() {
            // One animal at a time, and always the nearest, so a pig on the way to the cows is not walked past.
            if (hunt == null || hunt.satisfied() || ++looked % 40 == 0 && hunt.drop == null) {
                String near = nearestMeat(), meat = near != null ? near : hunt != null ? hunt.item : "beef";
                if (hunt == null || hunt.satisfied() || !hunt.item.equals(meat) && !inSight(hunt.item)) {
                    if (hunt != null) hunt.cancel();
                    hunt = new HuntTask(g, meat, g.items.count(meat) + 1);
                }
            }
            boolean going = hunt.tick();
            blocked = hunt.blockedReason();
            return going;
        }
        private void startCooking() {
            if (hunt != null) { hunt.cancel(); hunt = null; }
            for (String meat : MEATS) {
                int count = g.items.count(meat), coal = Math.ceilDiv(count, 8);
                if (count == 0) continue;
                if (g.items.count(GrindBook.COAL) < coal) { supply = new ItemGoalTask(g, GrindBook.COAL, coal, false); return; }
                cooking = new TaskRunner();
                cooking.start(List.of(new GrindOffhandTask(g, Set.of(GrindBook.COAL)), new GrindOpenStationTask(g, GrindExecutor.Station.FURNACE),
                        new GrindSmeltTask(g, "cooked_" + meat, g.items.count("cooked_" + meat) + count, count, coal)));
                return;
            }
        }
        private boolean cook() {
            if (cooking.state() == TaskRunner.State.NEEDS_MOVEMENT) cooking.resume();
            cooking.tick();
            if (cooking.state() == TaskRunner.State.NEEDS_MOVEMENT) blocked = cooking.blockedReason();
            if (cooking.state() == TaskRunner.State.DONE) { cooking = null; g.stations.closeOwnedStationMenu(); }
            else if (cooking.state() == TaskRunner.State.FAILED) { failure = cooking.failure(); cooking = null; return false; }
            return true;
        }
        /** What the nearest animal in sight is made of, or null when there is none. */
        private String nearestMeat() {
            String best = null; double nearest = HuntTask.SIGHT * HuntTask.SIGHT;
            for (var entity : g.client.level.entitiesForRendering()) if (entity instanceof LivingEntity animal) {
                double far = animal.distanceToSqr(g.client.player);
                for (String meat : MEATS) if (far < nearest && HuntTask.gives(animal, meat)) { nearest = far; best = meat; }
            }
            return best;
        }
        private boolean inSight(String meat) {
            for (var entity : g.client.level.entitiesForRendering())
                if (entity instanceof LivingEntity animal && animal.distanceToSqr(g.client.player) < HuntTask.SIGHT * HuntTask.SIGHT && HuntTask.gives(animal, meat)) return true;
            return false;
        }
        private void stop() {
            if (supply != null) supply.cancel();
            if (hunt != null) hunt.cancel();
            if (cooking != null) { cooking.cancel(); g.stations.closeOwnedStationMenu(); }
            supply = null; hunt = null; cooking = null;
        }
        public String blockedReason() { return blocked; }
        public String failureReason() { return failure; }
        public void cancel() { stop(); }
    }

    static final class HuntTask implements TaskRunner.Task {
        /** Animals further than this are not chased, even when the client has them loaded. */
        static final double SIGHT = 64;
        /**
         * Where to look when no animal is in sight, relative to where the search began: eight
         * points on a ring 48 blocks out, then eight on a ring at 96, clockwise from east. Walking
         * the first ring brings everything within about 110 blocks into sight.
         */
        static final int[][] LOOKOUTS = lookouts(48, 96);
        /**
         * How far from where the animal died its drops are looked for. Death drops leave with a
         * random push and routinely land two or three blocks away, outside pickup range of the
         * spot itself.
         */
        static final double LOOT_RADIUS = 6;
        final GrindExecutor g; final String item; final int wanted;
        LivingEntity target;
        BlockPos drop;
        int wait;
        String blocked;
        BlockPos searchOrigin;
        int lookout;
        HuntTask(GrindExecutor g, String item, int wanted) { this.g = g; this.item = item; this.wanted = wanted; }
        public String name() { return "hunt " + item + " " + g.items.count(item) + "/" + wanted; }
        public boolean satisfied() { if (g.items.count(item) < wanted) return false; g.travel.cancelMovement(); return true; }
        public int budgetTicks() { return 24_000; }
        boolean matches(LivingEntity e) { return gives(e, item); }
        static boolean gives(LivingEntity e, String item) {
            if (!e.isAlive() || e.hasCustomName() || !(e instanceof Animal a) || a.isBaby()) return false;
            String type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
            return switch (item) { case "beef", "leather" -> type.equals("cow"); case "porkchop" -> type.equals("pig");
                case "mutton" -> type.equals("sheep"); default -> type.equals("chicken"); };
        }
        public boolean tick() {
            blocked = null;
            if (g.stations.closeOwnedStationMenu()) return true;
            if (OpenScreens.stops(g.client)) { blocked = "Close the inventory or chest you have open before hunting."; return true; }
            var elsewhere = g.whereFor(item);
            if (elsewhere != null) { if (!g.sendTo(elsewhere)) blocked = g.noneHere(item); return true; }
            if ((blocked = g.packFull(item)) != null) { g.travel.cancelMovement(); return true; }
            if (hurt() && drop == null && !g.guard.safeToHunt()) {
                g.travel.cancelMovement();
                blocked = TOO_DANGEROUS;
                return true;
            }
            if (target != null && !target.isAlive()) { drop = target.blockPosition(); target = null; wait = 0; }
            if (drop != null) {
                // Walk to the drop itself while one is lying there; only near the death spot once none is. Near is
                // not enough for the drop: in the next block it can still be too far away to be picked up.
                ItemEntity loot = nearestLoot();
                BlockPos goal = loot != null ? loot.blockPosition() : drop;
                boolean there = loot != null ? inReach(loot) : g.client.player.position().distanceToSqr(Vec3.atCenterOf(goal)) <= 2.5;
                if (!there) {
                    if (!g.travel.moveBeside(goal, loot != null ? 0 : 1)) blocked = g.travel.movementProblem("Walk over animal drops at " + GrindExecutor.coordinates(goal) + ", then .grind resume.");
                    return true;
                }
                g.travel.cancelMovement();
                if (++wait < 40) return true;
                drop = null;
            }
            if (target == null || !matches(target)) {
                target = null; double nearest = SIGHT * SIGHT;
                for (var entity : g.client.level.entitiesForRendering()) if (entity instanceof LivingEntity e && matches(e) && !(hurt() && g.guard.watched(e))) {
                    double d = e.distanceToSqr(g.client.player); if (d < nearest) { nearest = d; target = e; }
                }
                if (target == null) { search(); return true; }
            }
            if (g.client.player.getEyePosition().distanceToSqr(target.getBoundingBox().getCenter()) > 9
                    || !g.client.player.hasLineOfSight(target)) {
                if (!g.travel.moveBeside(target.blockPosition(), 2)) blocked = g.travel.movementProblem("Move within sight of the animal at " + GrindExecutor.coordinates(target.blockPosition()) + ".");
                return true;
            }
            g.travel.cancelMovement();
            int weapon = g.inventory.findBestWeapon(ItemScoring.TargetFamily.GENERIC, 0.5, 1);
            if (weapon >= 0 && !g.inventory.select(OWNER, PRIORITY, weapon, false, true)) return true;
            g.reach.aimAt(target.getBoundingBox().getCenter(), Gaze.Pace.BRISK);
            if (!g.reach.aimedAt(target) || g.client.player.getAttackStrengthScale(0.5f) < 1) return true;
            MeleeSwing.attack(g.client, target);
            return true;
        }
        /** Out for food because of a wound that does not heal. One more blow may be the last then. */
        private boolean hurt() { return g.foraging != null && g.client.player.getHealth() <= GrindGuard.HURT; }
        static final String TOO_DANGEROUS = "it is dark or there are monsters about, and too little health is left to go hunting";

        /** The nearest dropped stack of the hunted item within {@link #LOOT_RADIUS} of where the animal died. */
        private ItemEntity nearestLoot() {
            Vec3 death = Vec3.atCenterOf(drop);
            ItemEntity best = null; double nearest = LOOT_RADIUS * LOOT_RADIUS;
            for (var entity : g.client.level.entitiesForRendering()) {
                if (!(entity instanceof ItemEntity stack) || !stack.isAlive() || !item.equals(id(stack.getItem()))) continue;
                double d = stack.position().distanceToSqr(death);
                if (d <= nearest) { nearest = d; best = stack; }
            }
            return best;
        }
        /** Whether the game would pick it up from here, by the same boxes the game goes by. */
        private boolean inReach(ItemEntity loot) {
            return g.client.player.getBoundingBox().inflate(1, 0.5, 1).intersects(loot.getBoundingBox());
        }
        /**
         * With automatic travel on, walk the lookouts until an animal comes into sight; without it, or once
         * every lookout has been visited, pause for the player. A lookout that cannot be reached is
         * skipped. Finding an animal keeps the place in the round, so the next one continues it.
         */
        private void search() {
            if (!g.autoTravel) {
                blocked = "No loaded animals for " + item + "; travel to animals or supply food, then .grind resume.";
                return;
            }
            if (searchOrigin == null) { searchOrigin = g.client.player.blockPosition(); lookout = 0; }
            // On the way to something else, the first ring will do. With hardly any health left nobody goes looking for ever.
            int last = g.foraging != null && !g.survival ? LOOKOUTS.length / 2 : LOOKOUTS.length;
            if (lookout >= last) {
                g.travel.cancelMovement();
                blocked = "No animals for " + item + " within " + (LOOKOUTS[last - 1][2] + (int) SIGHT)
                        + " blocks of " + GrindExecutor.coordinates(searchOrigin) + "; travel to animals or supply food, then .grind resume.";
                searchOrigin = null;
                return;
            }
            int x = searchOrigin.getX() + LOOKOUTS[lookout][0], z = searchOrigin.getZ() + LOOKOUTS[lookout][1];
            double dx = g.client.player.getX() - (x + 0.5), dz = g.client.player.getZ() - (z + 0.5);
            if (dx * dx + dz * dz <= 9) { lookout++; return; }
            if (!g.travel.moveToColumn(x, z)) {
                GrindExecutor.LOGGER.info("AutoGrind skipped hunting lookout {} {}: {}", x, z, g.travel.movementProblem("could not set off"));
                lookout++;
            }
        }
        /** {x, z, radius} for each lookout, ring by ring, clockwise from east. */
        static int[][] lookouts(int... radii) {
            int[][] result = new int[radii.length * 8][];
            for (int ring = 0; ring < radii.length; ring++) for (int step = 0; step < 8; step++) {
                double angle = Math.PI / 4 * step;
                result[ring * 8 + step] = new int[]{(int) Math.round(Math.cos(angle) * radii[ring]),
                        (int) Math.round(Math.sin(angle) * radii[ring]), radii[ring]};
            }
            return result;
        }
        public String blockedReason() { return blocked; }
        public void cancel() { g.travel.cancelMovement(); g.rotations.release(OWNER); g.inventory.release(OWNER); }
    }

    static final class BuildTask implements TaskRunner.Task {
        final GrindExecutor g; final BlockPos origin; final List<SurvivalBlueprint.Placement> blueprint; final String label;
        int index; PlaceTask placement; ItemGoalTask supply; String blocked;
        BuildTask(GrindExecutor g, BlockPos origin, List<SurvivalBlueprint.Placement> blueprint, String label) {
            this.g = g; this.origin = origin; this.blueprint = blueprint; this.label = label;
        }
        public String name() { return "build " + label + " " + index + "/" + blueprint.size(); }
        public boolean satisfied() { return index >= blueprint.size() && !g.inventory.transfers().owns(OWNER); }
        public int budgetTicks() { return 180_000; }
        public boolean tick() {
            blocked = null;
            // Nested callers can revisit a finished build while their own menu clicks settle.
            if (index >= blueprint.size()) return true;
            if (supply != null) {
                if (!supply.satisfied()) { if (!supply.tick()) return false; blocked = supply.blockedReason(); return true; }
                supply = null; g.stations.closeOwnedStationMenu();
            }
            var next = blueprint.get(index);
            if (placement == null) {
                String item = next.item();
                if (item.endsWith("_door")) {
                    if (g.items.count("planks") + 4 * g.items.count("log") < 6 && g.items.count(g.door()) < 1) { supply = new ItemGoalTask(g, "log", 2, false); return true; }
                    item = g.door();
                }
                placement = new PlaceTask(g, origin.offset(next.x(), next.y(), next.z()), item);
            }
            if (placement.satisfied()) { index++; placement = null; return true; }
            // The last one leaves the pack before it counts as placed. Looking for another then finds the one just put down.
            if (g.items.count(placement.item) < 1 && !placement.issued && !placement.matches()) {
                // Small live batches avoid filling inventory with an entire building's materials.
                int remaining = (int) blueprint.subList(index, blueprint.size()).stream().filter(p -> p.item().equals(next.item())).count();
                supply = new ItemGoalTask(g, placement.item, Math.min(32, remaining), false); return true;
            }
            boolean result = placement.tick(); blocked = placement.blockedReason(); return result;
        }
        public String blockedReason() { return blocked; }
        public String failureReason() { return supply != null ? supply.failureReason() : placement == null ? null : placement.failureReason(); }
        public void cancel() { if (supply != null) supply.cancel(); if (placement != null) placement.cancel(); }
    }

    static final class PlaceTask implements TaskRunner.Task {
        final GrindExecutor g; final BlockPos pos; final String item;
        int confirm; int wait; int attempts; int cleared; int hotbarBefore = -1;
        boolean issued; String blocked; String failure;
        PlaceTask(GrindExecutor g, BlockPos pos, String item) { this.g = g; this.pos = pos.immutable(); this.item = item; }
        boolean matches() { return stands(g, pos, item); }
        static boolean stands(GrindExecutor g, BlockPos pos, String item) {
            String actual = BuiltInRegistries.BLOCK.getKey(g.client.level.getBlockState(pos).getBlock()).getPath();
            return item.equals(GrindBook.generic(actual)) || item.equals(actual) || item.endsWith("_door") && actual.endsWith("_door") || item.equals("torch") && actual.equals("wall_torch");
        }
        public String name() { return "place " + item + " at " + GrindExecutor.coordinates(pos); }
        public boolean satisfied() { boolean done = matches() && (!issued || confirm >= 5); if (done) g.protect(pos); return done; }
        public boolean tick() {
            blocked = null;
            if (matches()) { confirm++; g.travel.cancelMovement(); g.inventory.release(OWNER); g.rotations.release(OWNER); return true; }
            confirm = 0;
            if (!g.loaded(pos)) { if (!g.travel.moveNear(pos)) blocked = g.travel.movementProblem("Load the build plot at " + GrindExecutor.coordinates(pos) + "."); return true; }
            if (g.stations.closeOwnedStationMenu() || g.inventory.transfers().busy()) return true;
            if (OpenScreens.packTaken(g.client)) { blocked = "Close the inventory or chest you have open before building."; return true; }
            if (issued) {
                if (++wait < 40) return true;
                issued = false; attempts++; hotbarBefore = -1;
                if (attempts >= 4) { blocked = "Placement rejected at " + GrindExecutor.coordinates(pos) + "; clear access and .grind resume."; attempts = 0; return true; }
            }
            var there = g.client.level.getBlockState(pos);
            if (!there.canBeReplaced() && !g.protectedBlock(pos) && g.buildings.mayGo(pos) && cleared < 3) {
                if (g.travel.clear(List.of(pos))) cleared++;
                return true;
            }
            if (!there.canBeReplaced()) {
                // Asked to go on, it tries again and does not only look whether it is gone.
                cleared = 0;
                blocked = "Build plot occupied at " + GrindExecutor.coordinates(pos) + "; clear it, then .grind resume."; return true;
            }
            if (g.client.player.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(pos))) {
                if (!g.travel.stepOutOf(pos)) blocked = g.travel.movementProblem("Step out of placement at " + GrindExecutor.coordinates(pos) + "."); return true;
            }
            BlockHitResult hit = placementHit();
            if (hit == null) { if (!g.travel.moveNear(pos)) blocked = g.travel.movementProblem("Move to a visible solid support beside " + GrindExecutor.coordinates(pos) + "."); return true; }
            if (!g.travel.stopHere()) return true;
            int hotbar = g.items.prepareHotbarItem(item);
            if (hotbar == -2) return true;
            if (hotbar < 0) { failure = "missing " + item; return false; }
            if (!g.inventory.select(OWNER, PRIORITY, hotbar, false, true)) return true;
            if (hotbarBefore != hotbar) { hotbarBefore = hotbar; return true; }
            g.reach.aimAt(hit.getLocation()); if (!g.reach.aimedAt(hit.getLocation())) return true;
            g.client.gameMode.useItemOn(g.client.player, InteractionHand.MAIN_HAND, hit);
            issued = true; wait = 0;
            return true;
        }
        BlockHitResult placementHit() {
            Direction[] directions = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};
            for (Direction direction : directions) {
                if ((item.endsWith("_door") || item.equals("torch")) && direction != Direction.DOWN) continue;
                BlockPos support = pos.relative(direction);
                var state = g.client.level.getBlockState(support);
                if (state.getCollisionShape(g.client.level, support).isEmpty()
                        || state.is(Blocks.CHEST) || state.is(Blocks.CRAFTING_TABLE) || state.is(Blocks.FURNACE)
                        || state.is(Blocks.ENCHANTING_TABLE) || state.is(Blocks.SMITHING_TABLE)) continue;
                Vec3 face = Vec3.atCenterOf(support).add(direction.getOpposite().getStepX() * 0.5,
                        direction.getOpposite().getStepY() * 0.5, direction.getOpposite().getStepZ() * 0.5);
                if (g.client.player.getEyePosition().distanceToSqr(face) > 4.5 * 4.5) continue;
                var sight = g.client.level.clip(new net.minecraft.world.level.ClipContext(g.client.player.getEyePosition(),
                        face.add(Vec3.atCenterOf(support).subtract(face).scale(0.001)), net.minecraft.world.level.ClipContext.Block.OUTLINE,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, g.client.player));
                if (sight.getBlockPos().equals(support) && sight.getDirection() == direction.getOpposite())
                    return new BlockHitResult(face, direction.getOpposite(), support, false);
                // Grass in the cell hides what is behind it. A block put on the grass itself takes its place.
                if (sight.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && sight.getBlockPos().equals(pos) && g.client.level.getBlockState(pos).canBeReplaced()) return sight;
            }
            return null;
        }
        public String blockedReason() { return blocked; }
        public String failureReason() { return failure; }
        public void cancel() { g.travel.cancelMovement(); g.inventory.release(OWNER); g.rotations.release(OWNER); }
    }

    /**
     * Puts a table down near the player: beside them, in a niche out of the wall, or on the nearest ground
     * there is, going there for it. Whoever looks for the table finds it by itself once it stands.
     */
    static final class StandTask {
        final GrindExecutor g; final String item; final StationSpots spots;
        PlaceTask place; String blocked;
        StandTask(GrindExecutor g, String item) { this.g = g; this.item = item; spots = new StationSpots(g); }
        void tick() {
            blocked = null;
            if (place == null) {
                if (g.guard.ashoreFirst()) return;
                BlockPos free = freeStationPosition(g);
                if (free == null || spots.givenUp(free) || !spots.vacant(free)) {
                    if (spots.makesRoom()) return;
                    free = spots.ground();
                }
                if (free == null) {
                    spots.forget();
                    blocked = "Stand beside a clear solid surface for the " + item.replace('_', ' ') + ".";
                    return;
                }
                place = new PlaceTask(g, free, item);
            }
            place.tick();
            if (place.blockedReason() == null) return;
            GrindExecutor.LOGGER.info("AutoGrind could not put its {} at {}: {}", item, GrindExecutor.coordinates(place.pos), place.blockedReason());
            spots.giveUp(place.pos);
            cancel();
        }
        void cancel() { if (place != null) place.cancel(); place = null; }
    }

    /** Binds only the specific opened block and records the menu before any transfer. */
    static final class OpenTask implements TaskRunner.Task {
        final GrindExecutor g; final BlockPos pos; final Class<?> menuType;
        boolean issued; int wait; String blocked;
        OpenTask(GrindExecutor g, BlockPos pos, Class<?> menuType) { this.g = g; this.pos = pos; this.menuType = menuType; }
        public String name() { return "open station at " + GrindExecutor.coordinates(pos); }
        public boolean satisfied() {
            if (!issued || !menuType.isInstance(g.client.player.containerMenu)) return false;
            g.stations.ownMenu(); return true;
        }
        public boolean tick() {
            blocked = null;
            if (g.inventory.transfers().busy()) return true;
            if (issued) {
                if (++wait < 40) return true;
                issued = false; blocked = "Station did not open; check access at " + GrindExecutor.coordinates(pos) + "."; return true;
            }
            if (g.stations.closeOwnedStationMenu()) return true;
            if (OpenScreens.packTaken(g.client)) { blocked = "Close the inventory or chest you have open before station access."; return true; }
            BlockHitResult hit = g.reach.hitTarget(pos);
            if (g.guard.swims() && g.travel.moveToUse(pos)) return true;
            if (!g.reach.withinReach(pos) || hit == null) { if (!g.travel.moveNear(pos)) blocked = g.travel.movementProblem("Move within sight of station at " + GrindExecutor.coordinates(pos) + "."); return true; }
            if (!g.travel.stopHere()) return true;
            int slot = -1;
            for (int i = 0; i < 9; i++) if (g.inventory.stackAt(i).isEmpty() || !(g.inventory.stackAt(i).getItem() instanceof net.minecraft.world.item.BlockItem)) { slot = i; break; }
            if (slot < 0) { blocked = "Free a hotbar slot to interact with the station."; return true; }
            if (!g.inventory.select(OWNER, PRIORITY, slot, false, true)) return true;
            g.reach.aimAt(pos); if (!g.reach.aimedAt(pos)) return true;
            g.client.gameMode.useItemOn(g.client.player, InteractionHand.MAIN_HAND, hit); issued = true; wait = 0;
            return true;
        }
        public String blockedReason() { return blocked; }
    }

    static final class StorageTask implements TaskRunner.Task {
        final GrindExecutor g; final List<BlockPos> chests; final Map<String, Integer> reserves; int chest;
        final boolean registerBase;
        /** Whether to be content with what there is room for. */
        boolean whatFits;
        OpenTask open; String blocked;
        StorageTask(GrindExecutor g, List<BlockPos> chests) { this(g, chests, Map.of()); }
        StorageTask(GrindExecutor g, List<BlockPos> chests, Map<String, Integer> reserves) {
            this(g, chests, reserves, false);
        }
        StorageTask(GrindExecutor g, List<BlockPos> chests, Map<String, Integer> reserves, boolean registerBase) {
            this.g = g; this.chests = List.copyOf(chests); this.reserves = Map.copyOf(reserves); this.registerBase = registerBase;
        }
        public String name() { return "sort surplus into chest " + (chest + 1) + "/" + chests.size(); }
        public boolean satisfied() {
            boolean done = chest >= chests.size() && !g.inventory.transfers().owns(OWNER);
            if (done && registerBase) g.registerStorage(chests);
            return done;
        }
        public int budgetTicks() { return 60_000; }
        public boolean tick() {
            blocked = null;
            if (g.inventory.transfers().busy()) return true;
            if (open == null) open = new OpenTask(g, chests.get(chest), ChestMenu.class);
            if (!open.satisfied()) { open.tick(); blocked = open.blockedReason(); return true; }
            ChestMenu menu = (ChestMenu) g.client.player.containerMenu;
            g.storage.observe(chests.get(chest), menu);
            if (menu.getRowCount() != 3) { blocked = "Separate the storage chests; AutoGrind expects three-row single chests."; return true; }
            for (int index = 0; index < 36; index++) {
                ItemStack stack = g.inventory.stackAt(index); if (stack.isEmpty() || stack.has(DataComponents.CUSTOM_NAME)) continue;
                String item = GrindBook.generic(id(stack));
                if (chests.size() > 1 && GrindStoragePolicy.category(item) != chest) continue;
                int keep = Math.max(GrindStoragePolicy.reserve(item), reserves.getOrDefault(item, 0));
                int excess = reserves.getOrDefault(item, 0) == 0 && obsolete(stack, item) ? stack.getCount() : g.items.count(item) - keep;
                int amount = Math.min(excess, stack.getCount()); if (amount < 1) continue;
                int destination = -1;
                for (int slot = 0; slot < 27; slot++) {
                    ItemStack stored = menu.getSlot(slot).getItem();
                    if (!stored.isEmpty() && ItemStack.isSameItemSameComponents(stored, stack) && stored.getCount() < stored.getMaxStackSize()) {
                        destination = slot; amount = Math.min(amount, stored.getMaxStackSize() - stored.getCount()); break;
                    }
                }
                if (destination < 0) for (int slot = 0; slot < 27; slot++) if (menu.getSlot(slot).getItem().isEmpty()) { destination = slot; break; }
                if (destination < 0 && whatFits) continue;
                if (destination < 0) { blocked = "Storage chest " + (chest + 1) + " is full; free a slot and .grind resume."; return true; }
                int source = InventoryTransfers.menuSlot(index, InventoryTransfers.PlayerMenuLayout.CHEST);
                List<ContainerTransferController.Click> clicks = new ArrayList<>();
                clicks.add(new ContainerTransferController.Click(source, 0));
                for (int n = 0; n < amount; n++) clicks.add(new ContainerTransferController.Click(destination, 1));
                if (amount < stack.getCount()) clicks.add(new ContainerTransferController.Click(source, 0));
                g.inventory.transfers().beginClicks(OWNER, PRIORITY, menu.containerId, clicks.toArray(ContainerTransferController.Click[]::new), 0);
                return true;
            }
            g.stations.closeOwnedStationMenu(); chest++; open = null; return true;
        }
        private boolean obsolete(ItemStack stack, String item) {
            if (stack.get(DataComponents.ENCHANTMENTS) != null && !stack.get(DataComponents.ENCHANTMENTS).isEmpty()) return false;
            if (!GrindItems.usable(stack)) return true;
            String[] bits = item.split("_", 2);
            if (bits.length != 2) return false;
            List<String> tiers = List.of("wooden", "stone", "iron", "diamond", "netherite");
            int tier = tiers.indexOf(bits[0]);
            if (tier < 0) return false;
            for (int n = tier + 1; n < tiers.size(); n++) if (g.items.count(tiers.get(n) + "_" + bits[1]) > 0) return true;
            return false;
        }
        public String blockedReason() { return blocked; }
        public void cancel() { g.inventory.transfers().release(OWNER); g.stations.closeOwnedStationMenu(); g.travel.cancelMovement(); }
    }

    static final class SmithTask implements TaskRunner.Task {
        final GrindExecutor g; final String output; final int wanted; final String diamond;
        StandTask stand; OpenTask open; int wait; String blocked;
        SmithTask(GrindExecutor g, String output, int wanted) { this.g = g; this.output = output; this.wanted = wanted; this.diamond = output.replace("netherite_", "diamond_"); }
        public String name() { return "smith " + output; }
        public boolean satisfied() { return g.items.count(output) >= wanted && !g.inventory.transfers().owns(OWNER); }
        public boolean tick() {
            blocked = null;
            if (g.inventory.transfers().busy()) return true;
            if (!(g.client.player.containerMenu instanceof SmithingMenu)) {
                if (g.stations.closeOwnedStationMenu()) return true;
                // Worn diamond armor must be made available as a smithing input.
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    if (GrindItems.countStack(g.inventory.equipped(slot), diamond) == 0) continue;
                    int free = g.client.player.getInventory().getFreeSlot();
                    if (free < 0) { blocked = "Free a slot to unequip " + diamond + "."; return true; }
                    int armor = switch (slot) { case HEAD -> 5; case CHEST -> 6; case LEGS -> 7; default -> 8; };
                    g.inventory.transfers().begin(OWNER, PRIORITY, new int[]{armor, InventoryTransfers.menuSlot(free)}, 0); return true;
                }
                BlockPos station = g.reach.findNearbyBlock(Blocks.SMITHING_TABLE);
                if (station == null) {
                    if (stand == null) stand = new StandTask(g, "smithing_table");
                    stand.tick(); blocked = stand.blocked; return true;
                }
                if (stand != null) { stand.cancel(); stand = null; }
                if (open == null || !open.pos.equals(station)) open = new OpenTask(g, station, SmithingMenu.class);
                open.tick(); blocked = open.blockedReason(); return true;
            }
            SmithingMenu menu = (SmithingMenu) g.client.player.containerMenu; g.stations.ownMenu();
            if (GrindItems.countStack(menu.getSlot(3).getItem(), output) > 0) {
                g.inventory.transfers().beginClicks(OWNER, PRIORITY, menu.containerId,
                        new ContainerTransferController.Click[]{new ContainerTransferController.Click(3, 0)}, 0); wait = 0; return true;
            }
            String[] inputs = {"netherite_upgrade_smithing_template", diamond, "netherite_ingot"};
            for (int slot = 0; slot < 3; slot++) {
                ItemStack placed = menu.getSlot(slot).getItem();
                if (!placed.isEmpty()) {
                    if (GrindItems.countStack(placed, inputs[slot]) == 0) { blocked = "Smithing station contains unrelated inputs; clear them before .grind resume."; return true; }
                    continue;
                }
                String ingredient = inputs[slot]; int source = g.inventory.findInventory(s -> GrindItems.countStack(s, ingredient) > 0);
                if (source < 0) { blocked = "Supply " + ingredient + " for " + output + ", then .grind resume."; return true; }
                int from = InventoryTransfers.menuSlot(source, InventoryTransfers.PlayerMenuLayout.SMITHING);
                g.inventory.transfers().beginClicks(OWNER, PRIORITY, menu.containerId,
                        new ContainerTransferController.Click[]{new ContainerTransferController.Click(from, 0),
                        new ContainerTransferController.Click(slot, 1), new ContainerTransferController.Click(from, 0)}, 0);
                return true;
            }
            if (++wait > 40) { blocked = "Vanilla did not produce " + output + "; inspect the smithing recipe."; wait = 0; }
            return true;
        }
        public String blockedReason() { return blocked; }
        public void cancel() { if (stand != null) stand.cancel(); g.inventory.transfers().release(OWNER); g.stations.closeOwnedStationMenu(); g.travel.cancelMovement(); }
    }

    /** One looted template is retained and duplicated through the real vanilla 3x3 recipe. */
    static final class TemplateTask implements TaskRunner.Task {
        static final String TEMPLATE = "netherite_upgrade_smithing_template";
        final GrindExecutor g; final int wanted;
        ItemGoalTask supplies; StandTask stand; OpenTask open; String blocked; int wait;
        final GrindLootTask loot;
        TemplateTask(GrindExecutor g, int wanted) { this.g = g; this.wanted = wanted; loot = g.loot(TEMPLATE); }
        public String name() { return g.items.count(TEMPLATE) == 0 && g.autoTravel ? loot.name() : "duplicate upgrade templates " + g.items.count(TEMPLATE) + "/" + wanted; }
        public boolean satisfied() { return g.items.count(TEMPLATE) >= wanted && !g.inventory.transfers().owns(OWNER); }
        public int budgetTicks() { return 180_000; }
        public boolean tick() {
            blocked = null;
            if (g.inventory.transfers().busy()) return true;
            if (supplies != null) {
                if (!supplies.satisfied()) { boolean result = supplies.tick(); blocked = supplies.blockedReason(); return result; }
                supplies = null;
            }
            if (g.items.count(TEMPLATE) < 1 && g.autoTravel && !(g.client.player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu)) {
                boolean result = loot.tick(); blocked = loot.blockedReason(); return result;
            }
            if (g.items.count(TEMPLATE) < 1 && !(g.client.player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu)) {
                blocked = "Loot one Netherite Upgrade template from a bastion, then .grind resume; AutoGrind will duplicate the rest."; return true;
            }
            if (!(g.client.player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu menu)) {
                if (g.stations.closeOwnedStationMenu()) return true;
                // The one is found in one dimension and the other in the other, so all there will be need of in one go.
                int copies = wanted - g.items.count(TEMPLATE);
                if (g.items.count("diamond") < 7) { supplies = new ItemGoalTask(g, "diamond", 7 * copies, false); return true; }
                if (g.items.count("netherrack") < 1) { supplies = new ItemGoalTask(g, "netherrack", copies, false); return true; }
                BlockPos station = g.reach.findNearbyBlock(Blocks.CRAFTING_TABLE);
                if (station == null) {
                    if (g.items.count("crafting_table") < 1) { supplies = new ItemGoalTask(g, "crafting_table", 1, false); return true; }
                    if (stand == null) stand = new StandTask(g, "crafting_table");
                    stand.tick(); blocked = stand.blocked; return true;
                }
                if (stand != null) { stand.cancel(); stand = null; }
                if (open == null || !open.pos.equals(station)) open = new OpenTask(g, station, net.minecraft.world.inventory.CraftingMenu.class);
                open.tick(); blocked = open.blockedReason(); return true;
            }
            g.stations.ownMenu();
            if (GrindItems.countStack(menu.getSlot(0).getItem(), TEMPLATE) > 0) {
                g.inventory.transfers().beginClicks(OWNER, PRIORITY, menu.containerId,
                        new ContainerTransferController.Click[]{new ContainerTransferController.Click(0, 0)}, 0);
                open = null; wait = 0; return true;
            }
            String[] cells = {"diamond", TEMPLATE, "diamond", "diamond", "netherrack", "diamond", "diamond", "diamond", "diamond"};
            for (int cell = 0; cell < 9; cell++) {
                ItemStack input = menu.getSlot(cell + 1).getItem(); String ingredient = cells[cell];
                if (!input.isEmpty()) {
                    if (GrindItems.countStack(input, ingredient) == 0) { blocked = "Clear unrelated crafting inputs before copying templates."; return true; }
                    continue;
                }
                int index = g.inventory.findInventory(stack -> GrindItems.countStack(stack, ingredient) > 0);
                if (index < 0) { g.stations.closeOwnedStationMenu(); open = null; return true; }
                int from = InventoryTransfers.menuSlot(index, InventoryTransfers.PlayerMenuLayout.CRAFTING_TABLE);
                int amount = g.inventory.stackAt(index).getCount();
                List<ContainerTransferController.Click> clicks = new ArrayList<>();
                clicks.add(new ContainerTransferController.Click(from, 0)); clicks.add(new ContainerTransferController.Click(cell + 1, 1));
                if (amount > 1) clicks.add(new ContainerTransferController.Click(from, 0));
                g.inventory.transfers().beginClicks(OWNER, PRIORITY, menu.containerId, clicks.toArray(ContainerTransferController.Click[]::new), 0);
                return true;
            }
            if (++wait > 40) { blocked = "Template duplication recipe was not accepted; inspect the crafting table."; wait = 0; }
            return true;
        }
        public String blockedReason() { return blocked; }
        public String failureReason() { return supplies == null ? null : supplies.failureReason(); }
        public void cancel() { loot.cancel(); if (stand != null) stand.cancel(); if (supplies != null) supplies.cancel(); g.inventory.transfers().release(OWNER); g.stations.closeOwnedStationMenu(); }
    }

    static final class PortalTask implements TaskRunner.Task {
        final GrindExecutor g; final BlockPos origin; final LevelTask level; final BuildTask build; final LightTask light;
        int rounds; String blocked; boolean clearing;
        PortalTask(GrindExecutor g, BlockPos origin) { this.g = g; this.origin = origin; level = new LevelTask(g, origin, SurvivalBlueprint.portalClearance()); light = new LightTask(g, origin.offset(1, 0, 0)); build = new BuildTask(g, origin, SurvivalBlueprint.portal(), "Nether portal"); }
        public String name() { return build.satisfied() ? "light Nether portal" : !level.satisfied() ? level.name() : "build Nether portal " + build.index + "/" + build.blueprint.size(); }
        public boolean satisfied() { return g.client.level.getBlockState(origin.offset(1, 1, 0)).is(Blocks.NETHER_PORTAL); }
        public int budgetTicks() { return 60_000; }
        public boolean tick() {
            blocked = null;
            // All of it first. One block at a time, the lower half of a trunk hides the upper one, and that was given up after three tries.
            if (!build.satisfied() && !level.satisfied()) { boolean result = level.tick(); blocked = level.blockedReason(); return result; }
            if (!build.satisfied()) { boolean result = build.tick(); blocked = build.blockedReason(); return result; }
            // One leaf in the opening is enough for it never to light.
            List<BlockPos> inside = new ArrayList<>();
            for (int x = 1; x <= 2; x++) for (int y = 1; y <= 3; y++) {
                BlockPos pos = origin.offset(x, y, 0);
                var there = g.client.level.getBlockState(pos);
                if (there.isAir() || there.is(net.minecraft.tags.BlockTags.FIRE) || there.is(Blocks.NETHER_PORTAL)) continue;
                if (!Navigator.isNatural(there) || !there.getFluidState().isEmpty()) { blocked = "Clear the inside of the portal at " + GrindExecutor.coordinates(pos) + ", then .grind resume."; return true; }
                inside.add(pos);
            }
            if (!inside.isEmpty() || clearing) {
                if (!clearing && ++rounds > 5) { rounds = 0; blocked = "Clear the inside of the portal at " + GrindExecutor.coordinates(inside.getFirst()) + ", then .grind resume."; return true; }
                clearing = !g.travel.clear(inside);
                return true;
            }
            light.tick(); blocked = light.blockedReason();
            return true;
        }
        public String blockedReason() { return blocked; }
        public void cancel() { level.cancel(); build.cancel(); light.cancel(); }
    }

    /** Lights a portal whose frame stands, from the block at its bottom. A creeper or a ghast puts one out, and leaves the frame. */
    static final class LightTask implements TaskRunner.Task {
        final GrindExecutor g; final BlockPos bottom; int wait; String blocked;
        LightTask(GrindExecutor g, BlockPos bottom) { this.g = g; this.bottom = bottom.immutable(); }
        public String name() { return "light the portal at " + GrindExecutor.coordinates(bottom); }
        public boolean satisfied() { return g.client.level.getBlockState(bottom.above()).is(Blocks.NETHER_PORTAL); }
        public boolean tick() {
            blocked = null;
            if (g.items.count("flint_and_steel") < 1 && !g.inventory.transfers().busy()) { blocked = "The portal at " + GrindExecutor.coordinates(bottom) + " is out and there is no flint and steel to light it with; light it, then .grind resume."; return true; }
            if (!g.reach.withinReach(bottom) || g.reach.hitTarget(bottom) == null) { if (!g.travel.moveNear(bottom)) blocked = g.travel.movementProblem("Move near the portal frame to light it."); return true; }
            if (!g.travel.stopHere()) return true;
            int slot = g.items.prepareHotbarItem("flint_and_steel"); if (slot < 0) return true;
            if (!g.inventory.select(OWNER, PRIORITY, slot, false, true)) return true;
            g.reach.aimAt(bottom); if (!g.reach.aimedAt(bottom)) return true;
            if (++wait % 20 == 0) g.client.gameMode.useItemOn(g.client.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atBottomCenterOf(bottom.above()), Direction.UP, bottom, false));
            if (wait > 200) { wait = 0; blocked = "The portal at " + GrindExecutor.coordinates(bottom) + " would not light; look at its frame, then .grind resume."; }
            return true;
        }
        public String blockedReason() { return blocked; }
        public void cancel() { g.travel.cancelMovement(); g.inventory.release(OWNER); g.rotations.release(OWNER); }
    }

    final class DimensionTask implements TaskRunner.Task {
        final boolean entering; String blocked; int wait;
        /** Something to be done about the portal before anybody can go through. */
        private TaskRunner.Task repair;
        DimensionTask(boolean entering) { this.entering = entering; }
        public String name() { return repair != null ? repair.name() : entering ? "enter Nether" : "return to Overworld"; }
        public boolean satisfied() {
            boolean done = entering ? grind.client.level.dimension() == Level.NETHER : grind.client.level.dimension() == Level.OVERWORLD;
            if (done) { expectingDimension = false; if (entering && netherEntry == null) netherEntry = grind.client.player.blockPosition(); grind.travel.cancelMovement(); }
            return done;
        }
        public int budgetTicks() { return 24_000; }
        public boolean tick() {
            blocked = null; expectingDimension = true;
            if (repair != null) {
                if (!repair.satisfied()) { boolean going = repair.tick(); blocked = repair.blockedReason(); return going; }
                repair.cancel();
                repair = null;
            }
            BlockPos portal = entering ? portal().offset(1, 1, 0) : besideEntry();
            if (portal == null) { blocked = "Locate a return portal and enter it, then .grind resume."; return true; }
            if (grind.client.player.isOnPortalCooldown()) return true;
            // In it, all there is to do is to stand still until it takes one along.
            if (grind.client.level.getBlockState(grind.client.player.blockPosition()).is(Blocks.NETHER_PORTAL)) {
                grind.travel.cancelMovement();
                if (++wait > 600) { blocked = "Stand inside the portal until the dimension changes, then .grind resume."; wait = 0; }
                return true;
            }
            wait = 0;
            if (grind.loaded(portal) && grind.client.player.blockPosition().closerThan(portal, 24) && !grind.client.level.getBlockState(portal).is(Blocks.NETHER_PORTAL)) {
                BlockPos bottom = entering ? null : unlit();
                if (entering) repair = new PortalTask(grind, portal());
                else if (bottom != null) repair = new LightTask(grind, bottom);
                else if (grind.client.player.blockPosition().closerThan(portal, 4)) blocked = "The portal at " + GrindExecutor.coordinates(portal) + " is gone; build one there, then .grind resume.";
                if (repair != null) { grind.travel.cancelMovement(); GrindExecutor.LOGGER.info("AutoGrind finds the portal at {} out", GrindExecutor.coordinates(portal)); }
                if (repair != null || blocked != null) return true;
            }
            if (!grind.travel.moveTo(portal)) blocked = grind.travel.movementProblem("Enter the portal at " + GrindExecutor.coordinates(portal) + ", then .grind resume.");
            return true;
        }
        /** Where one comes out is next to the portal as often as in it. The lowest block of the nearest one, once that can be seen. */
        private BlockPos besideEntry() {
            if (netherEntry == null || !grind.loaded(netherEntry)) return netherEntry;
            BlockPos best = null;
            for (BlockPos pos : BlockPos.betweenClosed(netherEntry.offset(-8, -5, -8), netherEntry.offset(8, 5, 8))) {
                if (!grind.client.level.getBlockState(pos).is(Blocks.NETHER_PORTAL) || grind.client.level.getBlockState(pos.below()).is(Blocks.NETHER_PORTAL)) continue;
                if (best == null || pos.distSqr(netherEntry) < best.distSqr(netherEntry)) best = pos.immutable();
            }
            return best == null ? netherEntry : best;
        }
        /** The block at the bottom of a frame around there with nothing in it, by the game's own idea of a frame. */
        private BlockPos unlit() {
            BlockPos best = null;
            for (BlockPos pos : BlockPos.betweenClosed(netherEntry.offset(-8, -5, -8), netherEntry.offset(8, 5, 8))) {
                if (!grind.client.level.getBlockState(pos).is(Blocks.OBSIDIAN) || best != null && pos.distSqr(netherEntry) >= best.distSqr(netherEntry)) continue;
                for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z})
                    if (net.minecraft.world.level.portal.PortalShape.findEmptyPortalShape(grind.client.level, pos.above(), axis).isPresent()) best = pos.immutable();
            }
            return best;
        }
        public String blockedReason() { return blocked; }
        public void cancel() { expectingDimension = false; if (repair != null) repair.cancel(); repair = null; grind.travel.cancelMovement(); }
    }

    /** Enchant each unenchanted carried/equipped endgame piece using the vanilla third offer. */
    static final class EnchantTask implements TaskRunner.Task {
        final GrindExecutor g; final BlockPos table; final BuildTask setup;
        OpenTask open; String blocked; int wait; boolean enchantIssued; ItemGoalTask xpWork; StorageTask xpStorage;
        /** The level the offer asks for, how much coal is worth carrying about for its own sake, and how much more is dug before it is taken home. */
        private int level;
        private static final int COAL = 64, LOAD = 128;
        /** For how many more ticks to expect back what was in the table when that was closed, by a fight for one. Until the server says so the client has it nowhere, and that is not the same as done. */
        private int returning;
        EnchantTask(GrindExecutor g, BlockPos table) {
            this.g = g; this.table = table;
            // Table and the 15 shelves live outside the annex to keep its storage passage clear.
            setup = new BuildTask(g, table, SurvivalBlueprint.enchantingArea(), "enchanting area");
        }
        private static final Set<String> PIECES = Set.of("netherite_pickaxe", "netherite_axe", "netherite_shovel", "netherite_sword", "netherite_helmet", "netherite_chestplate", "netherite_leggings", "netherite_boots");
        private static boolean enchantable(ItemStack s) { return PIECES.contains(id(s)) && !s.has(DataComponents.CUSTOM_NAME) && !s.isEnchanted(); }
        /** One that is seen to, or that the player has given a name and wants left alone. */
        static boolean done(ItemStack s) { return PIECES.contains(id(s)) && !enchantable(s); }
        int source() { return g.inventory.findInventory(EnchantTask::enchantable); }
        EquipmentSlot worn() {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                if (enchantable(g.inventory.equipped(slot))) return slot;
            return null;
        }
        public String name() { return "enchant Netherite gear with level 30 offers"; }
        public boolean satisfied() {
            return xpWork == null && xpStorage == null && returning == 0 && setup.satisfied() && source() < 0 && worn() == null && !g.inventory.transfers().owns(OWNER)
                    && (!(g.client.player.containerMenu instanceof EnchantmentMenu m) || m.getSlot(0).getItem().isEmpty());
        }
        /** Eight pieces take some 3,540 points of experience, and a piece of coal gives one. */
        public int budgetTicks() { return 400_000; }
        public boolean tick() {
            blocked = null;
            if (!setup.satisfied()) { boolean result = setup.tick(); blocked = setup.blockedReason(); return result; }
            if (xpStorage != null) {
                // Without a chest to be got at, it is thrown away like what does not fit into one.
                if (!xpStorage.satisfied() && xpStorage.blockedReason() == null) return xpStorage.tick();
                xpStorage.cancel();
                xpStorage = null;
            }
            if (xpWork != null) {
                if (!xpWork.satisfied() && g.client.player.experienceLevel < level) { boolean result = xpWork.tick(); blocked = xpWork.blockedReason(); return result; }
                xpWork.cancel();
                xpWork = null;
                if (g.items.count("coal") > COAL) {
                    xpStorage = new StorageTask(g, List.of(table.offset(1, 1, -5)));
                    xpStorage.whatFits = true;
                }
                return true;
            }
            if (g.inventory.transfers().busy()) return true;
            if (returning > 0 && !(g.client.player.containerMenu instanceof EnchantmentMenu)) { returning = source() < 0 ? returning - 1 : 0; return true; }
            // Thousands of pieces go into no chest. It was dug for the experience, so what is over is thrown away.
            if (g.items.count("coal") > COAL && !(g.client.player.containerMenu instanceof EnchantmentMenu)) {
                int slot = g.inventory.findInventory(s -> id(s).equals("coal") && !s.has(DataComponents.CUSTOM_NAME));
                if (slot >= 0 && !g.stations.closeOwnedStationMenu()) { g.inventory.transfers().dropSlot(OWNER, PRIORITY, InventoryTransfers.menuSlot(slot), true); return true; }
            }
            if (!(g.client.player.containerMenu instanceof EnchantmentMenu menu)) {
                if (g.stations.closeOwnedStationMenu()) return true;
                EquipmentSlot worn = worn();
                if (source() < 0 && worn != null) {
                    int free = g.client.player.getInventory().getFreeSlot();
                    if (free < 0) { blocked = "Free a slot to enchant equipped armor."; return true; }
                    int from = switch (worn) { case HEAD -> 5; case CHEST -> 6; case LEGS -> 7; default -> 8; };
                    g.inventory.transfers().begin(OWNER, PRIORITY, new int[]{from, InventoryTransfers.menuSlot(free)}, 0); return true;
                }
                if (open == null) open = new OpenTask(g, table, EnchantmentMenu.class);
                open.tick(); blocked = open.blockedReason(); return true;
            }
            g.stations.ownMenu();
            ItemStack input = menu.getSlot(0).getItem();
            returning = input.isEmpty() ? 0 : 40;
            if (!input.isEmpty() && !enchantable(input)) {
                if (!id(input).startsWith("netherite_")) { blocked = "Enchanting station contains an unrelated item."; return true; }
                g.inventory.transfers().beginClicks(OWNER, PRIORITY, menu.containerId,
                        new ContainerTransferController.Click[]{new ContainerTransferController.Click(0, 0)}, 0);
                enchantIssued = false; wait = 0; return true;
            }
            if (input.isEmpty()) {
                int source = source(); if (source < 0) { g.stations.closeOwnedStationMenu(); open = null; return true; }
                int from = InventoryTransfers.menuSlot(source, InventoryTransfers.PlayerMenuLayout.ENCHANTING);
                g.inventory.transfers().beginClicks(OWNER, PRIORITY, menu.containerId,
                        new ContainerTransferController.Click[]{new ContainerTransferController.Click(from, 0), new ContainerTransferController.Click(0, 0)}, 0);
                return true;
            }
            if (menu.getSlot(1).getItem().getCount() < 3) {
                int lapis = g.inventory.findInventory(s -> id(s).equals("lapis_lazuli"));
                if (lapis < 0) { blocked = "Supply lapis lazuli for enchanting, then .grind resume."; return true; }
                int from = InventoryTransfers.menuSlot(lapis, InventoryTransfers.PlayerMenuLayout.ENCHANTING);
                int amount = Math.min(3 - menu.getSlot(1).getItem().getCount(), g.inventory.stackAt(lapis).getCount());
                List<ContainerTransferController.Click> clicks = new ArrayList<>(); clicks.add(new ContainerTransferController.Click(from, 0));
                for (int i = 0; i < amount; i++) clicks.add(new ContainerTransferController.Click(1, 1));
                if (amount < g.inventory.stackAt(lapis).getCount()) clicks.add(new ContainerTransferController.Click(from, 0));
                g.inventory.transfers().beginClicks(OWNER, PRIORITY, menu.containerId, clicks.toArray(ContainerTransferController.Click[]::new), 0);
                return true;
            }
            if (menu.costs[2] == 0) { if (++wait > 40) blocked = "Check the clear one-block gap around the 15 bookshelves."; return true; }
            if (g.client.player.experienceLevel < menu.costs[2]) {
                level = menu.costs[2];
                g.stations.closeOwnedStationMenu(); open = null;
                xpWork = new ItemGoalTask(g, "coal", g.items.count("coal") + LOAD, false);
                // The levels come from mining the ore; coal taken out of storage would give none.
                xpWork.useStorage = false;
                return true;
            }
            if (!enchantIssued) { g.client.gameMode.handleInventoryButtonClick(menu.containerId, 2); enchantIssued = true; wait = 0; }
            else if (++wait > 40) { blocked = "Enchant offer was not accepted; inspect the station and .grind resume."; enchantIssued = false; }
            return true;
        }
        public String blockedReason() { return blocked; }
        public void cancel() { setup.cancel(); if (xpWork != null) xpWork.cancel(); if (xpStorage != null) xpStorage.cancel(); g.inventory.transfers().release(OWNER); g.stations.closeOwnedStationMenu(); }
    }
}
