package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Errands;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Digs a tunnel the way the player looks. */
public final class Tunnel extends Command {
    public Tunnel() { super("tunnel", "Digs a tunnel straight ahead", "tunnel <length> [width] [height] | tunnel stop"); }

    @Override public void onCommand(String[] args) {
        Errands errands = ClientServices.require(Errands.class);
        if (args.length == 2 && args[1].equalsIgnoreCase("stop")) { errands.stop(); MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Stopped."); return; }
        if (args.length < 2 || args.length > 4) { sendUsage(); return; }
        var player = Minecraft.getInstance().player;
        if (player == null) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "You need to be in a world."); return; }
        int length, width = 1, height = 2;
        try {
            length = Integer.parseInt(args[1]);
            if (args.length > 2) width = Integer.parseInt(args[2]);
            if (args.length > 3) height = Integer.parseInt(args[3]);
        } catch (NumberFormatException ignored) { sendUsage(); return; }
        if (length < 1 || width < 1 || width > 9 || height < 2 || height > 9 || (long) length * width * height > Clear.MOST) { sendUsage(); return; }
        BlockPos[] box = Clear.ahead(player.blockPosition(), player.getDirection(), width, height, length);
        errands.clear(box[0], box[1], true);
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Tunnelling " + length + " blocks " + player.getDirection().getName() + ". " + ChatFormatting.GRAY + ".tunnel stop ends it.");
    }
}
