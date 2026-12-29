package me.mrhakan.agalarhack.gametest;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.ClickGuiScreen;
import me.mrhakan.agalarhack.ui.ColorPickerScreen;
import me.mrhakan.agalarhack.ui.HudEditorScreen;
import me.mrhakan.agalarhack.ui.ProfileScreen;
import me.mrhakan.agalarhack.ui.TargetPolicyScreen;
import me.mrhakan.agalarhack.ui.ThemeScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.Screen;

/**
 * Opens and renders every screen the mod can put on the display.
 *
 * <p>The assertion is the rendering itself. A screen that throws while laying out or drawing takes
 * the client down, and the game test framework reports that as a failure, so there is nothing to
 * assert by hand beyond "the screen we asked for is the screen that is showing". Widget layout is
 * arithmetic on the real window size, which is why this cannot be a unit test: every bad width
 * calculation in this mod would have been caught here and by nothing else.
 *
 * <p>Runs against the title screen, where there is no player and no level - the case a settings
 * screen is most likely to have assumed away.
 */
public class ClientScreensGameTest implements FabricClientGameTest {

    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private int opened;

    @Override
    public void runTest(ClientGameTestContext context) {
        show(context, "ClickGUI", ClickGuiScreen::new);
        show(context, "Panels menu", me.mrhakan.agalarhack.ui.PanelsGuiScreen::new);
        show(context, "AutoGrind", () -> new me.mrhakan.agalarhack.ui.GrindScreen(null));
        show(context, "HUD editor", () -> new HudEditorScreen(null));
        show(context, "Profiles", () -> new ProfileScreen(null));
        show(context, "Target policy", () -> new TargetPolicyScreen(null));
        show(context, "Themes", () -> new ThemeScreen(null));
        show(context, "Colour picker", () -> new ColorPickerScreen(null, 0xFF3366CC, colour -> { }));

        // Every module's own screens. The settings screen builds one row per declared setting, so
        // this is the only check that every setting in the mod can actually be drawn and paged.
        for (String name : moduleNames(context)) {
            Module module = context.computeOnClient(client -> AgalarHackClient.moduleManager.getModule(name));
            show(context, name + " settings", () -> new ClickGuiScreen(module));
        }

        try {
            configKeepsWhatIsNotItsOwn(context);
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }

        // A screen left open would be inherited by whatever test runs next.
        context.runOnClient(client -> client.gui.setScreen(null));
        context.waitTicks(2);
        LOGGER.info("Opened and rendered {} screens with no world loaded", opened);
    }

    private static List<String> moduleNames(ClientGameTestContext context) {
        return context.computeOnClient(client -> AgalarHackClient.moduleManager.getModuleList()
                .stream().map(Module::getName).toList());
    }

    /**
     * Two ticks is enough for the screen to be initialised and drawn at least once; a screen that is
     * going to throw throws on the first of those.
     */
    private void show(ClientGameTestContext context, String label, java.util.function.Supplier<Screen> screen) {
        Class<? extends Screen> expected = context.computeOnClient(client -> {
            Screen built = screen.get();
            client.gui.setScreen(built);
            return built.getClass();
        });
        context.waitTicks(2);
        boolean showing = context.computeOnClient(client ->
                client.gui.screen() != null && client.gui.screen().getClass() == expected);
        if (!showing) {
            throw new AssertionError(label + " did not stay open after being set as the screen");
        }
        opened++;
    }

    /**
     * The config file broken, written by a second game, holding the settings of an add-on that is away, and not to be
     * written at all. Here, because a player finds out about the first of these at the title screen or not at all.
     */
    private static void configKeepsWhatIsNotItsOwn(ClientGameTestContext context) throws java.io.IOException {
        java.nio.file.Path file = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("agalarhack.json");
        context.runOnClient(client -> AgalarHackClient.SETTINGS_MANAGER.updateSettings());
        byte[] before = java.nio.file.Files.readAllBytes(file);
        Module module = context.computeOnClient(client -> AgalarHackClient.moduleManager.getModule("NoFall"));
        double threshold = context.computeOnClient(client -> module.getNumberSetting("threshold", 0));
        context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen()));
        context.waitTicks(5);
        try {
            String broken = "{\"schemaVersion\": 1, \"modules\": {\"NoFall\": {\"sett";
            java.nio.file.Files.writeString(file, broken);
            // At the start of the game it is the same way. That is not done here, because it leaves a line in the log that fails the run.
            context.runOnClient(client -> AgalarHackClient.SETTINGS_MANAGER.updateSettings());
            java.nio.file.Path kept = beside(file, ".broken-");
            require(kept != null && java.nio.file.Files.readString(kept).equals(broken), "the broken settings were not kept under another name");
            java.nio.file.Files.delete(kept);
            long since = System.nanoTime();
            while (System.nanoTime() - since < 6_000_000_000L) context.waitTicks(5);
            context.takeScreenshot("config-was-broken");
            require(context.computeOnClient(client -> client.gui.toastManager().getToast(net.minecraft.client.gui.components.toasts.SystemToast.class, me.mrhakan.agalarhack.services.FileNotices.Toast.ID)) != null,
                    "after six seconds nothing on the title screen said any more that the settings were broken");

            // A second game changes one thing and has an add-on that this one does not have.
            var root = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(file)).getAsJsonObject();
            var modules = root.getAsJsonObject("modules");
            modules.getAsJsonObject("Aura").getAsJsonObject("settings").addProperty("range", 2.25);
            modules.add("AddOnThatIsAway", com.google.gson.JsonParser.parseString("{\"settings\":{\"secret\":7.0}}"));
            java.nio.file.Files.writeString(file, root.toString());
            context.runOnClient(client -> {
                module.settings.setSetting("threshold", 9.0);
                AgalarHackClient.SETTINGS_MANAGER.updateSettings();
                module.settings.setSetting("threshold", 8.0);
                AgalarHackClient.SETTINGS_MANAGER.updateSettings();
            });
            modules = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(file)).getAsJsonObject().getAsJsonObject("modules");
            require(setting(modules, "NoFall", "threshold") == 8, "what was changed here did not get into the file");
            require(setting(modules, "Aura", "range") == 2.25, "what the other game had changed was written over");
            require(modules.has("AddOnThatIsAway") && setting(modules, "AddOnThatIsAway", "secret") == 7, "the settings of an add-on that is away were thrown out");
            require(told(context, "Another game"), "nobody said that another game writes the same file");

            // A folder of that name stands for a disk that takes no more. Nothing may get out of this.
            java.nio.file.Files.delete(file);
            java.nio.file.Files.createDirectories(file.resolve("inside"));
            context.runOnClient(client -> module.setToggled(!module.isToggled()));
            context.runOnClient(client -> module.setToggled(!module.isToggled()));
            require(told(context, "cannot be saved"), "nobody said that the settings cannot be saved");
        } finally {
            if (java.nio.file.Files.isDirectory(file)) {
                java.nio.file.Files.deleteIfExists(file.resolve("inside"));
                java.nio.file.Files.delete(file);
            }
            java.nio.file.Files.write(file, before);
            context.runOnClient(client -> {
                AgalarHackClient.SETTINGS_MANAGER.loadSettings();
                module.settings.setSetting("threshold", threshold);
                AgalarHackClient.SETTINGS_MANAGER.updateSettings();
            });
        }
        LOGGER.info("The config outlived being broken, written by another game and not to be written at all");
    }

    private static double setting(com.google.gson.JsonObject modules, String module, String name) {
        return modules.getAsJsonObject(module).getAsJsonObject("settings").get(name).getAsDouble();
    }

    private static boolean told(ClientGameTestContext context, String fragment) {
        return context.computeOnClient(client -> me.mrhakan.agalarhack.services.FileNotices.waiting().stream().anyMatch(message -> message.contains(fragment)));
    }

    private static java.nio.file.Path beside(java.nio.file.Path file, String mark) throws java.io.IOException {
        try (var files = java.nio.file.Files.list(file.getParent())) {
            return files.filter(entry -> entry.getFileName().toString().startsWith(file.getFileName() + mark)).findFirst().orElse(null);
        }
    }

    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
