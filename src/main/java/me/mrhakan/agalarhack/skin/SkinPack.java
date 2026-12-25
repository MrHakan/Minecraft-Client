package me.mrhakan.agalarhack.skin;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import me.mrhakan.agalarhack.AgalarHackClient;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;

/**
 * The resource pack that dresses Minecraft's own interface.
 *
 * <p>Half of it is drawn: files that lie in this mod. The other half is worked out from the player's
 * own copy of the game when it is asked for, because a container's picture carries its layout, and a
 * changed one is still somebody else's picture and not for us to hand out.
 */
final class SkinPack implements PackResources {
    private static final String NAMESPACE = "minecraft", GUI = "textures/gui/", META = ".mcmeta";
    /** What is recoloured rather than drawn, unless a file of ours has the same name. */
    private static final List<String> RECOLOURED = List.of("textures/gui/container/", "textures/gui/recipe_book.png", "textures/gui/advancements/window.png",
            "textures/gui/sprites/container/", "textures/gui/sprites/recipe_book/", "textures/gui/sprites/advancements/", "textures/gui/sprites/friends/",
            "textures/gui/sprites/social_interactions/", "textures/gui/sprites/gamemode_switcher/", "textures/gui/sprites/widget/locked_button",
            "textures/gui/sprites/widget/unlocked_button", "textures/gui/sprites/statistics/");
    private static final int SCALE = 4;

    private final PackLocationInfo location;
    private final Path root;
    private final PackResources game;
    private final Recolour paint;
    /** Everything in here by its name in the pack, sorted, so one folder is a stretch of the map. */
    private final TreeMap<String, IoSupplier<InputStream>> contents = new TreeMap<>();

    /** @param root the folder that holds {@code minecraft/}, @param game the game's own pictures, @param paint what becomes of them */
    SkinPack(PackLocationInfo location, Path root, PackResources game, Recolour paint) {
        this.location = location;
        this.root = root.resolve(NAMESPACE);
        this.game = game;
        this.paint = paint;
        game.listResources(PackType.CLIENT_RESOURCES, NAMESPACE, "textures/gui", (id, source) -> {
            String path = id.getPath(), picture = path.endsWith(META) ? path.substring(0, path.length() - META.length()) : path;
            if (RECOLOURED.stream().noneMatch(picture::startsWith)) return;
            contents.put(path, path.endsWith(".png") ? () -> recoloured(path, source) : source);
        });
        addDrawn();
    }

    private void addDrawn() {
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(Files::isRegularFile).forEach(file -> {
                String path = root.relativize(file).toString().replace('\\', '/');
                contents.put(path, IoSupplier.create(file));
                // How the game's picture stretches says nothing about ours.
                if (path.endsWith(".png") && !Files.exists(file.resolveSibling(file.getFileName() + META))) contents.remove(path + META);
            });
        } catch (IOException failure) {
            AgalarHackClient.LOGGER.error("The drawn half of the skin could not be read", failure);
        }
    }

    /** The game's picture as it is, if anything goes wrong: a grey chest is better than no chest. */
    private InputStream recoloured(String path, IoSupplier<InputStream> source) throws IOException {
        try (InputStream in = source.get(); NativeImage image = NativeImage.read(in)) {
            int width = image.getWidth(), height = image.getHeight();
            int[] pixels = image.getPixels();
            if (path.startsWith(GUI + "sprites/")) {
                boolean icon = path.startsWith(GUI + "sprites/container/slot/");
                for (int i = 0; i < pixels.length; i++) pixels[i] = icon ? paint.faint(pixels[i]) : paint.tone(pixels[i]);
                return new ByteArrayInputStream(Png.encode(pixels, width, height));
            }
            return new ByteArrayInputStream(Png.encode(paint.drawn(pixels, width, height, SCALE), width * SCALE, height * SCALE));
        } catch (RuntimeException failure) {
            AgalarHackClient.LOGGER.warn("Left {} as it was", path, failure);
            return source.get();
        }
    }

    @Override public PackLocationInfo location() { return location; }
    @Override public @Nullable IoSupplier<InputStream> getRootResource(String... path) { return null; }
    @Override public <T> @Nullable T getMetadataSection(MetadataSectionType<T> type) { return null; }
    @Override public void close() { }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier id) {
        return type == PackType.CLIENT_RESOURCES && id.getNamespace().equals(NAMESPACE) ? contents.get(id.getPath()) : null;
    }

    @Override
    public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES || !namespace.equals(NAMESPACE)) return;
        String folder = directory + "/";
        for (Map.Entry<String, IoSupplier<InputStream>> entry : contents.tailMap(folder).entrySet()) {
            if (!entry.getKey().startsWith(folder)) break;
            output.accept(Identifier.withDefaultNamespace(entry.getKey()), entry.getValue());
        }
    }

    @Override public Set<String> getNamespaces(PackType type) { return type == PackType.CLIENT_RESOURCES ? Set.of(NAMESPACE) : Set.of(); }
}
