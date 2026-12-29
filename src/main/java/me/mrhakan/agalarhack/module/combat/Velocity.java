package me.mrhakan.agalarhack.module.combat;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Scales the motion the server gives the player: hits, explosions and anything else that pushes.
 *
 * <p>The packet has been handled when this runs, so what is scaled is the change it made. Motion the
 * player already had is theirs and is left alone.
 */
public final class Velocity extends Module {
    public Velocity() { super("Velocity", Category.COMBAT, "Reduces the knockback the server sends you"); }

    @Override public void selfSettings() {
        addNumberSetting("horizontal", 0, 0, 100, "Percent of sideways knockback to keep");
        addNumberSetting("vertical", 0, 0, 100, "Percent of upward knockback to keep");
    }

    /** What the player should be moving at, given what they moved at before and after the push. */
    public static Vec3 scaled(Vec3 before, Vec3 after, double horizontal, double vertical) {
        return new Vec3(before.x + (after.x - before.x) * horizontal, before.y + (after.y - before.y) * vertical,
                before.z + (after.z - before.z) * horizontal);
    }

    /** Called with the motion from just before a packet that may have changed it. */
    public static void afterPush(Vec3 before) {
        var player = Minecraft.getInstance().player;
        if (player == null || before == null || player.getDeltaMovement().equals(before) || AgalarHackClient.moduleManager == null) return;
        // To the server whoever flies out of lava is falling all that time, and with every burn it sends the speed of that along: right down into the lava again.
        if (AgalarHackClient.moduleManager.getModule("Flight") instanceof me.mrhakan.agalarhack.module.movement.Flight flight && flight.lent()) { player.setDeltaMovement(before); return; }
        if (AgalarHackClient.moduleManager.getModule("Velocity") instanceof Velocity module && module.isToggled()) {
            player.setDeltaMovement(scaled(before, player.getDeltaMovement(), module.getNumberSetting("horizontal", 0) / 100,
                    module.getNumberSetting("vertical", 0) / 100));
        }
    }
}
