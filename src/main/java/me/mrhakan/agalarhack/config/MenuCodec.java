package me.mrhakan.agalarhack.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Which module menu the player chose, and where they put its panels.
 *
 * <p>Kept apart from the theme on purpose: a theme is something people hand to each other, and taking
 * somebody's colours should not rearrange your menu.
 */
public final class MenuCodec {
    public static final int MAX_BYTES = 16384;
    private static final int SCHEMA_VERSION = 1, MAX_PANELS = 32, LIMIT = 16384;

    private MenuCodec() { }

    /** The ways to browse modules. The names are stored, so they do not change. */
    public enum Layout {
        /** Everything in one window, the settings of a module beside the list. */
        WINDOW,
        /** A column for each category, dragged where one likes; settings unfold in place. */
        PANELS;

        /**
         * Up to 2.7 there was a third, Split, with the list on the left and the settings on the right. The window does that
         * now, so whoever chose Split gets the window.
         *
         * @return null when there is no layout by that name
         */
        public static Layout parse(String name) {
            if (name != null && name.trim().equalsIgnoreCase("split")) return WINDOW;
            // What the menu calls them. The file keeps the older word.
            if (name != null && name.trim().equalsIgnoreCase("columns")) return PANELS;
            for (Layout layout : values()) if (layout.name().equalsIgnoreCase(name == null ? "" : name.trim())) return layout;
            return null;
        }
    }

    /** @param open whether the panel shows its modules or only its title */
    public record Panel(int x, int y, boolean open) { }

    public record Menu(Layout layout, Map<String, Panel> panels) {
        public Menu { panels = Map.copyOf(panels); }
    }

    public static Menu defaults() { return new Menu(Layout.WINDOW, Map.of()); }

    /** A damaged file is refused so it is preserved; one bad panel only loses its place. */
    public static Menu decode(String raw) {
        var root = JsonParser.parseString(raw == null ? "" : raw);
        if (!root.isJsonObject()) throw new IllegalArgumentException("Menu file must be an object");
        JsonObject object = root.getAsJsonObject();
        SchemaVersions.require(object, SCHEMA_VERSION, "menu");
        Layout layout = object.has("layout") && object.get("layout").isJsonPrimitive()
                ? Layout.parse(object.get("layout").getAsString()) : null;
        Map<String, Panel> panels = new LinkedHashMap<>();
        if (object.has("panels") && object.get("panels").isJsonObject()) {
            for (var entry : object.getAsJsonObject("panels").entrySet()) {
                if (panels.size() >= MAX_PANELS) break;
                try {
                    JsonObject panel = entry.getValue().getAsJsonObject();
                    panels.put(entry.getKey(), new Panel(coordinate(panel, "x"), coordinate(panel, "y"),
                            !panel.has("open") || panel.get("open").getAsBoolean()));
                } catch (RuntimeException malformed) {
                    // The panel goes back to its default place.
                }
            }
        }
        return new Menu(layout == null ? Layout.WINDOW : layout, panels);
    }

    private static int coordinate(JsonObject panel, String name) {
        int value = panel.get(name).getAsJsonPrimitive().getAsBigDecimal().intValueExact();
        if (Math.abs(value) > LIMIT) throw new IllegalArgumentException("Panel is nowhere near the screen");
        return value;
    }

    public static String encode(Menu menu) {
        JsonObject root = new JsonObject(), panels = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        root.addProperty("layout", menu.layout().name().toLowerCase(Locale.ROOT));
        new java.util.TreeMap<>(menu.panels()).forEach((name, panel) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("x", panel.x());
            entry.addProperty("y", panel.y());
            entry.addProperty("open", panel.open());
            panels.add(name, entry);
        });
        root.add("panels", panels);
        return new GsonBuilder().setPrettyPrinting().create().toJson(root);
    }
}
