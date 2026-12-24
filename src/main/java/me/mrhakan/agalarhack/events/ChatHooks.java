package me.mrhakan.agalarhack.events;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import me.mrhakan.agalarhack.AgalarHackClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Bridge between the chat mixin and the client.
 *
 * <p>Fabric 26.4 offers {@code ALLOW_CHAT} and {@code CHAT} but nothing that rewrites a line before
 * it is drawn, so a timestamp needs the one place every added message passes through. This keeps the
 * mixin trivial: it holds no state beyond the formatter, resolves the module defensively, and never
 * lets a failure escape into Minecraft's chat handling — a client that cannot draw chat is far worse
 * than one without timestamps.
 */
public final class ChatHooks {
    private ChatHooks() { }

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter WITH_SECONDS = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * @param message the line about to be added
     * @return the line to add, unchanged when the feature is off or anything goes wrong
     */
    /**
     * Whether ChatMentions would consider this line a mention.
     *
     * <p>Asked rather than re-derived, so the marker and the notification can never disagree about
     * what counts - two implementations of "is this about me" would drift the moment either changed.
     * Returns false when that module is off, because a marker with no matching notification would be
     * a cue the player never configured.
     */
    private static boolean mentions(Component message) {
        var manager = AgalarHackClient.moduleManager;
        if (manager == null) return false;
        var module = manager.getModule("ChatMentions");
        if (!(module instanceof me.mrhakan.agalarhack.module.misc.ChatMentions chat) || !chat.isToggled()) {
            return false;
        }
        return chat.mentionReason(message.getString()) != null;
    }

    /**
     * Colours the matched words inside a line, keeping everything else exactly as it arrived.
     *
     * <p>Rebuilt run by run through {@code visit}, which hands over each piece of text with the style
     * already resolved for it — so the server's own colours, and any click or hover attached to a
     * run, survive. Only the matched words have a colour laid over them.
     *
     * <p>One limitation worth knowing: a keyword split across two differently styled runs is not
     * matched, because each run is segmented on its own. Chat that arrives as one styled run, which
     * is nearly all of it, is unaffected.
     */
    private static Component highlight(Component message, java.util.Set<String> terms) {
        MutableComponent rebuilt = Component.empty();
        message.visitUnbounded((style, text) -> {
            for (var segment : me.mrhakan.agalarhack.services.ChatMatcher.highlight(text, terms)) {
                MutableComponent part = Component.literal(segment.text()).setStyle(style);
                if (segment.matched()) {
                    part = part.withStyle(existing -> existing.withColor(ChatFormatting.GOLD).withBold(true));
                }
                rebuilt.append(part);
            }
            return java.util.Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        return rebuilt;
    }

    /** The terms ChatMentions would fire on, or empty when that module is off. */
    private static java.util.Set<String> mentionTerms() {
        var manager = AgalarHackClient.moduleManager;
        if (manager == null) return java.util.Set.of();
        var module = manager.getModule("ChatMentions");
        if (!(module instanceof me.mrhakan.agalarhack.module.misc.ChatMentions chat) || !chat.isToggled()) {
            return java.util.Set.of();
        }
        return chat.mentionTerms();
    }

    /** Rewrites the names NameProtect covers, run by run so colours and clicks survive. */
    private static Component protect(Component message, me.mrhakan.agalarhack.module.misc.NameProtect module) {
        String whole = message.getString();
        if (module.protect(whole).equals(whole)) return message;
        MutableComponent rebuilt = Component.empty();
        message.visitUnbounded((style, text) -> {
            rebuilt.append(Component.literal(module.protect(text)).setStyle(style));
            return java.util.Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        return rebuilt;
    }

    public static Component decorate(Component message) {
        if (message == null) return null;
        try {
            var manager = AgalarHackClient.moduleManager;
            if (manager == null) return message;
            if (manager.getModule("NameProtect") instanceof me.mrhakan.agalarhack.module.misc.NameProtect names && names.isToggled()) {
                message = protect(message, names);
            }
            var module = manager.getModule("BetterChat");
            if (!(module instanceof me.mrhakan.agalarhack.module.misc.BetterChat chat) || !chat.isToggled()) {
                return message;
            }
            Component body = message;
            boolean mentioned = mentions(message);
            if (mentioned && chat.getBooleanSetting("highlightMentions", true)) {
                var terms = mentionTerms();
                if (!terms.isEmpty()) body = highlight(message, terms);
            }
            MutableComponent prefix = null;
            if (chat.getBooleanSetting("markMentions", true) && mentioned) {
                prefix = Component.literal("\u00bb ").withStyle(style -> style.withColor(ChatFormatting.GOLD));
            }
            if (chat.getBooleanSetting("timestamps", true)) {
                String stamp = LocalTime.now().format(chat.getBooleanSetting("seconds", false) ? WITH_SECONDS : SHORT);
                MutableComponent stampPart = Component.literal("[" + stamp + "] ")
                        .withStyle(style -> style.withColor(ChatFormatting.DARK_GRAY));
                prefix = prefix == null ? stampPart : stampPart.append(prefix);
            }
            return prefix == null ? body : prefix.append(body);
        } catch (RuntimeException failure) {
            // Chat that fails to draw is far worse than chat without a timestamp.
            AgalarHackClient.LOGGER.error("Chat decoration failed; showing the message unchanged", failure);
            return message;
        }
    }
}
