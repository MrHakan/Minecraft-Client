package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.MessageManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What a player has to know about their files: that one could not be read, or that something could not be saved.
 *
 * <p>Notifications are no good for it. Most of this is found out while the game is still loading, they are gone after four
 * seconds, only a world shows them, and with a broken config the module for them is off. So this is said at the title
 * screen once that is there, and again in the chat of the first world, where it can be read up on.
 */
public final class FileNotices {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-files");
    private static final List<String> atTitle = new ArrayList<>(), inChat = new ArrayList<>();

    /** On its own, because the services that report here are tested without a game. */
    public static final class Toast {
        /** Twenty seconds, for nothing else says it before a world is opened. */
        public static final SystemToast.SystemToastId ID = new SystemToast.SystemToastId(20_000L);
        private Toast() { }
    }

    private FileNotices() { }

    public static synchronized void tell(String message) {
        LOGGER.warn("[Agalar Hack] {}", message);
        if (inChat.contains(message)) return;
        atTitle.add(message);
        inChat.add(message);
    }

    /** What has not been said in a chat yet, for the game test. */
    public static synchronized List<String> waiting() { return List.copyOf(inChat); }

    public static synchronized void tick(Minecraft mc) {
        if (inChat.isEmpty() && atTitle.isEmpty() || mc.gui.overlay() != null) return;
        if (mc.player != null) {
            inChat.forEach(message -> MessageManager.sendMessagePrefix(ChatFormatting.YELLOW + message));
            inChat.clear();
            atTitle.clear();
        } else if (mc.level == null && mc.gui.screen() != null) {
            atTitle.forEach(message -> SystemToast.add(mc.gui.toastManager(), Toast.ID, Component.literal(AgalarHackClient.NAME), Component.literal(message)));
            atTitle.clear();
        }
    }
}
