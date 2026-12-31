package me.mrhakan.agalarhack.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SafeFileTest {
    @TempDir Path directory;

    private static byte[] bytes(String text) { return text.getBytes(StandardCharsets.UTF_8); }
    private List<String> names() throws IOException { try (var files = Files.list(directory)) { return files.map(file -> file.getFileName().toString()).sorted().toList(); } }

    @Test void theOldFileIsThereUntilTheNewOneIsWhole() throws IOException {
        Path file = directory.resolve("some.json");
        SafeFile.write(file, bytes("old"));
        SafeFile.write(file, bytes("new"));
        assertEquals("new", Files.readString(file));
        assertEquals(List.of("some.json"), names(), "nothing is left lying about");
    }

    @Test void whatCannotBeWrittenIsAnIOExceptionAndLeavesEverythingAsItWas() throws IOException {
        // A folder with something in it cannot be replaced by a file.
        Files.createDirectories(directory.resolve("taken/inside"));
        assertThrows(IOException.class, () -> SafeFile.write(directory.resolve("taken"), bytes("new")));
        assertTrue(Files.isDirectory(directory.resolve("taken/inside")));
        assertEquals(List.of("taken"), names());
    }

    @Test void whatIsPutAsideIsKept() throws IOException {
        Path file = directory.resolve("some.json");
        Files.writeString(file, "{broken");
        Path kept = SafeFile.putAside(file);
        assertFalse(Files.exists(file));
        assertEquals("{broken", Files.readString(kept));
        assertTrue(kept.getFileName().toString().startsWith("some.json.broken-"));
    }

    @Test void saysWhatWentWrongInWords() {
        assertEquals("No space left on device", SafeFile.why(new java.nio.file.FileSystemException("/a/b", null, "No space left on device")));
        assertEquals("access denied", SafeFile.why(new java.nio.file.AccessDeniedException("/a/b")));
        assertEquals("Config exceeds 5 bytes", SafeFile.why(new IOException("Config exceeds 5 bytes")));
    }
}
