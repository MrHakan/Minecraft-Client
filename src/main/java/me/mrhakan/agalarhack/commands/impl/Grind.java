package me.mrhakan.agalarhack.commands.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.CraftingPlan;
import me.mrhakan.agalarhack.services.GrindBook;
import me.mrhakan.agalarhack.services.GrindExecutor;
import me.mrhakan.agalarhack.services.SurvivalProgression;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.InventoryTransfers;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Plans a deterministic recipe chain, or starts its explicitly bounded raw-resource executor.
 *
 * <p>The short form remains plan-only for compatibility: {@code .grind stone_pickaxe} never starts
 * automation. Execution is opt-in through {@code .grind run}; it runs the supported recipe chain
 * through TaskRunner, vanilla world interactions, and the shared inventory transfer service.
 */
public class Grind extends Command {

    /** Kept small on purpose: a chat reply that scrolls the log away helps nobody. */
    private static final int MAX_LINES = 12;
    private static final EquipmentSlot[] NON_STORAGE_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.OFFHAND
    };

    public Grind() {
        super("grind", "Plans or executes a bounded resource grind",
                "grind survival [iron|diamond|max] | grind run <item> [count] | grind travel on|off | grind pause|resume|stop|status", "plan");
    }

    @Override
    public void onCommand(String[] args) {
        if (args.length < 2 || args[1].isBlank()) {
            sendUsage();
            known();
            return;
        }

        String selector = args[1].toLowerCase(Locale.ROOT);
        if ("survival".equals(selector)) {
            if (args.length > 3) { sendUsage(); return; }
            try {
                SurvivalProgression.Tier tier = SurvivalProgression.Tier.parse(args.length > 2 ? args[2] : "max");
                GrindExecutor executor = ClientServices.require(GrindExecutor.class);
                GrindExecutor.StartResult result = executor.startSurvival(tier);
                if (result == GrindExecutor.StartResult.INVALID) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "Start the survival campaign in the Overworld."); return; }
                MessageManager.sendMessagePrefix((result == GrindExecutor.StartResult.STARTED ? ChatFormatting.GREEN : ChatFormatting.RED)
                        + "Survival " + tier.name().toLowerCase(Locale.ROOT) + ": " + result
                        + (result == GrindExecutor.StartResult.STARTED ? ". Base floor corner: " + executor.baseCoordinates() + ". Use .grind status, .grind stop or .grind resume." : ""));
            } catch (IllegalArgumentException invalid) { sendUsage(); }
            return;
        }
        // "baritone" is what this was called while travelling was left to that mod.
        if ("travel".equals(selector) || "baritone".equals(selector)) {
            GrindExecutor executor = ClientServices.require(GrindExecutor.class);
            if (args.length != 3 || !(args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) { sendUsage(); return; }
            executor.autoTravel(args[2].equalsIgnoreCase("on"));
            MessageManager.sendMessagePrefix(ChatFormatting.GRAY + "AutoGrind " + (executor.autoTravel()
                    ? "walks, digs and builds its own way to what it needs." : "stays where it is and says where to go."));
            return;
        }
        if ("stop".equals(selector)) {
            stop();
            return;
        }
        if ("status".equals(selector)) {
            status();
            return;
        }
        if ("pause".equals(selector) || "hold".equals(selector)) {
            boolean held = ClientServices.require(GrindExecutor.class).hold();
            MessageManager.sendMessagePrefix(held ? ChatFormatting.GREEN + "AutoGrind waits where it is. " + ChatFormatting.GRAY + ".grind resume goes on."
                    : ChatFormatting.GRAY + "AutoGrind is not running.");
            return;
        }
        if ("resume".equals(selector)) {
            resume();
            return;
        }

        boolean explicitPlan = "plan".equals(selector);
        boolean execute = "run".equals(selector);
        int itemIndex = explicitPlan || execute ? 2 : 1;
        if (args.length <= itemIndex || args[itemIndex].isBlank()) {
            sendUsage();
            known();
            return;
        }
        if (args.length > itemIndex + 2) {
            sendUsage();
            return;
        }

        String exact = args[itemIndex].toLowerCase(Locale.ROOT).replace("minecraft:", "");
        String target = GrindBook.knows(exact) ? exact : GrindBook.generic(exact);
        if (!GrindBook.knows(target)) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "Nothing in the book for \""
                    + args[itemIndex] + "\".");
            known();
            return;
        }

        Integer wanted = count(args, itemIndex + 1);
        if (wanted == null) return;

        if (execute) {
            run(target, wanted);
        } else {
            plan(target, wanted);
        }
    }

    private static Integer count(String[] args, int index) {
        if (args.length <= index) return 1;
        try {
            int wanted = Integer.parseInt(args[index]);
            if (wanted < 1 || wanted > 512) {
                MessageManager.sendMessagePrefix(ChatFormatting.RED + "Ask for between 1 and 512.");
                return null;
            }
            return wanted;
        } catch (NumberFormatException notANumber) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "\"" + args[index]
                    + "\" is not a number.");
            return null;
        }
    }

    private static void run(String target, int wanted) {
        GrindExecutor executor = ClientServices.require(GrindExecutor.class);
        switch (executor.start(target, wanted)) {
            case STARTED -> MessageManager.sendMessagePrefix(ChatFormatting.GREEN
                    + "AutoGrind started for " + wanted + " " + target
                    + "; use .grind status to follow its steps.");
            case ALREADY_SATISFIED -> MessageManager.sendMessagePrefix(ChatFormatting.GREEN
                    + "You already have " + wanted + " " + target + ".");
            case BUSY -> MessageManager.sendMessagePrefix(ChatFormatting.RED
                    + "AutoGrind is already active; use .grind status to see its current step or pause reason.");
            case NO_WORLD -> MessageManager.sendMessagePrefix(ChatFormatting.RED
                    + "You need to be in a world to run AutoGrind.");
            case ELSEWHERE -> MessageManager.sendMessagePrefix(ChatFormatting.RED + executor.problem());
            case INVALID -> MessageManager.sendMessagePrefix(ChatFormatting.RED
                    + "That AutoGrind request is not valid.");
        }
    }

    private static void stop() {
        GrindExecutor executor = ClientServices.require(GrindExecutor.class);
        MessageManager.sendMessagePrefix(executor.stop() ? ChatFormatting.YELLOW
                + "AutoGrind stopped." : ChatFormatting.GRAY + "No AutoGrind run is active.");
    }

    private static void resume() {
        GrindExecutor executor = ClientServices.require(GrindExecutor.class);
        MessageManager.sendMessagePrefix(executor.resume() ? ChatFormatting.YELLOW
                + "AutoGrind resumed. Move closer to its target if it pauses again."
                : ChatFormatting.GRAY + "AutoGrind is not waiting for movement.");
    }

    private static void status() {
        GrindExecutor executor = ClientServices.require(GrindExecutor.class);
        switch (executor.state()) {
            case RUNNING -> MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "AutoGrind running: "
                    + executor.currentTask() + " (" + executor.completed() + "/" + executor.total() + ").");
            case NEEDS_MOVEMENT -> MessageManager.sendMessagePrefix(ChatFormatting.YELLOW
                    + "AutoGrind paused: " + executor.blockedReason());
            case DONE -> MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "AutoGrind complete.");
            case FAILED -> MessageManager.sendMessagePrefix(ChatFormatting.RED + "AutoGrind failed: "
                    + executor.failure());
            case IDLE -> MessageManager.sendMessagePrefix(ChatFormatting.GRAY + "AutoGrind is idle.");
        }
    }

    /** What the player is carrying, counted under the book's names. */
    private static Map<String, Integer> carried() {
        Map<String, Integer> have = new LinkedHashMap<>();
        InventoryService inventory = ClientServices.require(InventoryService.class);
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) {
            addStack(have, inventory.stackAt(slot));
        }
        for (EquipmentSlot slot : NON_STORAGE_SLOTS) addStack(have, inventory.equipped(slot));
        return have;
    }

    private static void addStack(Map<String, Integer> have, ItemStack stack) {
        if (stack.isEmpty()) return;
        String name = GrindBook.generic(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        have.merge(name, stack.getCount(), Integer::sum);
        String exact = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (!exact.equals(name)) have.merge(exact, stack.getCount(), Integer::sum);
    }

    private static void plan(String target, int wanted) {
        Map<String, Integer> have = carried();
        List<CraftingPlan.Step> steps;
        try {
            steps = CraftingPlan.plan(target, wanted, have, GrindBook.recipes());
        } catch (RuntimeException broken) {
            // A cycle or an over-deep chain is a bug in the book rather than in the player's request.
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "The recipe book is inconsistent: "
                    + broken.getMessage());
            AgalarHackClient.LOGGER.error("Grind planning failed for {} x{}", target, wanted, broken);
            return;
        }

        if (steps.isEmpty()) {
            MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "You already have "
                    + wanted + " " + target + ".");
            return;
        }

        MessageManager.sendMessagePrefix(ChatFormatting.WHITE + "To get " + wanted + " " + target
                + ChatFormatting.GRAY + " (" + steps.size()
                + (steps.size() == 1 ? " step" : " steps") + "):");
        for (int i = 0; i < steps.size() && i < MAX_LINES; i++) {
            CraftingPlan.Step step = steps.get(i);
            boolean gather = step.kind() == CraftingPlan.Kind.GATHER;
            boolean smelt = GrindBook.smelted(step.item());
            String station = smelt ? " (needs a furnace)"
                    : step.needsTable() ? " (needs a crafting table)" : "";
            MessageManager.sendMessagePrefix((gather ? ChatFormatting.YELLOW : ChatFormatting.AQUA)
                    + "  " + (gather ? "gather " : smelt ? "smelt " : "craft ")
                    + step.count() + " " + step.item()
                    + (station.isEmpty() ? "" : ChatFormatting.GRAY + station));
        }
        if (steps.size() > MAX_LINES) {
            MessageManager.sendMessagePrefix(ChatFormatting.GRAY + "  ... and "
                    + (steps.size() - MAX_LINES) + " more");
        }
        MessageManager.sendMessagePrefix(ChatFormatting.GRAY
                + "Planning only - nothing is gathered or crafted yet.");
    }

    private static void known() {
        MessageManager.sendMessagePrefix(ChatFormatting.GRAY + "Known survival goals: " + GrindBook.LOG + ", "
                + GrindBook.PLANKS + ", " + GrindBook.STICK + ", " + GrindBook.CRAFTING_TABLE + ", "
                + GrindBook.COBBLESTONE + ", " + GrindBook.COAL + ", " + GrindBook.RAW_IRON + ", "
                + GrindBook.IRON_INGOT + ", " + GrindBook.FURNACE + ", " + GrindBook.WOODEN_PICKAXE
                + ", " + GrindBook.STONE_PICKAXE + ", " + GrindBook.IRON_PICKAXE + ", diamond/netherite tools and armor, shield, food, chest, torch, stations. Campaign: .grind survival [iron|diamond|max]");
    }
}
