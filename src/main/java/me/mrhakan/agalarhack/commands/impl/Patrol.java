package me.mrhakan.agalarhack.commands.impl;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Errands;
import me.mrhakan.agalarhack.services.Waypoint;
import me.mrhakan.agalarhack.services.WaypointService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** Walks from waypoint to waypoint and round again. */
public final class Patrol extends Command {
    public Patrol() { super("patrol", "Walks from waypoint to waypoint, and round again until stopped", "patrol <waypoint> <waypoint> [...] | patrol stop"); }

    @Override public void onCommand(String[] args) {
        Errands errands = ClientServices.require(Errands.class);
        if (args.length == 2 && args[1].equalsIgnoreCase("stop")) { errands.stop(); MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Stopped."); return; }
        if (args.length < 3) { sendUsage(); return; }
        String dimension = me.mrhakan.agalarhack.module.render.Waypoints.currentDimension(Minecraft.getInstance());
        List<Waypoint> stops = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            // A name may be more than one word, and the longest that there is one of is meant.
            int end = args.length;
            var found = ClientServices.require(WaypointService.class).find(words(args, i, end), dimension);
            while (found.isEmpty() && --end > i) found = ClientServices.require(WaypointService.class).find(words(args, i, end), dimension);
            if (found.isEmpty()) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "No waypoint called " + ChatFormatting.WHITE + args[i] + ChatFormatting.RED + " in this dimension."); return; }
            stops.add(found.get());
            i = end - 1;
        }
        errands.patrol(List.copyOf(stops));
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Going round " + stops.size() + " waypoints. " + ChatFormatting.GRAY + ".patrol stop ends it.");
    }
}
