package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Errands;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Digs out a box, given by two corners or by its size in front of the player. */
public final class Clear extends Command {
    static final int MOST = 40_000;

    public Clear() { super("clear", "Digs out every block in a box, from the top down; chests and the like stay", "clear <x> <y> <z> <x> <y> <z> | clear <width> <height> <length> | clear stop", "excavate"); }

    @Override public void onCommand(String[] args) {
        Errands errands = ClientServices.require(Errands.class);
        if (args.length == 2 && args[1].equalsIgnoreCase("stop")) { errands.stop(); MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Stopped."); return; }
        var player = Minecraft.getInstance().player;
        if (player == null) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "You need to be in a world."); return; }
        int[] n = new int[args.length - 1];
        try { for (int i = 0; i < n.length; i++) n[i] = Integer.parseInt(args[i + 1]); } catch (NumberFormatException ignored) { sendUsage(); return; }
        BlockPos from, to;
        if (n.length == 6) { from = new BlockPos(n[0], n[1], n[2]); to = new BlockPos(n[3], n[4], n[5]); }
        else if (n.length == 3 && n[0] > 0 && n[1] > 0 && n[2] > 0) {
            BlockPos[] box = ahead(player.blockPosition(), player.getDirection(), n[0], n[1], n[2]);
            from = box[0]; to = box[1];
        } else { sendUsage(); return; }
        long size = (Math.abs((long) from.getX() - to.getX()) + 1) * (Math.abs((long) from.getY() - to.getY()) + 1) * (Math.abs((long) from.getZ() - to.getZ()) + 1);
        if (size > MOST) { MessageManager.sendMessagePrefix(ChatFormatting.RED + "That is " + size + " blocks; " + MOST + " is the most at a time."); return; }
        errands.clear(from, to, false);
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + "Digging out " + size + " blocks. " + ChatFormatting.GRAY + ".clear stop ends it.");
    }

    /** A box in front of somebody, starting with the block before their feet and as much to the left as to the right. */
    static BlockPos[] ahead(BlockPos feet, net.minecraft.core.Direction way, int width, int height, int length) {
        var side = way.getClockWise();
        BlockPos near = feet.relative(way).relative(side, -(width - 1) / 2);
        return new BlockPos[] { near, near.relative(side, width - 1).relative(way, length - 1).above(height - 1) };
    }
}
