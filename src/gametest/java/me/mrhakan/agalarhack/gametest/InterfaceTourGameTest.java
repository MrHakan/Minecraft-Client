package me.mrhakan.agalarhack.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.NotificationService;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.skin.GameSkin;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClickGuiScreen;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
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
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * The whole interface with as much on as somebody has who plays with this client, in every style and at the window sizes
 * where it is tightest.
 *
 * <p>What a game can say by itself about whether that is crowded: no name is cut off, the widgets of the HUD do not lie on
 * each other or on anything the game or the theme has on its own HUD, and the foot of the window has room for every
 * description there is. The rest is for a person, and the pictures are kept for that.
 */
public final class InterfaceTourGameTest implements FabricClientGameTest {
    /** What somebody who plays with this client has on. */
    static final List<String> USUAL = List.of("Sprint", "AutoTool", "AutoEat", "AutoTotem", "AutoArmor", "Fullbright", "ESP", "Nametags", "Coordinates",
            "Durability", "EffectTimers", "TargetHUD", "ModuleList", "Notifications", "Step", "NoFall", "Velocity", "Radar", "Keystrokes", "AutoReconnect");

    private record Size(int width, int height, int scale) {
        String slug() { return width / scale + "x" + height / scale; }
    }

    private static final String LIGHT = "Light";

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
        // Dark on light, unlike all of these.
        looks.add(LIGHT);
        List<String> failures = new ArrayList<>();
        boolean country = Boolean.getBoolean("agalarhack.tour.country");
        // For whoever is at work on the HUD: -Dagalarhack.tour.screens=hud leaves out all the others.
        String some = System.getProperty("agalarhack.tour.screens", "");
        if (!some.isEmpty()) screens.keySet().retainAll(List.of(some.split(",")));
        var builder = context.worldBuilder();
        if (country) builder = builder.setUseConsistentSettings(false).adjustSettings(InterfaceTourGameTest::generated);
        try (TestSingleplayerContext world = builder.create()) {
            world.getConnection().waitForChunksRender();
            // A green box that belongs to the fixture of an addon, and to nobody's screen.
            context.runOnClient(client -> { for (String id : ClientServices.require(HudRegistry.class).ids()) if (id.contains("fixture")) AgalarHackClient.HUD_LAYOUT.get(id).visible = false; });
            if (country) goSomewhere(context, world);
            else {
                // Where coordinates have as many digits as they mostly have.
                player(world, player -> player.teleportTo(-309.5, player.getY(), -898.5));
                context.waitTicks(20);
                world.getConnection().waitForChunksRender();
            }
            world.getServer().runOnServer(server -> {
                // What is worn out has a line on the screen, and it is a long one.
                var items = List.of(Items.NETHERITE_SWORD, Items.BOW, Items.DIAMOND_PICKAXE, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.COOKED_BEEF, Items.OBSIDIAN, Items.TORCH);
                var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
                for (int i = 0; i < items.size(); i++) inventory.setItem(i, new ItemStack(items.get(i), i < 3 ? 1 : 16));
            });
            context.waitTicks(40);
            quiet(context);
            for (String boss : List.of("wither", "dragon")) {
                world.getServer().runCommand("bossbar add " + boss + " \"The " + boss + "\"");
                world.getServer().runCommand("bossbar set " + boss + " value 60");
            }
            context.runOnClient(client -> { for (String name : USUAL) module(name).setToggled(true, false); });
            for (String look : looks) {
                if (!only.getFirst().isEmpty() && !only.contains(look)) continue;
                // The light of a theme is behind all this and slow to draw without a graphics card, so only the pictures for docs/showcase have it.
                context.runOnClient(client -> { ThemeService.Theme theme = themes.preset(look); theme.dressLight &= country; themes.preview(theme); themes.save(); });
                context.waitTicks(5);
                context.waitFor(client -> !(client.gui.overlay() instanceof LoadingOverlay), 1200);
                List<Size> sizes = country ? List.of(new Size(960, 540, 2)) : look.equals(ThemeService.DEFAULT) ? List.of(new Size(1280, 720, 2), new Size(1280, 960, 4), new Size(960, 540, 2), new Size(1280, 720, 1))
                        : look.equals(LIGHT) ? List.of(new Size(960, 540, 2)) : List.of(new Size(960, 540, 2), new Size(1280, 960, 4));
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
                    if (!country) crowd(context, world, look + ", " + size.slug(), failures);
                    if (!country && size == sizes.getFirst()) hides(context, look, failures);
                    if (!look.equals(LIGHT)) screens.forEach((name, screen) -> {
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

    // ----------------------------------------------------------------------------------- in a fight

    /**
     * Everything on the screen at once: armour, a shield, effects, two bosses, a level, and the client's own widgets. Then with people
     * talking, with notices, in creative and with the HUD in another size, because each of these puts something else in the way.
     */
    private static void crowd(ClientGameTestContext context, TestSingleplayerContext world, String where, List<String> failures) {
        player(world, player -> {
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            player.setExperienceLevels(30);
            player.setHealth(20);
            for (var effect : List.of(MobEffects.SPEED, MobEffects.HASTE, MobEffects.UNLUCK)) player.addEffect(new MobEffectInstance(effect, 6000));
        });
        for (String boss : List.of("wither", "dragon")) world.getServer().runCommand("bossbar set " + boss + " players @a");
        context.runOnClient(client -> module("SessionTimer").setToggled(true, false));
        // Until the name of what is in hand has gone again.
        context.waitTicks(50);
        quiet(context);
        look(context, where, "fight", failures);
        if (where.startsWith(ThemeService.DEFAULT) || where.startsWith(LIGHT)) {
            List<String> faint = context.computeOnClient(client -> HudView.of(client).unreadable(drawn -> drawn.ours() && USUAL.stream().noneMatch(drawn.text()::contains), ClientUiTheme.SIDEBAR, 4.5));
            if (!faint.isEmpty()) failures.add(where + ": cannot be read on their ground: " + faint);
        }
        context.runOnClient(client -> { for (int i = 1; i <= 8; i++) client.player.sendSystemMessage(Component.literal("<Friend> message number " + i + " to be read")); });
        look(context, where, "chat", failures);
        quiet(context);
        context.runOnClient(client -> { for (int i = 1; i <= 2; i++) ClientServices.require(NotificationService.class).publish(NotificationService.Type.INFO, "Fullbright enabled, notice " + i); });
        look(context, where, "notices", failures);
        context.runOnClient(client -> ClientServices.require(NotificationService.class).clear());
        for (double scale : new double[] { 1.5, 0.75 }) {
            scale(context, scale);
            look(context, where, "scale-" + scale, failures);
        }
        scale(context, 1);
        player(world, player -> player.setGameMode(GameType.CREATIVE));
        context.waitTicks(15);
        quiet(context);
        look(context, where, "creative", failures);
        player(world, player -> {
            player.setGameMode(GameType.SURVIVAL);
            for (EquipmentSlot slot : EquipmentSlot.values()) if (slot != EquipmentSlot.MAINHAND) player.setItemSlot(slot, ItemStack.EMPTY);
            player.removeAllEffects();
            player.setExperienceLevels(0);
        });
        for (String boss : List.of("wither", "dragon")) world.getServer().runCommand("bossbar set " + boss + " players");
        context.runOnClient(client -> module("SessionTimer").setToggled(false, false));
        context.waitTicks(15);
        quiet(context);
    }

    /** What the HUD is not to be seen with, and what is on its way out of it. */
    private static void hides(ClientGameTestContext context, String look, List<String> failures) {
        String drawn = context.computeOnClient(client -> {
            StringBuilder wrong = new StringBuilder();
            client.debugEntries.setOverlayVisible(true);
            if (!HudView.of(client).ours().isEmpty()) wrong.append("; on the debug screen");
            client.gui.setScreen(new HudEditorScreen(null));
            if (HudView.of(client).ours().isEmpty()) wrong.append("; not in the editor while the debug screen is on");
            client.debugEntries.setOverlayVisible(false);
            client.gui.hud.toggle();
            client.gui.setScreen(new InventoryScreen(client.player));
            if (!HudView.of(client).ours().isEmpty()) wrong.append("; hidden, but back behind the inventory");
            client.gui.hud.toggle();
            // The colour of a module as a number, on a window that is pale in one of the themes.
            client.gui.setScreen(new ClickGuiScreen(module("ESP")));
            List<String> faint = HudView.ofScreen(client).unreadable(text -> text.text().startsWith("\"#"), ClientUiTheme.BACKGROUND, 4.5);
            if (!faint.isEmpty()) wrong.append("; cannot be read in the settings: ").append(faint);
            client.gui.setScreen(null);
            return wrong.toString();
        });
        if (!drawn.isEmpty()) failures.add(look + ": the HUD" + drawn);
        context.waitTicks(5);
        context.runOnClient(client -> module("Fullbright").setToggled(false, false));
        context.waitTicks(1);
        if (!context.computeOnClient(client -> HudView.of(client).says("Fullbright"))) failures.add(look + ": a module that was switched off is gone from the list at once");
        context.waitTicks(40);
        if (context.computeOnClient(client -> HudView.of(client).says("Fullbright"))) failures.add(look + ": a module that was switched off stays in the list");
        context.runOnClient(client -> module("Fullbright").setToggled(true, false));
        context.waitTicks(20);
        quiet(context);
    }

    private static void look(ClientGameTestContext context, String where, String scene, List<String> failures) {
        context.waitTicks(3);
        String at = where + ", " + scene;
        List<String> covered = context.computeOnClient(client -> HudView.of(client).covered(GameSkin.worn()));
        if (!covered.isEmpty()) failures.add(at + ": on top of each other:\n    " + String.join("\n    ", covered));
        context.takeScreenshot("tour-" + at.toLowerCase(Locale.ROOT).replace(", ", "-").replace(' ', '-'));
    }

    private static void scale(ClientGameTestContext context, double scale) {
        context.runOnClient(client -> {
            ThemeService.Theme theme = ClientServices.require(ThemeService.class).current();
            theme.hudScale = scale;
            ClientUiTheme.apply(theme);
        });
    }

    private static void player(TestSingleplayerContext world, Consumer<ServerPlayer> change) {
        world.getServer().runOnServer(server -> change.accept(server.getPlayerList().getPlayers().getFirst()));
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
        // Only in the smallest window may there be no room for one of them, and then it is not drawn at all.
        List<String> missing = WIDGETS.stream().filter(id -> layout.drawnAt(id) == null).toList();
        if (width >= 480 && !missing.isEmpty()) over.add("not to be seen at all: " + missing);
        for (int i = 0; i < WIDGETS.size(); i++) {
            for (int j = 0; j < i; j++) {
                if (missing.contains(WIDGETS.get(i)) || missing.contains(WIDGETS.get(j))) continue;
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
