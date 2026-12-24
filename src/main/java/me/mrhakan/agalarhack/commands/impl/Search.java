package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Scout;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** Flies over an area on elytra and saves a waypoint wherever there is a lot of storage. */
public final class Search extends Command {
    public Search() {
        super("search", "Flies a widening square on elytra and saves a waypoint wherever a lot of storage is",
                "search <radius> [spacing] [least] | search status | search stop", "hunt");
    }

    @Override public void onCommand(String[] args) {
        Scout scout = ClientServices.require(Scout.class);
        if (args.length == 2 && args[1].equalsIgnoreCase("stop")) {
            MessageManager.sendMessagePrefix(scout.searching() ? ChatFormatting.GREEN + "Search stopped, " + scout.finds().size() + " noted down." : ChatFormatting.GRAY + "You were not searching.");
            scout.stop();
            return;
        }
        if (args.length == 1 || args.length == 2 && args[1].equalsIgnoreCase("status")) {
            if (!scout.searching() && scout.finds().isEmpty()) { sendUsage(); return; }
            MessageManager.sendMessagePrefix(ChatFormatting.GRAY + (scout.searching() ? "Searching, " + scout.progress() + " flown. " : "Not searching. ") + scout.finds().size() + " noted down:");
            for (Scout.Find find : scout.finds()) MessageManager.sendMessagePrefix(ChatFormatting.WHITE + "" + find.x() + ", " + find.y() + ", " + find.z() + ChatFormatting.GRAY + " (score " + find.score() + ")");
            return;
        }
        if (args.length > 4) { sendUsage(); return; }
        if (Minecraft.getInstance().player == null) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "You need to be in a world."); return; }
        // A chunk less than can be seen on either side, so that nothing falls between two passes.
        int seen = Math.max(2, Minecraft.getInstance().options.getEffectiveRenderDistance()) * 32 - 32;
        Integer radius = whole(args[1], 50, 100_000), spacing = args.length > 2 ? whole(args[2], 32, 1000) : Integer.valueOf(seen), least = args.length > 3 ? whole(args[3], 1, 1000) : Integer.valueOf(8);
        if (radius == null || spacing == null || least == null) { sendUsage(); return; }
        String wrong = scout.start(radius, spacing, least);
        MessageManager.sendMessagePrefix(wrong != null ? ChatFormatting.RED + "Cannot search: " + wrong + "."
                : ChatFormatting.GREEN + "Searching " + radius + " blocks around, " + spacing + " between passes. " + ChatFormatting.GRAY + ".search stop ends it.");
    }

    private static Integer whole(String raw, int from, int to) {
        try { int value = Integer.parseInt(raw); return value >= from && value <= to ? value : null; } catch (NumberFormatException ignored) { return null; }
    }
}
