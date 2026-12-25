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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The drawn half of the skin against the game it is for.
 *
 * <p>A picture under a name the game does not know is never shown and nobody would notice, and one of
 * another shape than the game's is stretched. Both happen when Minecraft is updated.
 */
class SkinFilesTest {
    private static final List<Path> DRAWN = folders().stream().map(skin -> Path.of("src/main/resources/skins", skin, "assets/minecraft")).toList();
    private static final Path OURS = Path.of("src/main/resources/assets/agalarhack");

    @Test void everyPictureReplacesOneOfTheGameAndHasItsShape() throws IOException {
        for (Path skin : DRAWN) everyPictureOf(skin);
    }

    private static void everyPictureOf(Path skin) throws IOException {
        List<Path> pictures = pictures(skin);
        assertTrue(pictures.size() > 100, "only " + pictures.size() + " pictures in " + skin);
        for (Path picture : pictures) {
            String name = skin.relativize(picture).toString().replace('\\', '/');
            BufferedImage ours = ImageIO.read(picture.toFile());
            try (var stream = SkinFilesTest.class.getResourceAsStream("/assets/minecraft/" + name)) {
                assertNotNull(stream, name + " is no picture of the game");
                BufferedImage game = ImageIO.read(stream);
                assertEquals(game.getWidth() / (double) game.getHeight(), ours.getWidth() / (double) ours.getHeight(), 0.001, name + " has another shape");
            }
        }
    }

    /** A border as wide as the picture leaves nothing between the two, and the game refuses it. */
    @Test void whatStretchesHasSomethingToStretch() throws IOException {
        int found = 0;
        for (Path root : Stream.concat(DRAWN.stream(), Stream.of(OURS)).toList()) {
            for (Path picture : pictures(root)) {
                Path about = picture.resolveSibling(picture.getFileName() + ".mcmeta");
                if (!Files.exists(about)) continue;
                JsonObject meta = JsonParser.parseString(Files.readString(about)).getAsJsonObject();
                if (!meta.has("gui")) continue;
                JsonObject scaling = meta.getAsJsonObject("gui").getAsJsonObject("scaling");
                var border = scaling.get("border");
                int across = border.isJsonPrimitive() ? border.getAsInt() * 2 : border.getAsJsonObject().get("left").getAsInt() + border.getAsJsonObject().get("right").getAsInt();
                int down = border.isJsonPrimitive() ? border.getAsInt() * 2 : border.getAsJsonObject().get("top").getAsInt() + border.getAsJsonObject().get("bottom").getAsInt();
                assertTrue(across < scaling.get("width").getAsInt() && down < scaling.get("height").getAsInt(), picture.toString());
                found++;
            }
        }
        assertTrue(found > 40, "only " + found);
    }

    @Test void theFontHasTheLettersOfBothLanguages() throws Exception {
        for (String name : folders()) {
            java.awt.Font font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, OURS.resolve("font/" + name + ".ttf").toFile());
            assertEquals(-1, font.canDisplayUpTo("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789ğüşıöçĞÜŞİÖÇ.,:;!?()[]+-*/%"), name);
            assertTrue(Files.readString(OURS.resolve("font/" + name + "-ofl.txt")).contains("SIL Open Font License"));
        }
    }

    /** The game leaves a file with a capital letter in its name out, and logs an error about it at every start. */
    @Test void everyFileHasANameTheGameAccepts() throws IOException {
        Path resources = Path.of("src/main/resources");
        try (Stream<Path> files = Files.walk(resources)) {
            List<String> refused = files.filter(Files::isRegularFile).map(file -> resources.relativize(file).toString().replace('\\', '/'))
                    .filter(name -> name.contains("assets/") && !name.matches("[a-z0-9/._-]+")).toList();
            assertEquals(List.of(), refused);
        }
    }

    /** The folder of every style there is, so that a new one is checked without being named here. */
    private static List<String> folders() {
        return Stream.of(ThemeService.Style.values()).map(Skin::of).filter(java.util.Objects::nonNull).map(Skin::folder).toList();
    }

    private static List<Path> pictures(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) { return files.filter(file -> file.toString().endsWith(".png")).toList(); }
    }
}
