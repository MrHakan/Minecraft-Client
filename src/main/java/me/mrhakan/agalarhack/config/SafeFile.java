package me.mrhakan.agalarhack.config;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * The one way this client writes a file: beside the old one, forced to disk, and only then into its place.
 *
 * <p>Whatever goes wrong on the way, a full disk or a machine that loses its power, there is a whole file under the name,
 * the old one or the new one. The bytes have to be there before anything is written, so that all that can go wrong is an
 * {@link IOException}: Gson, writing to a file by itself, throws something else for a full disk that nobody expects.
 */
public final class SafeFile {
    private SafeFile() { }

    public static void write(Path path, byte[] bytes) throws IOException {
        Path target = path.toAbsolutePath();
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), target.getFileName() + ".", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                for (ByteBuffer left = ByteBuffer.wrap(bytes); left.hasRemaining(); ) channel.write(left);
                channel.force(true);
            }
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Keeps a file that cannot be read under another name, so that nothing is written over it. Returns where it is now. */
    public static Path putAside(Path path) throws IOException {
        return Files.move(path, path.resolveSibling(path.getFileName() + ".broken-" + System.currentTimeMillis()), StandardCopyOption.REPLACE_EXISTING);
    }

    /** What went wrong, for a player to read. The game's message for it is mostly two paths and an arrow. */
    public static String why(Exception failure) {
        if (!(failure instanceof FileSystemException file)) return failure.getMessage();
        return file.getReason() != null ? file.getReason() : file.getClass().getSimpleName().replace("Exception", "").replaceAll("(?<=[a-z])(?=[A-Z])", " ").toLowerCase(java.util.Locale.ROOT);
    }
}
