package me.mrhakan.agalarhack.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Lays what this game has changed over what is in the config file.
 *
 * <p>The file is not this game's alone. It may hold the settings of an add-on that is not there today, and a second game
 * started from the same folder writes to it as well. Written anew from the modules that happen to be loaded, it lost both.
 * So only what is different from the last time goes in, and everything else stays as it is found.
 */
public final class ConfigMerge {
    private static final String SETTINGS = "settings";

    private ConfigMerge() { }

    /**
     * @param file   the modules in the file, changed in place
     * @param before the modules of this game when it last wrote them, or null for the first time, when all of them count
     * @param now    the same modules as they are now
     */
    public static void lay(JsonObject file, JsonObject before, JsonObject now) {
        for (String module : now.keySet()) {
            JsonObject is = settings(now, module), was = settings(before, module), target = settings(file, module);
            if (target == null) {
                file.add(module, now.get(module).deepCopy());
                continue;
            }
            if (is == null) continue;
            for (var entry : is.entrySet()) {
                if (was == null || !entry.getValue().equals(was.get(entry.getKey()))) target.add(entry.getKey(), entry.getValue());
            }
            if (was != null) for (String gone : was.keySet()) if (!is.has(gone)) target.remove(gone);
        }
    }

    private static JsonObject settings(JsonObject modules, String module) {
        JsonElement entry = modules == null ? null : modules.get(module);
        return entry != null && entry.isJsonObject() && entry.getAsJsonObject().get(SETTINGS) instanceof JsonObject settings ? settings : null;
    }
}
