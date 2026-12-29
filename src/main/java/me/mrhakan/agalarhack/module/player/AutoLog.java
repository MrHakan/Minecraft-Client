package me.mrhakan.agalarhack.module.player;

import java.util.Locale;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/**
 * Disconnects on low health, then switches itself off.
 *
 * <p>Off, because coming back at the same health would throw you straight out again. AutoReconnect is
 * switched off too, for the opposite reason: it would put you straight back in.
 */
public final class AutoLog extends Module {
    public AutoLog() { super("AutoLog", Category.PLAYER, "Leaves the server when you are about to die, and then switches itself and AutoReconnect off"); }

    @Override public void selfSettings() {
        addNumberSetting("health", 6, 1, 19, "Leave at or below this many health points; 2 is one heart");
        addBooleanSetting("countAbsorption", true, "Count golden hearts as health");
        addBooleanSetting("unlessTotem", true, "Stay while you are holding a totem");
        addBooleanSetting("singleplayer", false, "Also in your own worlds");
    }

    @Override public void onUpdate() {
        if (mc.player == null || mc.player.isCreative() || mc.player.isSpectator() || !mc.player.isAlive()) return;
        if (mc.hasSingleplayerServer() && !getBooleanSetting("singleplayer", false)) return;
        float health = mc.player.getHealth() + (getBooleanSetting("countAbsorption", true) ? mc.player.getAbsorptionAmount() : 0);
        if (health > getNumberSetting("health", 6)) return;
        if (getBooleanSetting("unlessTotem", true) && (mc.player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)
                || mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING))) return;
        setToggled(false);
        Module reconnect = AgalarHackClient.moduleManager.getModule("AutoReconnect");
        if (reconnect != null && reconnect.isToggled()) reconnect.setToggled(false);
        mc.player.connection.getConnection().disconnect(Component.literal(String.format(Locale.ROOT, "AutoLog: %.1f health left", health)));
    }
}
