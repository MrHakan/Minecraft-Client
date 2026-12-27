package me.mrhakan.agalarhack.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * What a skin does to the sounds of the game. Some it brings itself. Of the others, those that fit are played a little lower
 * or quieter: that is a line in a list and not a changed recording, so nothing of the game's has to be handed out.
 */
final class SoundMood {
    private record Change(float pitch, float volume) { }

    private final Map<Pattern, Change> changes = new LinkedHashMap<>();

    /** @param events a pattern for some of an event's name; the first that fits counts */
    SoundMood change(String events, float pitch, float volume) { changes.put(Pattern.compile(events), new Change(pitch, volume)); return this; }

    /** @param game the game's own list of sounds, @param own the skin's: what it plays for an event. @return the list for the skin's pack */
    JsonObject over(JsonObject game, JsonObject own) {
        JsonObject made = new JsonObject();
        for (Map.Entry<String, JsonElement> event : game.entrySet()) {
            JsonObject was = event.getValue().getAsJsonObject();
            JsonArray sounds = own.has(event.getKey()) ? own.getAsJsonArray(event.getKey()) : changed(event.getKey(), was);
            if (sounds == null) continue;
            JsonObject now = new JsonObject();
            now.addProperty("replace", true);
            // Whoever reads what there is to hear goes on reading it.
            if (was.has("subtitle")) now.add("subtitle", was.get("subtitle"));
            now.add("sounds", sounds);
            made.add(event.getKey(), now);
        }
        return made;
    }

    private JsonArray changed(String event, JsonObject was) {
        for (Map.Entry<Pattern, Change> entry : changes.entrySet()) {
            if (!entry.getKey().matcher(event).find()) continue;
            if (!was.has("sounds")) return null;
            JsonArray sounds = new JsonArray();
            for (JsonElement sound : was.getAsJsonArray("sounds")) {
                JsonObject now = sound.isJsonObject() ? sound.getAsJsonObject().deepCopy() : new JsonObject();
                if (!sound.isJsonObject()) now.add("name", sound);
                now.addProperty("pitch", entry.getValue().pitch * (now.has("pitch") ? now.get("pitch").getAsFloat() : 1));
                now.addProperty("volume", entry.getValue().volume * (now.has("volume") ? now.get("volume").getAsFloat() : 1));
                sounds.add(now);
            }
            return sounds;
        }
        return null;
    }

    static JsonObject read(java.io.InputStream in) throws java.io.IOException {
        try (var reader = new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)) { return JsonParser.parseReader(reader).getAsJsonObject(); }
    }
}
