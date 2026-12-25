package me.mrhakan.agalarhack.skin;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.services.ThemeService.Theme;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;

/**
 * Which skin Minecraft's own interface wears, if any.
 *
 * <p>While it wears one, the game finds one more resource pack, on top and not to be moved; while it
 * does not, that pack is not there at all, so nothing of it ends up in the player's list of packs.
 */
public final class GameSkin {
    private static volatile Skin skin;
    private static boolean loaded;

    private GameSkin() { }

    public static boolean worn() { return skin != null; }

    static Skin skin() { return skin; }

    /** What the pack of the skin that is worn is called, or an empty text. */
    public static String pack() { return skin == null ? "" : id(skin); }

    private static String id(Skin skin) { return "agalarhack/" + skin.folder(); }

    /** The skin a theme asks for, or null for the game as it is. */
    private static Skin wanted(Theme theme) { return theme.dressGame && !theme.highContrast ? Skin.of(theme.style) : null; }

    /** Puts a skin on or takes it off, which has the game load its pictures again. */
    public static void follow(Theme theme) {
        Skin wanted = wanted(theme);
        if (skin == wanted) return;
        skin = wanted;
        // Before the game has looked for packs once, it is about to.
        if (loaded) Minecraft.getInstance().reloadResourcePacks();
    }

    /** Called whenever the game looks for its packs. @param game the game's own pictures */
    public static void supply(Consumer<Pack> packs, PackResources game) {
        loaded = true;
        Skin worn = skin;
        if (worn == null) return;
        Optional<Path> root = FabricLoader.getInstance().getModContainer("agalarhack").flatMap(mod -> mod.findPath("skins/" + worn.folder() + "/assets"));
        if (root.isEmpty()) {
            AgalarHackClient.LOGGER.error("This build of the client has no {} skin in it", worn.folder());
            return;
        }
        PackLocationInfo location = new PackLocationInfo(id(worn), Component.literal(worn.title()), PackSource.BUILT_IN, Optional.empty());
        SkinPack pack = new SkinPack(location, root.get(), game, worn.paint());
        packs.accept(new Pack(location, new Pack.ResourcesSupplier() {
            @Override public PackMetadataResources openMetadata(PackLocationInfo ignored) { return pack; }
            @Override public Stream<PackResources> openResources(PackLocationInfo ignored, Pack.Metadata metadata) { return Stream.of(pack); }
        }, new Pack.Metadata(Component.literal("Agalar Hack's theme, for the game itself"), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of()),
                new PackSelectionConfig(true, Pack.Position.TOP, true)));
    }
}
