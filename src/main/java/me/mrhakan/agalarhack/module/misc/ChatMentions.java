package me.mrhakan.agalarhack.module.misc;

import java.util.Set;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ChatMatcher;
import me.mrhakan.agalarhack.services.NotificationService;
import me.mrhakan.agalarhack.services.NotificationSounds;

/**
 * Notifies when your name, a friend's name, or a configured keyword appears in chat.
 *
 * <p>Observation only: messages are never modified or hidden by this module. Fabric 26.4 has no
 * client hook for rewriting a chat line, so adding timestamps or inline highlighting would need a
 * mixin into chat rendering; that is deliberately left out rather than done fragilely.
 */
public class ChatMentions extends Module {
    private String parsedKeywords;
    private Set<String> keywords = Set.of();
    private long lastNotified;

    public ChatMentions() {
        super("ChatMentions", Category.MISC, "Notifies when your name, a friend, or a keyword appears in chat");
    }

    @Override
    public void selfSettings() {
        addBooleanSetting("ownName", true, "Notify when your own name is mentioned");
        addBooleanSetting("friendNames", false, "Notify when a friend's name is mentioned");
        settings.addStringSetting("keywords", "", "Other words to be told of, separated by commas");
        addBooleanSetting("sound", true, "Play the notification cue for mentions");
        addNumberSetting("soundVolume", 0.6, 0.05, 1.0, "Mention cue volume");
        addNumberSetting("cooldown", 1000, 0, 10000, "Milliseconds between mention notifications");
    }

    /**
     * Decides whether a received chat line is a mention.
     *
     * @return the reason to show, or null when the line is not a mention
     */
    public String mentionReason(String message) {
        if (message == null || message.isBlank() || mc.player == null) return null;
        String self = mc.player.getName().getString(), speaker = ChatMatcher.speaker(message, online());
        // Your own messages contain your name by definition; they are not mentions.
        if (speaker == null ? startsWithOwnName(message, self) : speaker.equals(self)) return null;
        if (echoes(message, self)) return null;
        if (getBooleanSetting("ownName", true) && ChatMatcher.containsWord(message, self)) {
            return "You were mentioned in chat";
        }
        if (getBooleanSetting("friendNames", false) && AgalarHackClient.FRIEND_MANAGER != null) {
            for (String friend : AgalarHackClient.FRIEND_MANAGER.getFriends()) {
                // Nor is what a friend says a mention of them.
                if (!friend.equalsIgnoreCase(speaker) && ChatMatcher.containsWord(message, friend)) return friend + " was mentioned in chat";
            }
        }
        if (ChatMatcher.containsAny(message, keywords())) return "Keyword mentioned in chat";
        return null;
    }

    /**
     * Whether the line looks like the local player speaking.
     *
     * <p>Chat formats vary by server, so this only checks whether the name appears before any text
     * the player could have typed - enough to avoid notifying on your own messages without trying to
     * parse every possible format.
     */
    private static boolean startsWithOwnName(String message, String self) {
        // ChatMatcher rather than a second lowercase-and-search written out here, which is what this
        // was and which carried the same fault the shared one was fixed for: the index came from a
        // lowercased copy and the slice came from the message. Lowercasing a Turkish capital I with a
        // dot gives two characters, so on a line like "\u0130\u0130\u0130\u0130 Bob" the copy is longer than the
        // message and substring ran off the end - and unlike the chat decorator, nothing here
        // swallows that: ModuleGuard catches it and switches the module off. An ordinary sentence on
        // a Turkish server disabled mention notifications.
        int index = ChatMatcher.indexOfWord(message, self, 0);
        if (index < 0) return false;
        String prefix = message.substring(0, index);
        return prefix.length() <= 4 && prefix.chars().noneMatch(Character::isLetterOrDigit);
    }

    /** How long what was said takes to come back from the server at the most. */
    private static final long ECHO = 5000;
    private String said = "";
    private long saidAt;

    /** What the player has just sent. Whatever the server makes of it, it comes back with their name in front of it. */
    public void said(String message) {
        said = message.trim();
        saidAt = System.currentTimeMillis();
    }

    private boolean echoes(String message, String self) {
        if (said.isEmpty() || System.currentTimeMillis() - saidAt > ECHO) return false;
        int name = ChatMatcher.indexOfWord(message, self, 0);
        return name >= 0 && message.indexOf(said, name + self.length()) >= 0;
    }

    private Set<String> online() {
        Set<String> names = new java.util.LinkedHashSet<>();
        names.add(mc.player.getName().getString());
        if (mc.getConnection() != null) mc.getConnection().getOnlinePlayers().forEach(info -> names.add(info.getProfile().name()));
        return names;
    }

    /**
     * Called by the client's chat bridge for every received message.
     *
     * @param gameMessage what the server says itself. Many servers send all of their chat that way, so it counts when
     *                    somebody who is online speaks in it, and not when it only tells of somebody
     */
    public void onChatMessage(String message, boolean gameMessage) {
        String reason = mentionReason(message);
        if (reason == null || gameMessage && ChatMatcher.speaker(message, online()) == null) return;
        long now = System.currentTimeMillis();
        if (now - lastNotified < getNumberSetting("cooldown", 1000)) return;
        lastNotified = now;
        service(NotificationService.class).publish(NotificationService.Type.INFO, reason);
        if (getBooleanSetting("sound", true)) {
            NotificationSounds.play(NotificationService.Type.INFO, (float) getNumberSetting("soundVolume", 0.6));
        }
    }

    /**
     * Every term this module would treat as a mention, lower-cased.
     *
     * <p>Exposed so the inline highlighting colours exactly what the notification fired on. Deriving
     * the terms a second time is how a marker and its colouring drift apart: the moment either side
     * changes what counts, the line says one thing and the toast says another.
     */
    public Set<String> mentionTerms() {
        Set<String> terms = new java.util.LinkedHashSet<>(keywords());
        if (mc.player != null && getBooleanSetting("ownName", true)) {
            terms.add(mc.player.getName().getString().toLowerCase(java.util.Locale.ROOT));
        }
        if (getBooleanSetting("friendNames", false) && AgalarHackClient.FRIEND_MANAGER != null) {
            for (String friend : AgalarHackClient.FRIEND_MANAGER.getFriends()) {
                if (friend != null && !friend.isBlank()) terms.add(friend.toLowerCase(java.util.Locale.ROOT));
            }
        }
        return terms;
    }

    private Set<String> keywords() {
        String raw = getStringSetting("keywords", "");
        if (!raw.equals(parsedKeywords)) {
            keywords = ChatMatcher.parse(raw);
            parsedKeywords = raw;
        }
        return keywords;
    }

    @Override public boolean runsWithoutWorld() { return true; }
    @Override public void onDisable() { lastNotified = 0; }
}
