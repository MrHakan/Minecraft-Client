package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Waypoint;
import me.mrhakan.agalarhack.services.WaypointService;
import me.mrhakan.agalarhack.services.nav.Goal;
import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** Walks to a position or a waypoint. Everything it says is said to the player alone; no coordinate ever reaches chat. */
public class Goto extends Command {
    public static final String OWNER = "goto";

    public Goto() {
        super("goto", "Walks you to a position or a waypoint, digging, bridging and climbing on the way",
                "goto <x> <z> | goto <x> <y> <z> | goto <waypoint> | goto stop", "path");
    }

    @Override
    public void onCommand(String[] args) {
        if (args.length < 2) { sendUsage(); return; }
        Navigator navigator = ClientServices.require(Navigator.class);
        if (args[1].equalsIgnoreCase("stop") || args[1].equalsIgnoreCase("cancel")) {
            Harvester harvester = ClientServices.require(Harvester.class);
            boolean busy = navigator.active() || harvester.active();
            harvester.stop();
            navigator.stop();
            MessageManager.sendMessagePrefix(busy ? ChatFormatting.GREEN + "Stopped." : ChatFormatting.GRAY + "You were not going anywhere.");
            return;
        }
        if (Minecraft.getInstance().player == null) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "You need to be in a world.");
            return;
        }
        if (args.length == 3) {
            Integer x = whole(args[1]), z = whole(args[2]);
            if (x == null || z == null) sendUsage();
            else set(navigator, Goal.column(x, z), x + ", " + z);
        } else if (args.length == 4) {
            Integer x = whole(args[1]), y = whole(args[2]), z = whole(args[3]);
            if (x == null || y == null || z == null) sendUsage();
            else set(navigator, Goal.at(x, y, z), x + ", " + y + ", " + z);
        } else if (args.length == 2) {
            waypoint(navigator, args[1]);
        } else sendUsage();
    }

    private static void waypoint(Navigator navigator, String name) {
        String dimension = me.mrhakan.agalarhack.module.render.Waypoints.currentDimension(Minecraft.getInstance());
        var found = ClientServices.require(WaypointService.class).find(name, dimension);
        if (found.isEmpty()) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "No waypoint called " + ChatFormatting.WHITE + name + ChatFormatting.RED + " in this dimension.");
            return;
        }
        Waypoint to = found.get();
        // A waypoint is where somebody stood once. The ground there may have changed by a block since.
        set(navigator, Goal.near((int) Math.floor(to.x()), (int) Math.floor(to.y()), (int) Math.floor(to.z()), 1), to.name());
    }

    private static void set(Navigator navigator, Goal goal, String where) {
        ClientServices.require(Harvester.class).stop();
        if (navigator.go(OWNER, goal)) MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "On the way to " + where + ". " + ChatFormatting.GRAY + ".goto stop ends it.");
        else MessageManager.sendMessagePrefix(ChatFormatting.RED + "You cannot set off right now.");
    }

    /** Tells the player how a journey of theirs ended. */
    public static void ended(String owner, Navigator.State state, String problem) {
        if (!OWNER.equals(owner)) return;
        MessageManager.sendMessagePrefix(state == Navigator.State.ARRIVED ? ChatFormatting.GREEN + "You are there."
                : ChatFormatting.RED + "Stopped on the way: " + problem + ".");
    }

    private static Integer whole(String raw) {
        try {
            double value = Double.parseDouble(raw);
            return Math.abs(value) <= 30_000_000 ? Integer.valueOf((int) Math.floor(value)) : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
