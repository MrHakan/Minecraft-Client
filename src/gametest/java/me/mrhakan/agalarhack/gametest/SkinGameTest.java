package me.mrhakan.agalarhack.gametest;

import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.skin.GameSkin;
import me.mrhakan.agalarhack.ui.ClickGuiScreen;
import me.mrhakan.agalarhack.ui.HudEditorScreen;
import me.mrhakan.agalarhack.ui.PanelsGuiScreen;
import me.mrhakan.agalarhack.ui.ThemeScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The REDACTED theme, on the client and on Minecraft itself.
 *
 * <p>What a game can check by itself: the skin goes on when the theme is kept and not before, comes
 * off again without a trace in the player's list of packs, changes what is on the screen, and leaves
 * every button where the mouse finds it. The pictures are kept for a person to look at.
 */
public class SkinGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final int WIDTH = 1280, HEIGHT = 720;
    private static final int GREEN = 0x5CD63E, RED = 0xE0424A;

    /** The bar that shows health: its colour, and the part of the screen it is in, as shares of width and height. */
    private record Bar(int colour, double left, double top, double right, double bottom) {
        int in(Path frame) { return Frames.pixelsNear(frame, colour, 30, left, top, right, bottom); }
    }

    /** For every style whose health is a bar. REDACTED writes a number instead, which turns from green to red. */
    private static final java.util.Map<String, Bar> BARS = java.util.Map.of(
            "elden-ring", new Bar(0xB4322C, 0, 0, 0.5, 0.2),
            "fallout", new Bar(0x7EF074, 0, 0.8, 0.22, 1),
            "cyberpunk-2077", new Bar(0xFF6158, 0, 0, 0.5, 0.2));
    private final List<String> failures = new ArrayList<>();
    private ClientGameTestContext context;
    private ThemeService themes;
    private String theme = "none";

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        themes = ClientServices.require(ThemeService.class);
        ThemeService.Theme before = context.computeOnClient(client -> themes.copy());
        int[] window = context.computeOnClient(client -> new int[] { client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight(), client.options.guiScale().get() });
        List<String> packs = context.computeOnClient(client -> List.copyOf(client.options.resourcePacks));
        String only = System.getProperty("agalarhack.skins", "");
        try {
            size(WIDTH, HEIGHT, 3);
            Path plain = show("before", client -> new TitleScreen());
            for (ThemeService.Style style : ThemeService.Style.values()) if (style != ThemeService.Style.TILE && (only.isEmpty() || only.equals(style.title))) wear(style.title, plain);
        } finally {
            String worn = context.computeOnClient(client -> GameSkin.pack());
            context.runOnClient(client -> { themes.preview(before); themes.save(); });
            settle();
            check(!context.computeOnClient(client -> GameSkin.worn() || client.getResourcePackRepository().getAvailableIds().contains(worn)), "the skin stayed when the theme went");
            check(packs.equals(context.computeOnClient(client -> List.copyOf(client.options.resourcePacks))), "the player's own list of packs was changed");
            size(window[0], window[1], window[2]);
        }
        if (!failures.isEmpty()) throw new AssertionError("The skin: " + String.join("; ", failures));
    }

    /** One theme, kept, and every kind of screen in it. */
    private void wear(String name, Path plain) {
        theme = name.toLowerCase(java.util.Locale.ROOT).replace(' ', '-');
        String before = context.computeOnClient(client -> GameSkin.pack());
        // Without its light, which SkinWorldGameTest looks at, with this HUD in front of it: drawn by a processor, it takes longer than all the rest.
        context.runOnClient(client -> { ThemeService.Theme theme = themes.preset(name); theme.dressLight = false; themes.preview(theme); });
        check(context.computeOnClient(client -> GameSkin.pack()).equals(before), "a theme that is only being looked at dressed the game");
        check(context.computeOnClient(client -> themes.save()), "the theme could not be saved");
        settle();
        check(context.computeOnClient(client -> client.getResourcePackRepository().getSelectedIds().contains(GameSkin.pack())), "the skin is not among the packs in use");
        check(context.computeOnClient(client -> client.getResourceManager().getResource(Identifier.withDefaultNamespace("textures/gui/container/inventory.png"))
                .map(found -> found.sourcePackId().equals(GameSkin.pack())).orElse(false)), "the inventory still has its old picture");

        Path dressed = show("title", client -> new TitleScreen());
        check(Frames.meanLuminance(plain) != Frames.meanLuminance(dressed), "the title screen looks as it did");
        hovered("title-hovered");
        show("options", client -> new OptionsScreen(client.gui.screen(), client.options));
        show("video", client -> new VideoSettingsScreen(client.gui.screen(), client, client.options));
        show("worlds", client -> new SelectWorldScreen(new TitleScreen()));
        show("servers", client -> new JoinMultiplayerScreen(new TitleScreen()));
        context.runOnClient(client -> client.gui.setScreen(new TitleScreen()));

        WeakReference<ClientLevel> left;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.getInventory().add(new ItemStack(Items.DIAMOND_PICKAXE));
                player.getInventory().add(new ItemStack(Items.BREAD, 12));
                player.getInventory().add(new ItemStack(Items.TORCH, 40));
                player.setHealth(13);
                player.getFoodData().setFoodLevel(15);
                player.giveExperiencePoints(47);
            });
            context.waitTicks(20);
            hud(world);
            show("pause", client -> new PauseScreen(true));
            show("inventory", client -> new InventoryScreen(client.player));
            opened("chest", player -> player.openMenu(new SimpleMenuProvider((id, inventory, who) -> ChestMenu.threeRows(id, inventory), Component.translatable("container.chest"))), world);
            opened("furnace", player -> player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new FurnaceMenu(id, inventory), Component.translatable("container.furnace"))), world);
            show("advancements", client -> new AdvancementsScreen(client.player.connection.getAdvancements()));
            show("death", client -> new DeathScreen(Component.literal("Player0 fell from a high place"), false, client.player));
            show("statistics", client -> new StatsScreen(client.gui.screen(), client.player.getStats()));
            context.runOnClient(client -> { client.gui.setScreen(null); AgalarHackClient.moduleManager.getModule("Fullbright").toggle(); });
            show("clickgui", client -> new ClickGuiScreen());
            hovered("clickgui-hovered");
            smallMenu();
            show("panels", client -> new PanelsGuiScreen());
            show("settings", client -> new ClickGuiScreen(AgalarHackClient.moduleManager.getModule("Aura")));
            show("theme", client -> new ThemeScreen(new ClickGuiScreen()));
            show("hud-editor", client -> new HudEditorScreen(null));
            context.runOnClient(client -> { client.gui.setScreen(null); AgalarHackClient.moduleManager.getModule("Fullbright").toggle(); });
            left = context.computeOnClient(client -> new WeakReference<>(client.level));
        }
        // A map that remembers what it is a map of can keep a whole world from being forgotten.
        for (int i = 0; i < 20 && left.get() != null; i++) { System.gc(); context.waitTicks(5); }
        check(left.get() == null, theme + ": the world is still in memory after it was left");
    }

    /** The menu where there is least room for it. Only a skin that is worn brings its own font, so a preview does not show this. */
    private void smallMenu() {
        context.runOnClient(client -> AgalarHackClient.moduleManager.getModule("Sprint").setToggled(true, false));
        size(1280, 960, 4);
        show("clickgui-small", client -> new ClickGuiScreen());
        String cut = context.computeOnClient(VisualAcceptanceGameTest::textsCutOff);
        check(cut.isEmpty(), theme + ": cut off in the small menu: " + cut);
        context.runOnClient(client -> AgalarHackClient.moduleManager.getModule("Sprint").setToggled(false, false));
        size(WIDTH, HEIGHT, 3);
    }

    /** The numbers that stand in for hearts and drumsticks, in each of the states that change how they look. */
    private void hud(TestSingleplayerContext world) {
        Path well = show("hud", client -> null);
        Bar bar = BARS.get(theme);
        boolean numbers = bar == null;
        int much = numbers ? Frames.pixelsNear(well, GREEN, 30) : bar.in(well);
        check(much > 60, "nothing shows thirteen of twenty health");
        player(world, player -> {
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600));
        });
        context.runOnClient(client -> client.player.getInventory().setSelectedSlot(4));
        quiet();
        show("hud-armor", client -> null);
        player(world, player -> { player.removeAllEffects(); player.setHealth(4); player.getFoodData().setFoodLevel(5); });
        quiet();
        Path low = show("hud-low", client -> null);
        if (numbers) check(Frames.pixelsNear(low, GREEN, 30) < 20 && Frames.pixelsNear(low, RED, 30) > 60, "two hearts are shown as if nothing were the matter");
        else {
            int little = bar.in(low);
            check(little > 20 && little * 2 < much, "the bar is as long for four health as for thirteen: " + little + " and " + much);
        }
        player(world, player -> {
            player.setHealth(20);
            player.getFoodData().setFoodLevel(20);
            player.setAirSupply(120);
            var horse = EntityTypes.HORSE.spawn(player.level(), player.blockPosition(), EntitySpawnReason.COMMAND);
            horse.setTamed(true);
            player.startRiding(horse, true, true);
        });
        context.waitTicks(10);
        player(world, player -> player.setAirSupply(120));
        context.runOnClient(client -> client.gui.setScreen(null));
        context.waitTicks(3);
        context.takeScreenshot("skin-" + theme + "-hud-riding");
        player(world, player -> { var horse = player.getVehicle(); player.stopRiding(); if (horse != null) horse.discard(); player.setGameMode(GameType.CREATIVE); });
        quiet();
        Path creative = show("hud-creative", client -> null);
        check((numbers ? Frames.pixelsNear(creative, GREEN, 30) : bar.in(creative)) < 20, "health is shown in creative");
        show("creative", client -> new CreativeModeInventoryScreen(client.player, client.level.enabledFeatures(), false));
        context.runOnClient(client -> client.player.closeContainer());
        player(world, player -> { player.setGameMode(GameType.SURVIVAL); player.setHealth(13); });
    }

    /** A container that the server opens, as it does for a block that is used. */
    private void opened(String name, java.util.function.Consumer<ServerPlayer> open, TestSingleplayerContext world) {
        context.runOnClient(client -> client.gui.setScreen(null));
        player(world, open);
        context.waitTicks(20);
        check(context.computeOnClient(client -> client.gui.screen() instanceof AbstractContainerScreen<?>), name + " did not open");
        context.takeScreenshot("skin-" + theme + "-" + name);
        context.runOnClient(client -> client.player.closeContainer());
        context.waitTicks(5);
    }

    /** Chat is written in some of the colours that are counted. */
    private void quiet() {
        context.waitTicks(10);
        context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
    }

    private void player(TestSingleplayerContext world, java.util.function.Consumer<ServerPlayer> change) {
        world.getServer().runOnServer(server -> change.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void check(boolean good, String otherwise) {
        LOGGER.info("    skin: {}", good ? "ok" : otherwise);
        if (!good) failures.add(otherwise);
    }

    private void size(int width, int height, int scale) {
        context.runOnClient(client -> {
            client.getWindow().setWindowed(width, height);
            client.options.guiScale().set(scale);
            client.resizeGui();
        });
        context.waitTicks(10);
    }

    /** Until the game has read its pictures again. */
    private void settle() {
        context.waitTicks(5);
        context.waitFor(client -> !(client.gui.overlay() instanceof LoadingOverlay), 1200);
        context.waitTicks(5);
    }

    private Path show(String name, Function<Minecraft, Screen> screen) {
        context.runOnClient(client -> client.gui.setScreen(screen.apply(client)));
        context.waitTicks(45);
        return context.takeScreenshot("skin-" + theme + "-" + name);
    }

    /** Puts the mouse on the middle of the first button and looks whether that is where the game thinks it is. */
    private void hovered(String name) {
        double[] at = context.computeOnClient(client -> client.gui.screen().children().stream()
                .filter(child -> child instanceof net.minecraft.client.gui.components.AbstractButton).map(child -> child.getRectangle())
                .filter(place -> place.width() > 60).findFirst().map(place -> new double[] { place.left() + place.width() - 3, place.top() + 3 }).orElse(null));
        if (at == null) { check(false, name + ": no button to point at"); return; }
        int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
        context.waitTicks(5);
        check(context.computeOnClient(client -> client.gui.screen().children().stream()
                .anyMatch(child -> child instanceof net.minecraft.client.gui.components.AbstractWidget widget && widget.isHovered())), name + ": the corner of a button does not feel the mouse");
        context.takeScreenshot("skin-" + theme + "-" + name);
        context.getInput().setCursorPos(2, 2);
    }
}
