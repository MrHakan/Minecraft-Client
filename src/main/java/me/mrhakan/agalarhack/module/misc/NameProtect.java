package me.mrhakan.agalarhack.module.misc;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.mrhakan.agalarhack.managers.FriendManager;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;

/** For screenshots and streams. Only what this client draws changes; everyone else still sees your name. */
public final class NameProtect extends Module {
    public NameProtect() { super("NameProtect", Category.MISC, "Replaces your name in chat on your own screen"); }

    @Override public void selfSettings() {
        settings.addStringSetting("alias", "You", "What to show instead of your name");
        addBooleanSetting("friends", false, "Hide the names of your friends too, as Friend");
    }

    /** @return the text with the names replaced, whole words only and whatever their case */
    public static String hide(String text, String name, String alias) {
        if (text == null || name == null || name.isBlank()) return text;
        return Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE)
                .matcher(text).replaceAll(Matcher.quoteReplacement(alias == null ? "" : alias));
    }

    /** One run of a chat line, as it should be drawn. */
    public String protect(String text) {
        String hidden = mc.player == null ? text : hide(text, mc.player.getGameProfile().name(), getStringSetting("alias", "You"));
        if (getBooleanSetting("friends", false)) {
            for (String friend : service(FriendManager.class).getFriends()) hidden = hide(hidden, friend, "Friend");
        }
        return hidden;
    }
}
