package me.mrhakan.agalarhack.skin;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.services.ThemeService.Style;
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
 * Whether Minecraft's own interface wears the theme's style.
 *
 * <p>While it does, the game finds one more resource pack, on top and not to be moved; while it does
 * not, that pack is not there at all, so nothing of it ends up in the player's list of packs.
 */
public final class GameSkin {
    public static final String ID = "agalarhack/redacted";
    private static volatile boolean worn;
    private static boolean loaded;

    private GameSkin() { }

    public static boolean worn() { return worn; }

    public static boolean wanted(Theme theme) { return theme.style == Style.REDACTED && theme.dressGame && !theme.highContrast; }

    /** Puts the skin on or takes it off, which has the game load its pictures again. */
    public static void follow(Theme theme) {
        if (worn == wanted(theme)) return;
        worn = !worn;
        // Before the game has looked for packs once, it is about to.
        if (loaded) Minecraft.getInstance().reloadResourcePacks();
    }

    /** Called whenever the game looks for its packs. @param game the game's own pictures */
    public static void supply(Consumer<Pack> packs, PackResources game) {
        loaded = true;
        if (!worn) return;
        Optional<Path> root = FabricLoader.getInstance().getModContainer("agalarhack").flatMap(mod -> mod.findPath("skins/redacted/assets"));
        if (root.isEmpty()) {
            AgalarHackClient.LOGGER.error("This build of the client has no skin in it");
            return;
        }
        PackLocationInfo location = new PackLocationInfo(ID, Component.literal("REDACTED"), PackSource.BUILT_IN, Optional.empty());
        SkinPack pack = new SkinPack(location, root.get(), game);
        packs.accept(new Pack(location, new Pack.ResourcesSupplier() {
            @Override public PackMetadataResources openMetadata(PackLocationInfo ignored) { return pack; }
            @Override public Stream<PackResources> openResources(PackLocationInfo ignored, Pack.Metadata metadata) { return Stream.of(pack); }
        }, new Pack.Metadata(Component.literal("Agalar Hack's theme, for the game itself"), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of()),
                new PackSelectionConfig(true, Pack.Position.TOP, true)));
    }
}
