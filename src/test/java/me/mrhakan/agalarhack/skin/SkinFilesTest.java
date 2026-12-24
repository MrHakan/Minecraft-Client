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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The drawn half of the skin against the game it is for.
 *
 * <p>A picture under a name the game does not know is never shown and nobody would notice, and one of
 * another shape than the game's is stretched. Both happen when Minecraft is updated.
 */
class SkinFilesTest {
    private static final Path DRAWN = Path.of("src/main/resources/skins/redacted/assets/minecraft");
    private static final Path OURS = Path.of("src/main/resources/assets/agalarhack");

    @Test void everyPictureReplacesOneOfTheGameAndHasItsShape() throws IOException {
        List<Path> pictures = pictures(DRAWN);
        assertTrue(pictures.size() > 100, "only " + pictures.size() + " pictures");
        for (Path picture : pictures) {
            String name = DRAWN.relativize(picture).toString().replace('\\', '/');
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
        for (Path root : List.of(DRAWN, OURS)) {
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
        assertTrue(found > 20, "only " + found);
    }

    @Test void theFontHasTheLettersOfBothLanguages() throws Exception {
        java.awt.Font font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, OURS.resolve("font/redacted.ttf").toFile());
        assertEquals(-1, font.canDisplayUpTo("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789ğüşıöçĞÜŞİÖÇ.,:;!?()[]+-*/%"));
        assertTrue(Files.readString(OURS.resolve("font/redacted-OFL.txt")).contains("SIL Open Font License"));
    }

    private static List<Path> pictures(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) { return files.filter(file -> file.toString().endsWith(".png")).toList(); }
    }
}
