package me.mrhakan.agalarhack.commands.impl;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import me.mrhakan.agalarhack.services.nav.OreNames;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Goes and digs blocks of a kind until there are enough. */
public class Mine extends Command {
    public static final String OWNER = "mine";
    private static final int MOST = 4096;

    public Mine() {
        super("mine", "Finds, walks to, digs and picks up blocks of a kind",
                "mine <block> [count] | mine stop    e.g. mine diamond 8, mine log 32");
    }

    @Override
    public void onCommand(String[] args) {
        if (args.length < 2 || args.length > 3) { sendUsage(); return; }
        Harvester harvester = ClientServices.require(Harvester.class);
        if (args[1].equalsIgnoreCase("stop") || args[1].equalsIgnoreCase("cancel")) {
            boolean busy = harvester.owns(OWNER);
            harvester.cancel(OWNER);
            MessageManager.sendMessagePrefix(busy ? ChatFormatting.GREEN + "Stopped digging." : ChatFormatting.GRAY + "You were not digging for anything.");
            return;
        }
        if (Minecraft.getInstance().player == null) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "You need to be in a world."); return; }
        int count = 0;
        if (args.length == 3) {
            try { count = Integer.parseInt(args[2]); } catch (NumberFormatException ignored) { sendUsage(); return; }
            if (count < 1 || count > MOST) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "Ask for between 1 and " + MOST + "."); return; }
        }
        Set<String> all = BuiltInRegistries.BLOCK.keySet().stream().filter(id -> id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
                .map(Identifier::getPath).collect(Collectors.toSet());
        Set<String> blocks = OreNames.blocks(args[1], all);
        if (blocks.isEmpty()) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "There is no block called " + ChatFormatting.WHITE + args[1] + ChatFormatting.RED + ".");
            return;
        }
        Set<String> items = new HashSet<>();
        for (String block : blocks) items.addAll(OreNames.drops(block));
        ClientServices.require(Navigator.class).stop();
        harvester.start(OWNER, state -> blocks.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()),
                stack -> items.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()), count);
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Digging for " + (count == 0 ? "" : count + " ") + String.join(", ", blocks) + ". " + ChatFormatting.GRAY + ".mine stop ends it.");
    }

    /** Tells the player how digging they asked for ended. */
    public static void ended(String owner, int dug, String problem) {
        if (!OWNER.equals(owner)) return;
        MessageManager.sendMessagePrefix(problem == null ? ChatFormatting.GREEN + "Done: dug " + dug + "."
                : ChatFormatting.RED + "Stopped after digging " + dug + ": " + problem + ".");
    }
}
