package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.module.movement.Pathfinder;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Waypoint;
import me.mrhakan.agalarhack.services.WaypointService;
import me.mrhakan.agalarhack.services.nav.Flyer;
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

    /** For {@code .fly}, which is this one insisting on the wings. */
    protected Goto(String name, String description, String usage) { super(name, description, usage); }

    /** Whether to fly however near it is, and not to go at all without an elytra. */
    protected boolean insists() { return false; }

    @Override
    public void onCommand(String[] args) {
        if (args.length < 2) { sendUsage(); return; }
        Navigator navigator = ClientServices.require(Navigator.class);
        if (args[1].equalsIgnoreCase("stop") || args[1].equalsIgnoreCase("cancel")) {
            Harvester harvester = ClientServices.require(Harvester.class);
            Flyer flyer = ClientServices.require(Flyer.class);
            var errands = ClientServices.require(me.mrhakan.agalarhack.services.Errands.class);
            boolean busy = navigator.active() || harvester.active() || flyer.active() || errands.doing() != null;
            errands.stop();
            var builder = ClientServices.require(me.mrhakan.agalarhack.services.builder.Builder.class);
            busy |= builder.running();
            builder.stop();
            harvester.stop();
            flyer.stop();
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
            else set(navigator, Goal.column(x, z), x, z, x + ", " + z);
        } else if (args.length == 4) {
            Integer x = whole(args[1]), y = whole(args[2]), z = whole(args[3]);
            if (x == null || y == null || z == null) sendUsage();
            else set(navigator, Goal.at(x, y, z), x, z, x + ", " + y + ", " + z);
        } else if (args.length == 2) {
            waypoint(navigator, args[1]);
        } else sendUsage();
    }

    private void waypoint(Navigator navigator, String name) {
        String dimension = me.mrhakan.agalarhack.module.render.Waypoints.currentDimension(Minecraft.getInstance());
        var found = ClientServices.require(WaypointService.class).find(name, dimension);
        if (found.isEmpty()) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "No waypoint called " + ChatFormatting.WHITE + name + ChatFormatting.RED + " in this dimension.");
            return;
        }
        Waypoint to = found.get();
        // A waypoint is where somebody stood once. The ground there may have changed by a block since.
        set(navigator, Goal.near((int) Math.floor(to.x()), (int) Math.floor(to.y()), (int) Math.floor(to.z()), 1), to.x(), to.z(), to.name());
    }

    private void set(Navigator navigator, Goal goal, double x, double z, String where) {
        if (!Minecraft.getInstance().level.getWorldBorder().isWithinBounds(x, z)) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "You cannot get there: " + where + " is beyond the border of this world.");
            return;
        }
        ClientServices.require(Harvester.class).stop();
        Flyer flyer = ClientServices.require(Flyer.class);
        flyer.stop();
        String lacking = flyer.lacking();
        if (insists() && lacking != null) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "You cannot fly there: " + lacking + "."); return; }
        if (lacking == null && (insists() || worthFlying(x, z)) && flyer.go(OWNER, x, z, goal)) {
            MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Flying to " + where + ". " + ChatFormatting.GRAY + ".goto stop ends it.");
            return;
        }
        if (navigator.go(OWNER, goal)) MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "On the way to " + where + ". " + ChatFormatting.GRAY + ".goto stop ends it.");
        else MessageManager.sendMessagePrefix(ChatFormatting.RED + "You cannot set off right now.");
    }

    private static boolean worthFlying(double x, double z) {
        var player = Minecraft.getInstance().player;
        return AgalarHackClient.moduleManager.getModule("Pathfinder") instanceof Pathfinder pathfinder && pathfinder.getBooleanSetting("fly", true)
                && Math.hypot(x - player.getX(), z - player.getZ()) >= pathfinder.getNumberSetting("flyFrom", 250);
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
