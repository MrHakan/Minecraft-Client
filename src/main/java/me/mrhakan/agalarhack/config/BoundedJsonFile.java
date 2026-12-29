package me.mrhakan.agalarhack.config;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/** Reads before allowing writes; failed reads preserve the original until a successful reload. */
public final class BoundedJsonFile<T> {
    private final Path path;
    private final int limit;
    private final Function<String, T> decode;
    private final Function<T, String> encode;
    private boolean writable, toldOfAnother;
    /** The file as it was read or written here last, or null while there is none. */
    private byte[] known;
    private static volatile Consumer<String> notices = message -> { };

    /** Where to say what happened to a file, for the player to know. */
    public static void notices(Consumer<String> sink) { notices = sink; }

    public BoundedJsonFile(Path path, int limit, Function<String, T> decode, Function<T, String> encode) {
        if (limit < 1 || limit > 4 * 1024 * 1024) throw new IllegalArgumentException("Invalid file limit");
        this.path = path.toAbsolutePath();
        this.limit = limit;
        this.decode = decode;
        this.encode = encode;
    }

    public Optional<T> load() throws IOException {
        writable = false;
        known = null;
        if (Files.notExists(path)) {
            writable = true;
            return Optional.empty();
        }
        byte[] bytes;
        try (var input = Files.newInputStream(path)) {
            bytes = input.readNBytes(limit + 1);
        }
        if (bytes.length > limit) throw new IOException("Config exceeds " + limit + " bytes");
        T result;
        try {
            String json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            result = decode.apply(json);
            if (result == null) throw new IllegalArgumentException("Empty config");
        } catch (RuntimeException failure) {
            throw new IOException("Invalid config; original file preserved", failure);
        }
        writable = true;
        known = bytes;
        return Optional.of(result);
    }

    /** For what the player goes on using all the same: a file that makes no sense is kept under another name, and a new one begun. */
    public Optional<T> loadOrPutAside() throws IOException {
        try {
            return load();
        } catch (IOException failure) {
            // Only what was read and understood by nobody. A file that could not be read at all may well be in order.
            if (!(failure.getCause() instanceof RuntimeException || failure instanceof CharacterCodingException)) throw failure;
            Path kept = SafeFile.putAside(path);
            notices.accept(path.getFileName() + " was broken. It is kept as " + kept.getFileName() + ", and this begins anew.");
            writable = true;
            return Optional.empty();
        }
    }

    /** Whether the file is another than was read or written here last, because another game from the same folder has written it, or none has been read yet. */
    public boolean stale() throws IOException { return !writable || !Arrays.equals(Files.notExists(path) ? null : Files.readAllBytes(path), known); }

    public void save(T value) throws IOException {
        if (!writable) throw new IOException("Saving disabled until config can be read successfully");
        byte[] bytes = encode.apply(value).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > limit) throw new IOException("Config exceeds " + limit + " bytes");
        if (Files.exists(path) && stale()) {
            Path other = path.resolveSibling(path.getFileName() + ".other");
            SafeFile.write(other, Files.readAllBytes(path));
            if (!toldOfAnother) notices.accept("Another game has written " + path.getFileName() + " as well. What it wrote is kept as " + other.getFileName() + ".");
            toldOfAnother = true;
        }
        SafeFile.write(path, bytes);
        known = bytes;
    }
}
