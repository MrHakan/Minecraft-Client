package me.mrhakan.agalarhack.ui;

import me.mrhakan.agalarhack.AgalarHackClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Client screen hierarchy; transient edit sessions can clean up when the whole branch closes. */
public interface ClientScreen {
    default Screen parentScreen() { return null; }
    default void abandoned() { }

    /** Leaves the menu altogether, telling every screen on the way out that it was abandoned. */
    static void closeAll() {
        AgalarHackClient.UI_SESSION.transition(null);
        Minecraft.getInstance().gui.setScreen(null);
    }
}
