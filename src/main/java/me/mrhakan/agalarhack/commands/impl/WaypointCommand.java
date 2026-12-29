package me.mrhakan.agalarhack.commands.impl;

import java.util.List;
import java.util.Locale;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.module.render.Waypoints;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Waypoint;
import me.mrhakan.agalarhack.services.WaypointService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** {@code .waypoint add|remove|list|clear|beam|hide|show|color} */
public class WaypointCommand extends Command {
    public WaypointCommand() {
        super("waypoint", "Saves and manages named positions",
                "waypoint add <name> [x y z] | remove <name> | list | clear [all confirm] | save | beam <name> | show <name> | hide <name> | color <name> <rrggbb>",
                "wp");
    }

    @Override
    public void onCommand(String[] args) {
        Minecraft client = Minecraft.getInstance();
        WaypointService service = ClientServices.require(WaypointService.class);
        if (args.length < 2) { sendUsage(); return; }

        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "add" -> add(client, service, args);
            case "remove", "delete", "del" -> remove(client, service, args);
            case "list" -> list(client, service);
            case "save" -> {
                if (args.length != 2) { sendUsage(); return; }
                if (service.save()) changed(service, "Waypoint file saved.");
                else error("Waypoint file was not saved. Existing files are preserved; resolve the file problem first.");
            }
            case "clear" -> clear(client, service, args);
            case "beam" -> toggle(client, service, args, "beam");
            case "show" -> toggle(client, service, args, "show");
            case "hide" -> toggle(client, service, args, "hide");
            case "color", "colour" -> color(client, service, args);
            default -> sendUsage();
        }
    }

    private void add(Minecraft client, WaypointService service, String[] args) {
        if (client.player == null || client.level == null) {
            error("Join a world first.");
            return;
        }
        if (args.length != 3 && args.length != 6) { sendUsage(); return; }
        String dimension = Waypoints.currentDimension(client);
        int x;
        int y;
        int z;
        if (args.length == 6) {
            try {
                x = Integer.parseInt(args[3]);
                y = Integer.parseInt(args[4]);
                z = Integer.parseInt(args[5]);
            } catch (NumberFormatException notNumbers) {
                error("Coordinates must be whole numbers.");
                return;
            }
        } else {
            x = client.player.getBlockX();
            y = client.player.getBlockY();
            z = client.player.getBlockZ();
        }
        Waypoint waypoint;
        try {
            waypoint = Waypoint.of(args[2], x, y, z, dimension);
        } catch (IllegalArgumentException invalid) {
            error("That name cannot be used.");
            return;
        }
        boolean replacing = service.find(waypoint.name(), dimension).isPresent();
        if (!service.add(waypoint)) {
            error("Waypoint limit reached; remove one first.");
            return;
        }
        changed(service, (replacing ? "Updated " : "Saved ") + waypoint.name() + " at "
                + waypoint.x() + ", " + waypoint.y() + ", " + waypoint.z());
    }

    private void remove(Minecraft client, WaypointService service, String[] args) {
        if (args.length < 3) { sendUsage(); return; }
        String name = words(args, 2, args.length);
        if (service.remove(name, Waypoints.currentDimension(client))) changed(service, "Removed " + name);
        else error("No waypoint named " + name);
    }

    private void list(Minecraft client, WaypointService service) {
        List<Waypoint> all = service.all();
        if (all.isEmpty()) { MessageManager.sendMessagePrefix(ChatFormatting.GRAY + "No waypoints in this session."); return; }
        String dimension = Waypoints.currentDimension(client);
        MessageManager.sendMessagePrefix(ChatFormatting.GRAY + "Waypoints (" + all.size() + "):");
        for (Waypoint point : all) {
            boolean here = point.dimension().equals(dimension);
            String distance = here && client.player != null
                    ? " " + ChatFormatting.DARK_GRAY + Math.round(point.horizontalDistanceTo(client.player.getX(), client.player.getZ())) + "m"
                    : "";
            MessageManager.sendRawMessage((point.visible() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY) + " " + point.name()
                    + ChatFormatting.GRAY + " " + point.x() + ", " + point.y() + ", " + point.z()
                    + (here ? "" : ChatFormatting.DARK_GRAY + " [" + shortDimension(point.dimension()) + "]") + distance);
        }
    }

    /**
     * Clearing every waypoint in every dimension is the one irreversible thing this command does, and
     * the store is the only copy of positions someone spent real time collecting. It therefore needs
     * the word {@code confirm} typed out — a chat command has no dialog to put a Cancel button in,
     * and an extra word is the cheapest thing that cannot be done by reflex.
     *
     * <p>Clearing the current dimension only is left unconfirmed: it is the common, recoverable case,
     * and asking every time would train people to type confirm without reading.
     */
    private void clear(Minecraft client, WaypointService service, String[] args) {
        boolean everywhere = args.length >= 3 && args[2].equalsIgnoreCase("all");
        if (args.length > 4 || (args.length >= 3 && !everywhere)) { sendUsage(); return; }
        if (everywhere) {
            boolean confirmed = args.length == 4 && args[3].equalsIgnoreCase("confirm");
            if (!confirmed) {
                error("This removes every waypoint in every dimension and cannot be undone. "
                        + "Type " + me.mrhakan.agalarhack.AgalarHackClient.prefix
                        + "waypoint clear all confirm if you mean it.");
                return;
            }
            changed(service, "Removed " + service.clearAll() + " waypoints.");
            return;
        }
        String dimension = Waypoints.currentDimension(client);
        if (dimension == null) { error("You need to be in a world to clear this dimension."); return; }
        changed(service, "Removed " + service.clear(dimension) + " waypoints in this dimension.");
    }

    private void toggle(Minecraft client, WaypointService service, String[] args, String action) {
        if (args.length < 3) { sendUsage(); return; }
        String name = words(args, 2, args.length);
        var found = service.find(name, Waypoints.currentDimension(client));
        if (found.isEmpty()) { error("No waypoint named " + name); return; }
        Waypoint point = found.get();
        Waypoint updated = switch (action) {
            case "beam" -> point.withBeam(!point.beam());
            case "show" -> point.withVisible(true);
            default -> point.withVisible(false);
        };
        service.replace(updated);
        changed(service, point.name() + ": " + (action.equals("beam") ? "beam " + (updated.beam() ? "on" : "off")
                : updated.visible() ? "shown" : "hidden"));
    }

    private void color(Minecraft client, WaypointService service, String[] args) {
        if (args.length < 4) { sendUsage(); return; }
        String name = words(args, 2, args.length - 1), color = args[args.length - 1];
        var found = service.find(name, Waypoints.currentDimension(client));
        if (found.isEmpty()) { error("No waypoint named " + name); return; }
        String hex = color.startsWith("#") ? color.substring(1) : color;
        if (hex.length() != 6) { error("Colour must be six hex digits, for example ff8800."); return; }
        int rgb;
        try {
            rgb = Integer.parseInt(hex, 16);
        } catch (NumberFormatException invalid) {
            error("Colour must be six hex digits, for example ff8800.");
            return;
        }
        service.replace(found.get().withColor(rgb));
        changed(service, found.get().name() + " colour set.");
    }

    private static String shortDimension(String dimension) {
        int separator = dimension.indexOf(':');
        return separator < 0 ? dimension : dimension.substring(separator + 1);
    }

    /** Shared by every mutation so persistence feedback cannot drift between command branches. */
    public static String persistenceFeedback(WaypointService service, String savedMessage) {
        return service.hasUnsavedChanges()
                ? "Waypoint changes apply to this session only; the file was not saved. "
                        + "Resolve the file problem, then use .waypoint save to retry without repeating the change."
                : savedMessage;
    }

    private static void changed(WaypointService service, String message) {
        MessageManager.sendMessagePrefix((service.hasUnsavedChanges() ? ChatFormatting.YELLOW : ChatFormatting.GREEN)
                + persistenceFeedback(service, message));
    }
    private static void error(String message) { MessageManager.sendMessagePrefix(ChatFormatting.RED + message); }
}
