package me.mrhakan.agalarhack.skin;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.skin.Relief.Cut;
import me.mrhakan.agalarhack.skin.Relief.Grain;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The pictures, colours and sounds of the world as a skin makes them, without a game. */
class WorldPaintTest {
    private static final Path RESOURCES = Path.of("src/main/resources");

    private static List<Skin> skins() { return Stream.of(ThemeService.Style.values()).map(Skin::of).filter(java.util.Objects::nonNull).toList(); }

    private static int[] noisy(int size, int seed, boolean holes) {
        int[] pixels = new int[size * size];
        for (int i = 0; i < pixels.length; i++) {
            int mixed = Relief.hash(i, seed, 3), grey = 60 + mixed % 140;
            pixels[i] = holes && mixed % 5 == 0 ? 0 : 0xFF000000 | grey << 16 | grey << 8 | grey;
        }
        return pixels;
    }

    /** A block goes on where the next one begins: the step over the edge may be no larger than the steps inside. */
    @Test void whatTilesStillTiles() {
        for (Grain grain : Grain.values()) {
            if (grain == Grain.LEAF) continue;
            int[] made = Relief.redraw(noisy(16, 5, false), 16, 16, new Cut(grain, 4, 0.9f, 0.9f, true), 77);
            double inside = 0, across = 0;
            for (int y = 0; y < 64; y++) { across += apart(made[y * 64 + 63], made[y * 64]); for (int x = 0; x < 63; x++) inside += apart(made[y * 64 + x], made[y * 64 + x + 1]) / 63.0; }
            assertTrue(across < inside * 1.8 + 64, grain + ": " + across / 64 + " over the edge, " + inside / 64 + " inside");
        }
    }

    private static int apart(int one, int other) { return Math.abs((one >> 8 & 255) - (other >> 8 & 255)); }

    @Test void nothingIsLeftHalfThere() {
        // What is see-through is that altogether, and what is not is not: anything in between would flicker.
        for (Grain grain : Grain.values()) for (boolean tiles : new boolean[] { true, false })
            for (int pixel : Relief.redraw(noisy(16, 9, true), 16, 16, new Cut(grain, 4, 0.7f, 0.7f, tiles), 5)) assertTrue(pixel >>> 24 == 0 || pixel >>> 24 == 255, grain + ": " + Integer.toHexString(pixel));
    }

    @Test void theSamePictureComesOutTheSameEveryTime() {
        Cut cut = new Cut(Grain.STONE, 4, 0.9f, 0.8f, true);
        assertArrayEquals(Relief.redraw(noisy(16, 2, false), 16, 16, cut, 4), Relief.redraw(noisy(16, 2, false), 16, 16, cut, 4));
    }

    @Test void whatMovesKeepsItsFrames() {
        for (Skin skin : skins()) {
            if (skin.world() == null) continue;
            WorldPaint.Painted made = skin.world().paint("block/seagrass", noisy(16 * 4, 1, true), 16, 256);
            assertEquals(made.width() * 16, made.height(), skin.title());
        }
    }

    /** Greys take the colour of the skin, and what is in the stone stays what it was: nobody may mistake one ore for another. */
    @Test void oresCanStillBeToldApart() throws IOException {
        for (Skin skin : skins()) {
            if (skin.world() == null) continue;
            float[] hues = new float[4];
            String[] ores = { "gold_ore", "diamond_ore", "redstone_ore", "emerald_ore" };
            for (int i = 0; i < ores.length; i++) hues[i] = hue(skin.world(), ores[i]);
            for (int i = 0; i < hues.length; i++) for (int j = 0; j < i; j++) {
                float off = Math.abs(hues[i] - hues[j]);
                assertTrue(Math.min(off, 1 - off) > 0.07f, skin.title() + ": " + ores[i] + " " + hues[i] + " and " + ores[j] + " " + hues[j]);
            }
        }
    }

    /** Whatever there is, every world says how it looks. */
    @Test void nothingIsForgotten() {
        for (Skin skin : skins()) if (skin.world() != null) assertEquals(List.of(), skin.world().forgotten(), skin.title());
    }

    /** Rust, light and ink go over what is there. They may neither fill a hole nor make one, and a wall of one block has to go on without a break. */
    @Test void whatIsPutOnLastKeepsTheShape() {
        for (Skin skin : skins()) {
            if (skin.world() == null) continue;
            for (String name : List.of("block/iron_door_top", "item/iron_sword", "entity/zombie/zombie", "block/oak_leaves")) {
                int[] from = noisy(16, 4, true);
                WorldPaint.Painted made = skin.world().paint(name, from, 16, 16);
                for (int pixel : made.pixels()) assertTrue(pixel >>> 24 == 0 || pixel >>> 24 == 255, skin.title() + " " + name);
                long before = java.util.Arrays.stream(from).filter(pixel -> pixel >>> 24 == 0).count(), after = java.util.Arrays.stream(made.pixels()).filter(pixel -> pixel >>> 24 == 0).count();
                assertEquals(before / 256.0, after / (double) made.pixels().length, 0.08, skin.title() + " " + name);
            }
        }
    }

    /** The hue of the most colourful points of a picture once it is painted. */
    private static float hue(WorldPaint paint, String block) throws IOException {
        BufferedImage picture = ImageIO.read(WorldPaintTest.class.getResourceAsStream("/assets/minecraft/textures/block/" + block + ".png"));
        int size = picture.getWidth();
        WorldPaint.Painted made = paint.paint("block/" + block, picture.getRGB(0, 0, size, size, null, 0, size), size, size);
        double east = 0, north = 0;
        for (int pixel : made.pixels()) {
            float[] hsb = java.awt.Color.RGBtoHSB(pixel >> 16 & 255, pixel >> 8 & 255, pixel & 255, null);
            if (hsb[1] < 0.55f || hsb[2] < 0.3f) continue;
            east += Math.cos(hsb[0] * 2 * Math.PI); north += Math.sin(hsb[0] * 2 * Math.PI);
        }
        return (float) ((Math.atan2(north, east) / (2 * Math.PI) + 1) % 1);
    }

    /** Every picture of the game goes through, and none of it fails or comes out in another shape. */
    @Test void everyPictureOfTheGameCanBePainted() throws Exception {
        for (Skin skin : skins()) {
            if (skin.world() == null) continue;
            int painted = 0;
            try (var jar = java.nio.file.FileSystems.newFileSystem(Path.of(net.minecraft.client.Minecraft.class.getProtectionDomain().getCodeSource().getLocation().toURI())); Stream<Path> files = Files.walk(jar.getPath("/assets/minecraft/textures"))) {
                for (Path file : files.filter(path -> path.toString().endsWith(".png")).toList()) {
                    String name = jar.getPath("/assets/minecraft/textures").relativize(file).toString().replaceAll("\\.png$", "");
                    if (!skin.world().paints(name)) continue;
                    BufferedImage picture;
                    try (var in = Files.newInputStream(file)) { picture = ImageIO.read(in); }
                    int width = picture.getWidth(), height = picture.getHeight();
                    WorldPaint.Painted made = skin.world().paint(name, picture.getRGB(0, 0, width, height, null, 0, width), width, height);
                    assertEquals(width * made.height(), height * made.width(), name);
                    assertEquals(made.width() * made.height(), made.pixels().length, name);
                    painted++;
                }
            }
            assertTrue(painted > 2500, skin.title() + " paints only " + painted);
            // The colours of these are looked up by their exact numbers, or tell the player something.
            for (String left : List.of("trims/entity/humanoid/coast", "palettes/trim/gold", "gui/sprites/hud/heart/full", "font/ascii", "mob_effect/speed", "map/map_background", "environment/rain"))
                assertFalse(skin.world().paints(left), skin.title() + " paints " + left);
        }
    }

    // ---------------------------------------------------------------- sounds

    @Test void everySoundOfASkinIsThere() throws IOException {
        for (Skin skin : skins()) {
            if (skin.sounds() == null) continue;
            JsonObject own;
            try (var in = Files.newInputStream(RESOURCES.resolve("skins/" + skin.folder() + "/sounds.json"))) { own = SoundMood.read(in); }
            assertTrue(own.size() > 20);
            var used = new java.util.TreeSet<String>();
            for (String event : own.keySet()) for (var sound : own.getAsJsonArray(event)) {
                String name = sound.isJsonObject() ? sound.getAsJsonObject().get("name").getAsString() : sound.getAsString();
                assertTrue(name.startsWith("agalarhack:" + skin.folder() + "/"), name);
                assertTrue(Files.exists(RESOURCES.resolve("assets/agalarhack/sounds/" + name.substring("agalarhack:".length()) + ".ogg")), event + " has no " + name);
                used.add(name.substring(name.indexOf('/') + 1));
            }
            try (Stream<Path> files = Files.list(RESOURCES.resolve("assets/agalarhack/sounds/" + skin.folder()))) {
                assertEquals(List.of(), files.map(file -> file.getFileName().toString().replace(".ogg", "")).filter(name -> !used.contains(name)).toList(), "nobody hears these");
            }
        }
    }

    @Test void soundsAreReplacedOrTurnedDownAndTheRestIsLeftAlone() {
        JsonObject game = JsonParser.parseString("""
                {"ui.click": {"sounds": ["a"]}, "entity.zombie.ambient": {"subtitle": "groans", "sounds": ["b", {"name": "c", "pitch": 0.5, "stream": true}]}, "block.lever": {"sounds": ["d"]}}""").getAsJsonObject();
        JsonObject own = JsonParser.parseString("{\"ui.click\": [\"agalarhack:x\"]}").getAsJsonObject();
        JsonObject made = new SoundMood().change("^entity\\.zombie", 0.8f, 0.5f).over(game, own);
        assertEquals("{\"replace\":true,\"sounds\":[\"agalarhack:x\"]}", made.get("ui.click").toString());
        assertEquals("groans", made.getAsJsonObject("entity.zombie.ambient").get("subtitle").getAsString());
        JsonObject second = made.getAsJsonObject("entity.zombie.ambient").getAsJsonArray("sounds").get(1).getAsJsonObject();
        assertEquals(0.4f, second.get("pitch").getAsFloat(), 1e-6);
        assertEquals(0.5f, second.get("volume").getAsFloat(), 1e-6);
        assertTrue(second.get("stream").getAsBoolean());
        assertFalse(made.has("block.lever"));
    }

    // ---------------------------------------------------------------- light

    /** An effect that names a shader or a picture that is not there is dropped by the game, with a line in the log and nothing to see. */
    @Test void everythingTheLightIsMadeOfIsThere() throws IOException {
        for (Skin skin : skins()) {
            if (!skin.lights()) continue;
            JsonObject effect = JsonParser.parseString(Files.readString(RESOURCES.resolve("skins/" + skin.folder() + "/assets/minecraft/post_effect/end_of_frame.json"))).getAsJsonObject();
            var known = new java.util.HashSet<>(effect.getAsJsonObject("targets").keySet());
            known.add("minecraft:main");
            for (var element : effect.getAsJsonArray("passes")) {
                JsonObject pass = element.getAsJsonObject();
                String shader = pass.get("fragment_shader").getAsString().replace("agalarhack:", "");
                String source = Files.readString(RESOURCES.resolve("assets/agalarhack/shaders/" + shader + ".fsh"));
                assertTrue(known.contains(pass.get("output").getAsString()));
                for (var put : pass.getAsJsonArray("inputs")) {
                    JsonObject input = put.getAsJsonObject();
                    assertTrue(source.contains("sampler2D " + input.get("sampler_name").getAsString() + "Sampler;"), shader + " does not use " + input);
                    if (input.has("target")) assertTrue(known.contains(input.get("target").getAsString()), input.toString());
                    else {
                        BufferedImage picture = ImageIO.read(RESOURCES.resolve("assets/agalarhack/textures/effect/" + input.get("location").getAsString().replace("agalarhack:", "") + ".png").toFile());
                        assertEquals(picture.getWidth(), input.get("width").getAsInt());
                    }
                }
                if (pass.getAsJsonObject("uniforms").has("Scene")) {
                    // The names and their order are those of the include, and SceneLight writes them in that order.
                    var names = pass.getAsJsonObject("uniforms").getAsJsonArray("Scene").asList().stream().map(value -> value.getAsJsonObject().get("name").getAsString()).toList();
                    String include = Files.readString(RESOURCES.resolve("assets/agalarhack/shaders/include/scene.glsl"));
                    int from = include.indexOf("uniform Scene");
                    for (String name : names) { int at = include.indexOf(" " + name + ";", from); assertTrue(at > from, name + " is out of order"); from = at; }
                    assertTrue(source.contains("#include <agalarhack:scene.glsl>"), shader);
                }
            }
        }
    }
}
