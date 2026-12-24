package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Errands;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** Calls on every villager around. */
public final class Trade extends Command {
    public Trade() { super("trade", "Calls on every villager around you; AutoTrade does the trading", "trade [radius] | trade stop"); }

    @Override public void onCommand(String[] args) {
        Errands errands = ClientServices.require(Errands.class);
        if (args.length > 2) { sendUsage(); return; }
        if (args.length == 2 && args[1].equalsIgnoreCase("stop")) { errands.stop(); MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Stopped."); return; }
        if (Minecraft.getInstance().player == null) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "You need to be in a world."); return; }
        int radius = 32;
        if (args.length == 2) try { radius = Math.clamp(Integer.parseInt(args[1]), 2, 96); } catch (NumberFormatException ignored) { sendUsage(); return; }
        var module = AgalarHackClient.moduleManager.getModule("AutoTrade");
        if (!module.isToggled()) module.toggle();
        if (!module.getBooleanSetting("close", true)) MessageManager.sendMessagePrefix(ChatFormatting.YELLOW + "AutoTrade's close setting is off, so you will have to close every villager yourself.");
        errands.callOnVillagers(radius);
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Calling on the villagers within " + radius + " blocks. " + ChatFormatting.GRAY + "What to sell and buy is set in AutoTrade.");
    }
}
