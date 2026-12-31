package me.mrhakan.agalarhack.config;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BoundedJsonFileTest {
    @TempDir Path directory;
    private BoundedJsonFile<String> file(Path path) {
        return new BoundedJsonFile<>(path, 128, raw -> {
            var object = JsonParser.parseString(raw).getAsJsonObject();
            if (object.get("version").getAsInt() != 1) throw new IllegalArgumentException("Future schema");
            return raw;
        }, value -> value);
    }
    @Test void invalidFutureAndOversizedFilesCannotBeOverwritten() throws Exception {
        Path path = directory.resolve("config.json");
        for (String content : new String[]{"{broken", "{\"version\":2}", "x".repeat(129), "null"}) {
            Files.writeString(path, content);
            var file = file(path);
            assertThrows(IOException.class, file::load);
            assertThrows(IOException.class, () -> file.save("{\"version\":1}"));
            assertEquals(content, Files.readString(path));
        }
    }
    @Test void freshFileRoundTripsAndFailedWriteRetainsPreviousBytes() throws Exception {
        Path path = directory.resolve("nested/config.json");
        var file = file(path);
        assertTrue(file.load().isEmpty());
        String saved = "{\"version\":1}";
        file.save(saved);
        assertEquals(saved, file.load().orElseThrow());
        assertThrows(IOException.class, () -> file.save("x".repeat(129)));
        assertEquals(saved, Files.readString(path));
        try (var entries = Files.list(path.getParent())) { assertEquals(1, entries.count()); }
    }

    @Test void whatAnotherGameHasWrittenIsKeptBesideIt() throws Exception {
        Path path = directory.resolve("config.json"), other = directory.resolve("config.json.other");
        var file = file(path);
        file.load();
        file.save("{\"version\":1,\"from\":\"this\"}");
        assertFalse(file.stale());
        file.save("{\"version\":1,\"from\":\"this again\"}");
        assertFalse(Files.exists(other), "nobody else has written it");

        Files.writeString(path, "{\"version\":1,\"from\":\"that\"}");
        assertTrue(file.stale());
        file.save("{\"version\":1,\"from\":\"this\"}");
        assertEquals("{\"version\":1,\"from\":\"that\"}", Files.readString(other));
        assertEquals("{\"version\":1,\"from\":\"this\"}", Files.readString(path));
    }

    @Test void nonsenseIsPutAsideAndSavingGoesOn() throws Exception {
        Path path = directory.resolve("config.json");
        for (byte[] content : new byte[][] { "{broken".getBytes(), "".getBytes(), { (byte) 0xff, (byte) 0xfe, 0 } }) {
            Files.write(path, content);
            var file = file(path);
            assertTrue(file.loadOrPutAside().isEmpty());
            file.save("{\"version\":1}");
            assertEquals("{\"version\":1}", Files.readString(path));
            try (var entries = Files.list(directory)) {
                Path kept = entries.filter(entry -> entry.getFileName().toString().startsWith("config.json.broken-")).findFirst().orElseThrow();
                assertArrayEquals(content, Files.readAllBytes(kept));
                Files.delete(kept);
            }
        }
    }

    @Test void aFileThatIsOnlyTooLargeIsLeftWhereItIs() throws Exception {
        Path path = directory.resolve("config.json");
        Files.writeString(path, "x".repeat(129));
        var file = file(path);
        assertThrows(IOException.class, file::loadOrPutAside);
        assertThrows(IOException.class, () -> file.save("{\"version\":1}"));
        assertEquals(129, Files.size(path));
    }
}
