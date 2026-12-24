package me.mrhakan.agalarhack.services;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Digging a block without holding the attack button.
 *
 * <p>Every tick the attack button is up, vanilla tells the server that digging was given up. Something
 * that digs from a tick handler therefore had its first tick cancelled and sent a start, an abort and
 * then a finish with nothing between them. Digs made here hold that check off for exactly one tick, so
 * the server hears what it hears from a held button, and the abort still comes the tick after the
 * last one.
 */
public final class BlockDigging {
    private BlockDigging() { }

    private static boolean dug;

    /** One tick of digging at a block, with the swing that goes with it. */
    public static boolean dig(Minecraft mc, BlockPos pos, Direction face) {
        if (mc.player == null || mc.gameMode == null) return false;
        dug = true;
        if (!mc.gameMode.continueDestroyBlock(pos, face)) return false;
        MeleeSwing.swing(mc);
        return true;
    }

    /** Gives up on whatever was being dug. */
    public static void stop(Minecraft mc) {
        dug = false;
        if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
    }

    /** For the mixin: whether something here dug since the last time this was asked. */
    public static boolean takeHold() {
        boolean held = dug;
        dug = false;
        return held;
    }
}
