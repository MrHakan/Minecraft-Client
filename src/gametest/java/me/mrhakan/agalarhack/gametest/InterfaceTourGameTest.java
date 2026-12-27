package me.mrhakan.agalarhack.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClickGuiScreen;
import me.mrhakan.agalarhack.ui.GrindScreen;
import me.mrhakan.agalarhack.ui.HudEditorScreen;
import me.mrhakan.agalarhack.ui.PanelsGuiScreen;
import me.mrhakan.agalarhack.ui.ProfileScreen;
import me.mrhakan.agalarhack.ui.TargetPolicyScreen;
import me.mrhakan.agalarhack.ui.ThemeScreen;
import me.mrhakan.agalarhack.ui.components.Explained;
import me.mrhakan.agalarhack.ui.hud.HudRegistry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * The whole interface with as much on as somebody has who plays with this client, in every style and at the window sizes
 * where it is tightest.
 *
 * <p>What a game can say by itself about whether that is crowded: no name is cut off, the widgets of the HUD do not lie on
 * each other, and the foot of the window has room for every description there is. The rest is for a person, and the pictures
 * are kept for that.
 */
public final class InterfaceTourGameTest implements FabricClientGameTest {
    /** What somebody who plays with this client has on. */
    static final List<String> USUAL = List.of("Sprint", "AutoTool", "AutoEat", "AutoTotem", "AutoArmor", "Fullbright", "ESP", "Nametags", "Coordinates",
            "Durability", "EffectTimers", "TargetHUD", "ModuleList", "Notifications", "Step", "NoFall", "Velocity", "Radar", "Keystrokes", "AutoReconnect");

    private record Size(int width, int height, int scale) {
        String slug() { return width / scale + "x" + height / scale; }
    }

    /** The widgets that are there all the time. The others come and go. */
    private static final List<String> WIDGETS = List.of("branding", "modules", "info", "radar", "keystrokes");

    @Override
    public void runTest(ClientGameTestContext context) {
        ThemeService themes = ClientServices.require(ThemeService.class);
        ThemeService.Theme before = context.computeOnClient(client -> themes.copy());
        int[] window = context.computeOnClient(client -> new int[] { client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight(), client.options.guiScale().get() });
        Map<String, Function<Minecraft, Screen>> screens = new LinkedHashMap<>();
        screens.put("hud", client -> null);
        screens.put("window", client -> new ClickGuiScreen());
        screens.put("panels", client -> new PanelsGuiScreen());
        screens.put("settings", client -> new ClickGuiScreen(module("Aura")));
        screens.put("settings-esp", client -> new ClickGuiScreen(module("ESP")));
        screens.put("grind", client -> new GrindScreen(new ClickGuiScreen()));
        screens.put("targets", client -> new TargetPolicyScreen(new ClickGuiScreen()));
        screens.put("theme", client -> new ThemeScreen(new ClickGuiScreen()));
        screens.put("profiles", client -> new ProfileScreen(new ClickGuiScreen()));
        screens.put("hud-editor", client -> new HudEditorScreen(new ClickGuiScreen()));
        List<String> only = List.of(System.getProperty("agalarhack.tour", "").replace('_', ' ').split(","));
        List<String> looks = new ArrayList<>(List.of(ThemeService.DEFAULT));
        for (ThemeService.Style style : ThemeService.Style.values()) if (style != ThemeService.Style.TILE) looks.add(style.title);
        List<String> failures = new ArrayList<>();
        boolean country = Boolean.getBoolean("agalarhack.tour.country");
        var builder = context.worldBuilder();
        if (country) builder = builder.setUseConsistentSettings(false).adjustSettings(InterfaceTourGameTest::generated);
        try (TestSingleplayerContext world = builder.create()) {
            world.getConnection().waitForChunksRender();
            // A green box that belongs to the fixture of an addon, and to nobody's screen.
            context.runOnClient(client -> { for (String id : ClientServices.require(HudRegistry.class).ids()) if (id.contains("fixture")) AgalarHackClient.HUD_LAYOUT.get(id).visible = false; });
            if (country) goSomewhere(context, world);
            world.getServer().runOnServer(server -> {
                // What is worn out has a line on the screen, and it is a long one.
                var items = List.of(Items.NETHERITE_SWORD, Items.BOW, Items.DIAMOND_PICKAXE, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.COOKED_BEEF, Items.OBSIDIAN, Items.TORCH);
                var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
                for (int i = 0; i < items.size(); i++) inventory.setItem(i, new ItemStack(items.get(i), i < 3 ? 1 : 16));
            });
            context.waitTicks(40);
            quiet(context);
            context.runOnClient(client -> { for (String name : USUAL) module(name).setToggled(true, false); });
            for (String look : looks) {
                if (!only.getFirst().isEmpty() && !only.contains(look)) continue;
                // The light of a theme is behind all this and slow to draw without a graphics card, so only the pictures for docs/showcase have it.
                context.runOnClient(client -> { ThemeService.Theme theme = themes.preset(look); theme.dressLight &= country; themes.preview(theme); themes.save(); });
                context.waitTicks(5);
                context.waitFor(client -> !(client.gui.overlay() instanceof LoadingOverlay), 1200);
                List<Size> sizes = country ? List.of(new Size(960, 540, 2)) : look.equals(ThemeService.DEFAULT) ? List.of(new Size(1280, 720, 2), new Size(1280, 960, 4), new Size(960, 540, 2), new Size(1280, 720, 1))
                        : List.of(new Size(960, 540, 2), new Size(1280, 960, 4));
                for (Size size : sizes) {
                    context.runOnClient(client -> {
                        client.gui.setScreen(null);
                        client.getWindow().setWindowed(size.width(), size.height());
                        client.options.guiScale().set(size.scale());
                        client.resizeGui();
                    });
                    context.waitTicks(10);
                    int lines = context.computeOnClient(client -> Explained.lines(client.font, AgalarHackClient.moduleManager.getModuleList().stream().map(Module::getDescription).toList(),
                            Math.min(640, client.getWindow().getGuiScaledWidth() - 8) - 16));
                    if (lines > 4) failures.add(look + ", " + size.slug() + ": a description takes " + lines + " lines, and the foot of a window has four");
                    quiet(context);
                    screens.forEach((name, screen) -> {
                        context.runOnClient(client -> client.gui.setScreen(screen.apply(client)));
                        context.waitTicks(8);
                        String wrong = context.computeOnClient(client -> client.gui.screen() == null ? widgetsOverEachOther(client) : VisualAcceptanceGameTest.textsCutOff(client));
                        if (!wrong.isEmpty()) failures.add(look + ", " + size.slug() + ", " + name + (name.equals("hud") ? ": over each other: " : ": cut off: ") + wrong);
                        context.takeScreenshot("tour-" + look.toLowerCase(Locale.ROOT).replace(' ', '-') + "-" + size.slug() + "-" + name);
                    });
                }
            }
        } finally {
            context.runOnClient(client -> {
                for (String name : USUAL) module(name).setToggled(false, false);
                themes.preview(before);
                themes.save();
                client.getWindow().setWindowed(window[0], window[1]);
                client.options.guiScale().set(window[2]);
                client.resizeGui();
            });
            context.waitTicks(5);
            context.waitFor(client -> !(client.gui.overlay() instanceof LoadingOverlay), 1200);
        }
        if (!failures.isEmpty()) throw new AssertionError("The interface:\n  " + String.join("\n  ", failures));
    }

    /** For the pictures in docs/showcase: -Dagalarhack.tour.country=true takes all of them under cherry trees in the evening. */
    private static void generated(WorldCreationUiState settings) {
        settings.setSeed("agalar");
        settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
        settings.setDifficulty(Difficulty.PEACEFUL);
        var normal = settings.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL);
        settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(normal));
    }

    private static void goSomewhere(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.level();
            var grove = level.findClosestBiome3d(biome -> biome.is(Biomes.CHERRY_GROVE), player.blockPosition(), 6400, 32, 64);
            if (grove == null) throw new AssertionError("no cherry grove in this world");
            int x = grove.getFirst().getX(), z = grove.getFirst().getZ();
            level.getChunk(x >> 4, z >> 4);
            player.teleportTo(level, x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z + 0.5, java.util.Set.of(), 60, 6, true);
            // The way that shows most of the country.
            var eye = player.getEyePosition();
            float best = 0;
            double far = -1;
            for (int yaw = 0; yaw < 360; yaw += 15) {
                double free = 0;
                for (int beside = -30; beside <= 30; beside += 15) {
                    var to = eye.add(net.minecraft.world.phys.Vec3.directionFromRotation(0, yaw + beside).scale(48));
                    free += level.clip(new ClipContext(eye, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player)).getLocation().distanceTo(eye);
                }
                if (free > far) { far = free; best = yaw; }
            }
            player.teleportTo(level, player.getX(), player.getY(), player.getZ(), java.util.Set.of(), best, 4, true);
        });
        world.getServer().runCommand("gamerule advance_time false");
        world.getServer().runCommand("time set 11800");
        context.waitTicks(100);
        world.getConnection().waitForChunksRender();
        context.waitTicks(60);
    }

    /** What the game has to say about new recipes is not part of this interface. */
    private static void quiet(ClientGameTestContext context) {
        context.runOnClient(client -> {
            client.gui.hud.getChat().clearMessages(false);
            client.gui.toastManager().clear();
        });
        context.waitTicks(2);
    }

    private static String widgetsOverEachOther(Minecraft client) {
        var registry = ClientServices.require(HudRegistry.class);
        var layout = AgalarHackClient.HUD_LAYOUT;
        int width = client.getWindow().getGuiScaledWidth(), height = client.getWindow().getGuiScaledHeight();
        Map<String, Box> places = new LinkedHashMap<>();
        for (String id : WIDGETS) {
            var size = registry.measure(id, layout.logicalWidth(width), layout.logicalHeight(height));
            places.put(id, new Box(layout.resolveX(id, width, size.width()), layout.resolveY(id, height, size.height()), size.width(), size.height()));
        }
        List<String> over = new ArrayList<>();
        for (int i = 0; i < WIDGETS.size(); i++) {
            for (int j = 0; j < i; j++) {
                Box a = places.get(WIDGETS.get(i)), b = places.get(WIDGETS.get(j));
                if (a.x() < b.right() && b.x() < a.right() && a.y() < b.bottom() && b.y() < a.bottom()) over.add(WIDGETS.get(j) + " " + b + " and " + WIDGETS.get(i) + " " + a);
            }
        }
        // The hotbar is in the middle of the lower edge, and what is written beside it stays there.
        Box info = places.get("info"), hotbar = new Box(width / 2 - 91, height - 22, 182, 22);
        if (info.right() > hotbar.x() && info.x() < hotbar.right() && info.bottom() > hotbar.y()) over.add("info " + info + " and the hotbar");
        return String.join("; ", over);
    }

    private static Module module(String name) {
        Module module = AgalarHackClient.moduleManager.getModule(name);
        if (module == null) throw new AssertionError("no module " + name);
        return module;
    }
}
