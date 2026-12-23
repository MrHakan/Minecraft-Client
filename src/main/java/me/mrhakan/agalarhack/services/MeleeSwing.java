package me.mrhakan.agalarhack.services;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;

/**
 * One melee hit, exactly as clicking makes it.
 *
 * <p>Up to 26.2 {@code LocalPlayer.swing} both played the animation and told the server. In 26.4 it
 * only plays the animation; the server learns of the swing from a separate punch packet that
 * {@code Minecraft.startAttack} sends after it, and that packet is also what restarts the attack
 * charge on the server. Every automated hit goes through here so none of them can forget it.
 */
public final class MeleeSwing {
    private MeleeSwing() { }

    public static void attack(Minecraft mc, Entity target) {
        if (mc.player == null || mc.gameMode == null || target == null) return;
        var animation = mc.player.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation();
        mc.gameMode.attack(mc.player, target);
        mc.player.swing(InteractionHand.MAIN_HAND, animation, false);
        mc.player.connection.send(ServerboundPunchPacket.INSTANCE);
    }
}
