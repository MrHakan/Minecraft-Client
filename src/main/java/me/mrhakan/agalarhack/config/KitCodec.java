package me.mrhakan.agalarhack.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import me.mrhakan.agalarhack.services.ItemIdList;

/** Reads and writes the kit file: named lists of items and how many of each. A damaged file is refused whole, a bad entry in a good one is skipped. */
public final class KitCodec {
    public static final int MAX_BYTES = 65_536, SCHEMA_VERSION = 1, MAX_KITS = 64, MAX_ITEMS = 41, MOST = 41 * 99;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private KitCodec() { }

    /** A name that can be typed as one word, or null. */
    public static String name(String raw) {
        if (raw == null) return null;
        String name = raw.trim().toLowerCase(java.util.Locale.ROOT);
        return name.matches("[a-z0-9_-]{1,32}") ? name : null;
    }

    public static Map<String, Map<String, Integer>> decode(String raw) {
        if (raw == null) throw new IllegalArgumentException("Missing kit data");
        if (raw.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new IllegalArgumentException("Kits exceed " + MAX_BYTES + " bytes");
        var root = JsonParser.parseString(raw);
        if (!root.isJsonObject()) throw new IllegalArgumentException("Kit file must be an object");
        SchemaVersions.require(root.getAsJsonObject(), SCHEMA_VERSION, "kit");
        var kits = root.getAsJsonObject().get("kits");
        if (kits == null || !kits.isJsonObject()) throw new IllegalArgumentException("Kit file has no kits");
        Map<String, Map<String, Integer>> result = new LinkedHashMap<>();
        for (var kit : kits.getAsJsonObject().entrySet()) {
            String name = name(kit.getKey());
            if (name == null || !kit.getValue().isJsonObject() || result.size() >= MAX_KITS) continue;
            Map<String, Integer> items = new LinkedHashMap<>();
            for (var entry : kit.getValue().getAsJsonObject().entrySet()) {
                String id = ItemIdList.canonical(entry.getKey());
                var count = entry.getValue();
                if (id == null || items.size() >= MAX_ITEMS || !count.isJsonPrimitive() || !count.getAsJsonPrimitive().isNumber()) continue;
                int many = (int) Math.clamp(count.getAsDouble(), 0, MOST);
                if (many > 0) items.put(id, many);
            }
            if (!items.isEmpty()) result.put(name, items);
        }
        return result;
    }

    public static String encode(Map<String, Map<String, Integer>> kits) {
        JsonObject root = new JsonObject(), all = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        kits.forEach((name, items) -> {
            JsonObject kit = new JsonObject();
            items.forEach(kit::addProperty);
            all.add(name, kit);
        });
        root.add("kits", all);
        return GSON.toJson(root);
    }
}
