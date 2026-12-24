package me.mrhakan.agalarhack.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.input.KeyChord;
import me.mrhakan.agalarhack.input.LegacyKeys;
import me.mrhakan.agalarhack.services.MacroDefinitions;

/**
 * Reads and writes the macro file, with the same rules as the other stores: a damaged envelope is
 * rejected so the file is preserved, while individual bad entries are skipped so the rest still load.
 *
 * <p>Version 2 stores the key by Minecraft's name for it. Version 1 stored its GLFW number, which
 * stopped meaning anything when 26.3 moved to SDL; {@link KeyChord#parse} still reads it.
 */
public final class MacroCodec {
    public static final int MAX_BYTES = 32768;
    public static final int SCHEMA_VERSION = 2;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private MacroCodec() { }

    public static List<MacroDefinitions.Macro> decode(String raw) {
        if (raw == null) throw new IllegalArgumentException("Missing macro data");
        if (raw.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException("Macros exceed " + MAX_BYTES + " bytes");
        }
        var root = JsonParser.parseString(raw);
        if (!root.isJsonObject()) throw new IllegalArgumentException("Macro file must be an object");
        JsonObject object = root.getAsJsonObject();
        SchemaVersions.require(object, SCHEMA_VERSION, "macro");
        if (!object.has("macros") || !object.get("macros").isJsonArray()) {
            throw new IllegalArgumentException("Macro file has no macro list");
        }
        List<MacroDefinitions.Macro> result = new ArrayList<>();
        for (var element : object.getAsJsonArray("macros")) {
            if (result.size() >= MacroDefinitions.MAX_MACROS) break;
            var macro = read(element);
            if (macro != null) result.add(macro);
        }
        return result;
    }

    private static MacroDefinitions.Macro read(com.google.gson.JsonElement element) {
        if (element == null || !element.isJsonObject()) return null;
        JsonObject object = element.getAsJsonObject();
        try {
            var kind = MacroDefinitions.parseKind(string(object, "kind"));
            String action = string(object, "action");
            if (kind == null || action == null) return null;
            KeyChord key = readKey(object);
            if (key.unbound()) return null;
            return new MacroDefinitions.Macro(key.mouse() ? key.mouseButton() : key.key(), key.mouse(), kind, action);
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    private static KeyChord readKey(JsonObject object) {
        String name = string(object, "key");
        if (name != null) return name.startsWith("key.") ? KeyChord.parse(name, 0) : KeyChord.EMPTY;
        int old = object.get("key").getAsJsonPrimitive().getAsBigDecimal().intValueExact();
        boolean mouse = object.has("mouse") && object.get("mouse").isJsonPrimitive()
                && object.get("mouse").getAsJsonPrimitive().isBoolean() && object.get("mouse").getAsBoolean();
        if (!mouse) return new KeyChord(LegacyKeys.keyboard(old), 0);
        // Both the bare button number and the bind form of it (-100 minus the button) were accepted.
        return KeyChord.mouse(LegacyKeys.mouse(old <= -100 ? -100 - old : old), 0);
    }

    private static String string(JsonObject object, String key) {
        var value = object.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                ? value.getAsString() : null;
    }

    public static String encode(List<MacroDefinitions.Macro> macros) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        JsonArray array = new JsonArray();
        int written = 0;
        for (var macro : macros) {
            if (written++ >= MacroDefinitions.MAX_MACROS) break;
            JsonObject entry = new JsonObject();
            entry.addProperty("key", (macro.mouse() ? KeyChord.mouse(macro.key(), 0) : new KeyChord(macro.key(), 0)).storage());
            entry.addProperty("kind", macro.kind().name().toLowerCase(java.util.Locale.ROOT));
            entry.addProperty("action", macro.action());
            array.add(entry);
        }
        root.add("macros", array);
        return GSON.toJson(root);
    }
}
