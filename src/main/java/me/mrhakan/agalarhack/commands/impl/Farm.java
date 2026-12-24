package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Errands;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** Works the field around the player until told to stop. */
public final class Farm extends Command {
    public Farm() { super("farm", "Walks the field around you, harvests, plants again, and fills the chests beside it", "farm [radius] | farm stop"); }

    @Override public void onCommand(String[] args) {
        Errands errands = ClientServices.require(Errands.class);
        if (args.length > 2) { sendUsage(); return; }
        if (args.length == 2 && args[1].equalsIgnoreCase("stop")) { errands.stop(); MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Stopped."); return; }
        if (Minecraft.getInstance().player == null) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "You need to be in a world."); return; }
        int radius = 16;
        if (args.length == 2) try { radius = Math.clamp(Integer.parseInt(args[1]), 2, 48); } catch (NumberFormatException ignored) { sendUsage(); return; }
        errands.farm(radius);
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Working the field, " + radius + " blocks around. " + ChatFormatting.GRAY + ".farm stop ends it.");
    }
}
