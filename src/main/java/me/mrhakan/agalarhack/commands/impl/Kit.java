package me.mrhakan.agalarhack.commands.impl;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Errands;
import me.mrhakan.agalarhack.services.KitService;
import me.mrhakan.agalarhack.services.WaypointService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/** Remembers what is carried under a name, and gets the same together again out of chests. */
public final class Kit extends Command {
    public Kit() {
        super("kit", "Remembers what you carry, and stocks up to it again from the chests around, or at a waypoint called base",
                "kit save <name> | kit get <name> | kit swap <name> | kit show <name> | kit delete <name> | kit list | kit stop", "restock");
    }

    private static void say(ChatFormatting color, String message) { MessageManager.sendMessagePrefix(color + message); }

    @Override public void onCommand(String[] args) {
        KitService kits = ClientServices.require(KitService.class);
        Errands errands = ClientServices.require(Errands.class);
        String action = args.length < 2 ? "" : args[1].toLowerCase(Locale.ROOT);
        if (args.length == 2 && action.equals("list")) {
            say(ChatFormatting.GRAY, kits.all().isEmpty() ? "No kits yet. .kit save <name> makes one of what you carry." : "Kits: " + ChatFormatting.WHITE + String.join(", ", kits.all().keySet()));
            return;
        }
        if (args.length == 2 && action.equals("stop")) { errands.stop(); say(ChatFormatting.GREEN, "Stopped."); return; }
        if (args.length != 3) { sendUsage(); return; }
        String name = args[2];
        if (action.equals("save")) { save(kits, name); return; }
        if (action.equals("delete")) { say(kits.remove(name) ? ChatFormatting.GREEN : ChatFormatting.RED, kits.find(name) == null ? "There is no kit " + name + " any more." : "It could not be deleted."); return; }
        if (!action.equals("get") && !action.equals("swap") && !action.equals("show")) { sendUsage(); return; }
        Map<Item, Integer> kit = items(kits.find(name));
        if (kit == null) { say(ChatFormatting.RED, "There is no kit " + ChatFormatting.WHITE + name + ChatFormatting.RED + ". .kit list shows them."); return; }
        if (action.equals("show")) { say(ChatFormatting.GRAY, name + ": " + ChatFormatting.WHITE + Errands.names(kit)); return; }
        var mc = Minecraft.getInstance();
        if (mc.player == null) { say(ChatFormatting.RED, "You need to be in a world."); return; }
        var home = ClientServices.require(WaypointService.class).find("base", me.mrhakan.agalarhack.module.render.Waypoints.currentDimension(mc)).orElse(null);
        errands.stockUp(name, kit, action.equals("swap"), home);
        say(ChatFormatting.GREEN, "Getting the kit " + name + " together. " + ChatFormatting.GRAY + ".kit stop ends it.");
    }

    private void save(KitService kits, String name) {
        var player = Minecraft.getInstance().player;
        if (player == null) { say(ChatFormatting.RED, "You need to be in a world."); return; }
        Map<String, Integer> items = new LinkedHashMap<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            var stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty()) items.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
        }
        if (items.isEmpty()) { say(ChatFormatting.RED, "You carry nothing."); return; }
        if (kits.put(name, items)) say(ChatFormatting.GREEN, "Kit " + name + " is what you carry now, " + items.size() + " kinds of item.");
        else say(ChatFormatting.RED, "That could not be saved. A name is one word of letters, digits, - and _.");
    }

    /** Null for no such kit. What this version of the game does not have is left out. */
    private static Map<Item, Integer> items(Map<String, Integer> stored) {
        if (stored == null) return null;
        Map<Item, Integer> items = new LinkedHashMap<>();
        stored.forEach((id, count) -> {
            Identifier key = Identifier.tryParse(id);
            if (key != null && BuiltInRegistries.ITEM.containsKey(key)) items.put(BuiltInRegistries.ITEM.getValue(key), count);
        });
        return items;
    }
}
