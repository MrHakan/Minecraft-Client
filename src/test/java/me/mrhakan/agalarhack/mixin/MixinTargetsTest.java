package me.mrhakan.agalarhack.mixin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Asserts that every method this mod injects into still exists in Minecraft.
 *
 * <p>This is the branch's highest-consequence unverified assumption. {@code agalarhack.mixins.json}
 * sets {@code required: true} with {@code defaultRequire: 1}, so an injection that fails to find its
 * target is not a silent no-op - it stops the client from starting. Nothing in a normal build
 * catches that: the mixin source compiles whether or not the target exists, because the method is
 * named in an annotation string.
 *
 * <p>Classes are loaded with initialization disabled, so no Minecraft bootstrap runs; only the
 * declared methods are inspected. That checks the failure this actually protects against - a method
 * renamed, removed or re-signatured by a Minecraft update - without needing a running game.
 *
 * <p>It does not prove the injection points inside those methods resolve, or that the mod works. It
 * proves the targets exist.
 */
class MixinTargetsTest {
    private record Target(String owner, String method, String... parameters) { }

    /** Kept in step with the @Inject annotations by hand; a mismatch here is the point of the test. */
    private static final List<Target> TARGETS = List.of(
            new Target("net.minecraft.client.multiplayer.ClientPacketListener", "handleBlockUpdate",
                    "net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket"),
            new Target("net.minecraft.client.multiplayer.ClientPacketListener", "handleChunkBlocksUpdate",
                    "net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket"),
            new Target("net.minecraft.client.multiplayer.ClientPacketListener", "handleEntityEvent",
                    "net.minecraft.network.protocol.game.ClientboundEntityEventPacket"),
            new Target("net.minecraft.client.multiplayer.ClientPacketListener", "handleSetTime",
                    "net.minecraft.network.protocol.game.ClientboundSetTimePacket"),
            // Everything that pushes the player, for Velocity.
            new Target("net.minecraft.client.multiplayer.ClientPacketListener", "handleSetEntityMotion",
                    "net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket"),
            new Target("net.minecraft.client.multiplayer.ClientPacketListener", "handleAddEntityMotion",
                    "net.minecraft.network.protocol.game.ClientboundAddEntityMotionPacket"),
            new Target("net.minecraft.client.multiplayer.ClientPacketListener", "handleExplosion",
                    "net.minecraft.network.protocol.game.ClientboundExplodePacket"),
            // What the player may do by themselves, for Flight.
            new Target("net.minecraft.client.multiplayer.ClientPacketListener", "handlePlayerAbilities",
                    "net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket"),
            new Target("net.minecraft.client.Camera", "calculateFov", "float"),
            new Target("net.minecraft.client.renderer.chunk.SectionCompiler", "compile", "net.minecraft.core.SectionPos",
                    "net.minecraft.client.renderer.chunk.RenderSectionRegion", "com.mojang.blaze3d.vertex.VertexSorting",
                    "net.minecraft.client.renderer.SectionBufferBuilderPack"),
            new Target("net.minecraft.world.item.BlockItem", "getPlacementState", "net.minecraft.world.item.context.BlockPlaceContext"),
            new Target("net.minecraft.world.level.block.Block", "shouldRenderFace", "net.minecraft.world.level.block.state.BlockState",
                    "net.minecraft.world.level.block.state.BlockState", "net.minecraft.core.Direction"),
            new Target("net.minecraft.client.renderer.block.BlockModelLighter$Cache", "getLightCoords", "net.minecraft.world.level.block.state.BlockState",
                    "net.minecraft.client.renderer.block.BlockAndTintGetter", "net.minecraft.core.BlockPos"),
            new Target("net.minecraft.client.renderer.block.BlockModelLighter$Cache", "getShadeBrightness", "net.minecraft.world.level.block.state.BlockState",
                    "net.minecraft.client.renderer.block.BlockAndTintGetter", "net.minecraft.core.BlockPos"),
            new Target("net.minecraft.client.Minecraft", "continueAttack", "boolean"),
            // AutoGrind goes on behind other screens and other windows.
            new Target("net.minecraft.client.Minecraft", "pauseIfInactive"),
            new Target("net.minecraft.client.gui.Gui", "setScreen", "net.minecraft.client.gui.screens.Screen"),
            // Freecam has the camera while somebody walks the body.
            new Target("net.minecraft.client.Minecraft", "pick", "float"),
            new Target("net.minecraft.client.player.LocalPlayer", "isControlledCamera"),
            new Target("net.minecraft.client.player.LocalPlayer", "shouldStopRunSprinting"),
            new Target("net.minecraft.world.entity.LivingEntity", "handleOnClimbable", "net.minecraft.world.phys.Vec3"),
            new Target("net.minecraft.client.MouseHandler", "turnPlayer", "double"),
            new Target("net.minecraft.client.renderer.entity.EntityRenderer", "extractNameTags", "net.minecraft.world.entity.Entity",
                    "net.minecraft.client.renderer.entity.state.EntityRenderState", "float", "double", "double"),
            // The REDACTED theme on Minecraft's own interface.
            new Target("net.minecraft.server.packs.repository.BuiltInPackSource", "loadPacks", "java.util.function.Consumer"),
            new Target("net.minecraft.client.gui.components.AbstractWidget", "extractRenderState", "net.minecraft.client.gui.GuiGraphicsExtractor"),
            new Target("net.minecraft.client.gui.components.AbstractWidget", "extractScrollingStringOverContents",
                    "net.minecraft.client.gui.ActiveTextCollector", "net.minecraft.network.chat.Component", "int"),
            new Target("net.minecraft.client.gui.components.AbstractStringWidget", "extractWidgetRenderState", "net.minecraft.client.gui.GuiGraphicsExtractor"),
            new Target("net.minecraft.client.gui.GuiGraphicsExtractor", "text", "net.minecraft.client.gui.Font", "net.minecraft.util.FormattedCharSequence", "int", "int", "int", "boolean"),
            new Target("net.minecraft.client.gui.screens.Screen", "extractPanorama", "net.minecraft.client.gui.GuiGraphicsExtractor"),
            new Target("net.minecraft.client.gui.screens.Screen", "extractBlurredBackground", "net.minecraft.client.gui.GuiGraphicsExtractor"),
            new Target("net.minecraft.client.gui.screens.Screen", "extractMenuBackground", "net.minecraft.client.gui.GuiGraphicsExtractor",
                    "int", "int", "int", "int"),
            new Target("net.minecraft.client.gui.screens.Screen", "extractTransparentBackground", "net.minecraft.client.gui.GuiGraphicsExtractor"),
            new Target("net.minecraft.client.gui.screens.Screen", "extractRenderStateWithTooltipAndSubtitles", "net.minecraft.client.gui.GuiGraphicsExtractor"),
            new Target("net.minecraft.world.entity.player.Player", "isStayingOnGroundSurface"),
            new Target("net.minecraft.world.entity.player.Player", "maybeBackOffFromEdge", "net.minecraft.world.phys.Vec3", "net.minecraft.world.entity.MoverType"),
            // Where the keyboard is turned into the movement record. Modules run a tick earlier, so
            // this is the only point at which a requested key survives to be read.
            new Target("net.minecraft.client.player.KeyboardInput", "tick"),
            new Target("net.minecraft.client.player.KeyboardInput", "calculateImpulse",
                    "boolean", "boolean"),
            new Target("net.minecraft.client.renderer.GameRenderer", "bobHurt",
                    "net.minecraft.client.renderer.state.level.CameraRenderState",
                    "com.mojang.blaze3d.vertex.PoseStack"),
            // The world in a theme: its light, and the colours of grass, leaves and water.
            new Target("net.minecraft.client.renderer.GameRenderer", "applyPostEffects"),
            new Target("net.minecraft.client.renderer.GameRenderer", "renderLevel"),
            new Target("net.minecraft.client.renderer.ProjectionMatrixBuffer", "getBuffer", "org.joml.Matrix4f"),
            new Target("net.minecraft.client.color.block.BlockColors", "createDefault"),
            new Target("net.minecraft.world.level.biome.Biome", "getBaseGrassColor"),
            new Target("net.minecraft.world.level.biome.Biome", "getGrassColor", "double", "double"),
            new Target("net.minecraft.world.level.biome.Biome", "getFoliageColor"),
            new Target("net.minecraft.world.level.biome.Biome", "getWaterColor"),
            new Target("net.minecraft.network.Connection", "channelRead0",
                    "io.netty.channel.ChannelHandlerContext",
                    "net.minecraft.network.protocol.Packet"),
            // The three-argument send, which is where both other overloads end up in 26.4. Counting
            // on a different one would either miss packets or count them twice.
            new Target("net.minecraft.network.Connection", "send",
                    "net.minecraft.network.protocol.Packet",
                    "io.netty.channel.ChannelFutureListener",
                    "boolean"),
            // The private choke point all three public add* methods delegate to.
            new Target("net.minecraft.client.gui.components.ChatComponent", "addMessage",
                    "net.minecraft.network.chat.Component",
                    "net.minecraft.network.chat.MessageSignature",
                    "net.minecraft.client.multiplayer.chat.GuiMessageSource",
                    "net.minecraft.client.multiplayer.chat.GuiMessageTag"));

    /** Fields an {@code @Accessor} reaches into. Renamed ones stop the client just as a missing method does. */
    private record Field(String owner, String name, Class<?> type) { }

    private static final List<Field> FIELDS = List.of(
            new Field("net.minecraft.world.entity.LivingEntity", "noJumpDelay", int.class),
            new Field("net.minecraft.client.multiplayer.MultiPlayerGameMode", "destroyDelay", int.class),
            new Field("net.minecraft.client.Minecraft", "rightClickDelay", int.class),
            new Field("net.minecraft.client.Minecraft", "lastActiveTime", long.class),
            new Field("net.minecraft.client.Minecraft", "player", net.minecraft.client.player.LocalPlayer.class),
            new Field("com.mojang.blaze3d.platform.FramerateLimitTracker", "latestInputTime", long.class),
            new Field("net.minecraft.client.renderer.PostChain", "passes", List.class),
            new Field("net.minecraft.client.renderer.PostPass", "customUniforms", java.util.Map.class),
            new Field("net.minecraft.client.gui.components.ChatComponent", "trimmedMessages", List.class),
            new Field("net.minecraft.client.gui.components.ChatComponent", "chatScrollbarPos", int.class),
            new Field("net.minecraft.client.gui.components.BossHealthOverlay", "events", java.util.Map.class),
            new Field("net.minecraft.client.gui.Hud", "toolHighlightTimer", int.class),
            new Field("net.minecraft.client.gui.Hud", "lastToolHighlight", net.minecraft.world.item.ItemStack.class));

    @Test void everyAccessedFieldExists() throws Exception {
        for (Field field : FIELDS) assertEquals(field.type(), load(field.owner()).getDeclaredField(field.name()).getType(), field.toString());
    }

    /** Loads without running static initialisers, so no Minecraft bootstrap is needed. */
    private static Class<?> load(String name) throws ClassNotFoundException {
        // Primitives have no class to load by name, and one target takes a boolean.
        return switch (name) {
            case "boolean" -> boolean.class;
            case "int" -> int.class;
            case "long" -> long.class;
            case "float" -> float.class;
            case "double" -> double.class;
            default -> Class.forName(name, false, MixinTargetsTest.class.getClassLoader());
        };
    }

    @Test void everyInjectionTargetExists() {
        List<String> missing = new ArrayList<>();
        for (Target target : TARGETS) {
            try {
                Class<?> owner = load(target.owner());
                Class<?>[] parameters = new Class<?>[target.parameters().length];
                for (int i = 0; i < parameters.length; i++) parameters[i] = load(target.parameters()[i]);
                Method method = owner.getDeclaredMethod(target.method(), parameters);
                assertNotNull(method);
            } catch (ClassNotFoundException | NoSuchMethodException absent) {
                missing.add(target.owner() + "#" + target.method() + " -> " + absent.getClass().getSimpleName()
                        + ": " + absent.getMessage());
            }
        }
        assertTrue(missing.isEmpty(),
                "Mixin targets are missing; the client would fail to start:\n" + String.join("\n", missing));
    }

    @Test void theTargetListCoversEveryMixinClass() throws Exception {
        // A mixin added without a target entry here would slip past the guard above. Read from the
        // config and the sources rather than a hand-kept number, which is the thing that goes stale.
        var config = com.google.gson.JsonParser
                .parseString(java.nio.file.Files.readString(
                        java.nio.file.Path.of("src/main/resources/agalarhack.mixins.json")))
                .getAsJsonObject();
        List<String> declared = new ArrayList<>();
        config.getAsJsonArray("client").forEach(element -> declared.add(element.getAsString()));
        assertFalse(declared.isEmpty(), "the mixin config lists no client mixins");

        // A nested class is imported with a dot and loaded with a dollar.
        var owners = TARGETS.stream().map(target -> target.owner().replace('$', '.')).collect(java.util.stream.Collectors.toSet());
        FIELDS.forEach(field -> owners.add(field.owner()));
        List<String> uncovered = new ArrayList<>();
        for (String simple : declared) {
            java.nio.file.Path source =
                    java.nio.file.Path.of("src/main/java/me/mrhakan/agalarhack/mixin", simple + ".java");
            assertTrue(java.nio.file.Files.isRegularFile(source), "listed but missing: " + simple);
            String text = java.nio.file.Files.readString(source);
            var annotation = java.util.regex.Pattern.compile("@Mixin\\(\\s*(\\w+)\\.class").matcher(text);
            assertTrue(annotation.find(), simple + " has no @Mixin target");
            String target = annotation.group(1);
            var imported = java.util.regex.Pattern
                    .compile("import ([\\w.]+\\." + target + ");").matcher(text);
            assertTrue(imported.find(), simple + " does not import " + target);
            if (!owners.contains(imported.group(1))) uncovered.add(simple + " -> " + imported.group(1));
        }
        assertTrue(uncovered.isEmpty(), "these mixins have no entry in TARGETS: " + uncovered);
    }

    @Test void theLookupItselfWorks() throws Exception {
        // Guards against the whole test passing because Minecraft is absent from the test classpath.
        assertNotNull(load("net.minecraft.client.multiplayer.ClientPacketListener"));
        assertThrows(NoSuchMethodException.class,
                () -> load("net.minecraft.client.multiplayer.ClientPacketListener")
                        .getDeclaredMethod("thisMethodDoesNotExist"));
    }
}
