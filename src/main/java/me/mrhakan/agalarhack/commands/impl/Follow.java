package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Errands;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** Stays close to another player. */
public final class Follow extends Command {
    public Follow() { super("follow", "Walks after another player and stays close", "follow <player> [distance] | follow stop"); }

    @Override public void onCommand(String[] args) {
        Errands errands = ClientServices.require(Errands.class);
        if (args.length < 2 || args.length > 3) { sendUsage(); return; }
        if (args[1].equalsIgnoreCase("stop")) { errands.stop(); MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Stopped."); return; }
        if (Minecraft.getInstance().level == null) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "You need to be in a world."); return; }
        int gap = 3;
        if (args.length == 3) try { gap = Math.clamp(Integer.parseInt(args[2]), 1, 32); } catch (NumberFormatException ignored) { sendUsage(); return; }
        var target = errands.find(args[1]);
        if (target == null) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "You cannot see a player called " + ChatFormatting.WHITE + args[1] + ChatFormatting.RED + "."); return; }
        errands.follow(target.getName().getString(), gap);
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Following " + target.getName().getString() + ". " + ChatFormatting.GRAY + ".follow stop ends it.");
    }
}
