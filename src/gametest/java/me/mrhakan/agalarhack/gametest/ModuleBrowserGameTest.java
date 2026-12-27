package me.mrhakan.agalarhack.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.ClickGuiScreen;
import me.mrhakan.agalarhack.ui.HudEditorScreen;
import me.mrhakan.agalarhack.ui.PanelsGuiScreen;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.config.MenuCodec.Layout;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.MenuService;
import me.mrhakan.agalarhack.ui.components.KeyButton;
import me.mrhakan.agalarhack.ui.components.ModuleRow;
import me.mrhakan.agalarhack.ui.components.NumberSlider;
import me.mrhakan.agalarhack.ui.components.TabButton;
import me.mrhakan.agalarhack.ui.SettingLabels;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Uses the module browser the way a player does: with a mouse, a keyboard and nothing else.
 *
 * <p>Every step goes in through Minecraft's own input handling, because that is where this client was
 * most likely to be wrong. Minecraft 26.3 renumbered every key and mouse button, and code that still
 * asked for button 1 meaning "right" compiled, ran, and opened the settings on a left click.
 */
public final class ModuleBrowserGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-gametest");
    private static final String MODULE = "Coordinates";

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true).create()) {
            world.getConnection().waitForChunksRender();
            context.runOnClient(client -> module(MODULE).setToggled(false, false));

            context.getInput().pressKey(InputConstants.KEY_RSHIFT);
            context.waitForScreen(ClickGuiScreen.class);
            searchFinds(context);
            leftClickSwitchesAndRightClickOpens(context);
            sliderFollowsTheMouse(context);
            capturedKeyWorksInTheWorld(context);
            hudWidgetIsDragged(context);
            panelsLayout(context);
            settingsBesideTheList(context);
            whatAPlayerDoes(context);
            autoGrindIsStartedAndStopped(context);
            menuKeyClosesFromAnyScreen(context);
        }
        LOGGER.info("Module browser passed: search, left and right click, slider, a key bound in place and used in the world, HUD drag, the menu key, the columns, the settings beside the list, the usual errands in few steps, and AutoGrind started and stopped from its screen");
    }

    /** The search has the keyboard as soon as the menu opens. */
    private static void searchFinds(ClientGameTestContext context) {
        int all = context.computeOnClient(client -> browser(client).listed().size());
        context.getInput().typeChars("coord");
        context.waitTicks(2);
        List<String> found = context.computeOnClient(client -> browser(client).listed().stream().map(Module::getName).toList());
        require(!found.isEmpty() && found.getFirst().equals(MODULE), "typing \"coord\" listed " + found);
        require(found.size() < all, "the search did not narrow the list");
        context.takeScreenshot("visual-browser-search");
    }

    private static void leftClickSwitchesAndRightClickOpens(ClientGameTestContext context) {
        pointAt(context, client -> card(client, MODULE), 0.4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        require(context.computeOnClient(client -> module(MODULE).isToggled()), "a left click did not switch the module on");
        require(context.computeOnClient(client -> client.gui.screen() instanceof ClickGuiScreen), "a left click left the browser");

        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        settingsOpen(context, MODULE);
        require(context.computeOnClient(client -> module(MODULE).isToggled()), "a right click also switched the module");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        require(context.computeOnClient(client -> client.gui.screen() instanceof ClickGuiScreen menu && menu.opened() == null), "Esc did not lead back from the settings to the list");
        require(context.computeOnClient(client -> browser(client).listed().getFirst().getName()).equals(MODULE),
                "coming back from the settings lost the search");

        // The dots at the edge are the same thing for a one-button mouse.
        pointAt(context, client -> card(client, MODULE), 0.98);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        settingsOpen(context, MODULE);
        context.takeScreenshot("visual-browser-settings");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        require(context.computeOnClient(client -> client.gui.screen() instanceof ClickGuiScreen menu && menu.opened() == null), "Esc did not lead back from the settings to the list");
    }

    private static void sliderFollowsTheMouse(ClientGameTestContext context) {
        context.runOnClient(client -> client.gui.setScreen(new ClickGuiScreen(module("ESP"))));
        context.waitTicks(3);
        var before = context.computeOnClient(client -> module("ESP").getNumberSetting("range", -1));
        // The first slider is further down than a small window shows, so the wheel has to bring it in.
        pointAt(context, client -> widgets(client).stream().filter(KeyButton.class::isInstance).findFirst().orElse(null), 0.5);
        for (int turn = 0; turn < 12 && !context.computeOnClient(client -> widgets(client).stream().anyMatch(NumberSlider.class::isInstance)); turn++) {
            context.getInput().scroll(-1);
            context.waitTicks(8);
        }
        context.waitTicks(8);
        pointAt(context, client -> widgets(client).stream().filter(NumberSlider.class::isInstance).findFirst().orElse(null), 1.0);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        double after = context.computeOnClient(client -> module("ESP").getNumberSetting("range", -1));
        double maximum = context.computeOnClient(client -> module("ESP").settings.getSpecs().stream()
                .filter(spec -> spec.getName().equals("range")).findFirst().orElseThrow().getMax());
        require(after > before && after >= maximum * 0.97, "clicking the end of the range slider moved it from " + before + " to " + after);
        context.runOnClient(client -> module("ESP").settings.setSetting("range", before));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        require(context.computeOnClient(client -> client.gui.screen() instanceof ClickGuiScreen menu && menu.opened() == null), "Esc did not lead back from the settings to the list");
    }

    /** From the key button in the module's own settings to a module switching in the world. */
    private static void capturedKeyWorksInTheWorld(ClientGameTestContext context) {
        context.runOnClient(client -> client.gui.setScreen(new ClickGuiScreen(module(MODULE))));
        context.waitTicks(3);
        pointAt(context, client -> widgets(client).stream().filter(KeyButton.class::isInstance).findFirst().orElse(null), 0.5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.takeScreenshot("visual-browser-binding");
        context.getInput().pressKey(InputConstants.KEY_K);
        context.waitTicks(1);
        require(context.computeOnClient(client -> browser(client).opened() == module(MODULE)), "binding a key left the module's settings");
        String stored = context.computeOnClient(client -> String.valueOf(module(MODULE).settings.getSetting("keybind")));
        require(stored.equals("key.keyboard.k"), "pressing K stored " + stored);

        // Esc belongs to the capture while there is one, and to the screen otherwise.
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(1);
        require(context.computeOnClient(client -> browser(client).opened() == module(MODULE)
                && module(MODULE).getChord().key() == InputConstants.KEY_K), "Esc during a capture did more than end it");

        context.runOnClient(client -> client.gui.setScreen(null));
        context.waitTicks(5);
        boolean on = context.computeOnClient(client -> module(MODULE).isToggled());
        context.getInput().holdKeyFor(InputConstants.KEY_K, 3);
        context.waitTicks(3);
        require(context.computeOnClient(client -> module(MODULE).isToggled()) != on, "K did not switch the module it is bound to");

        // The same key as a 26.2 client saved it. This is what an existing player's file holds.
        context.runOnClient(client -> module(MODULE).settings.setSetting("keybind", "75"));
        context.getInput().holdKeyFor(InputConstants.KEY_K, 3);
        context.waitTicks(3);
        require(context.computeOnClient(client -> module(MODULE).isToggled()) == on, "a bind stored as GLFW's number for K no longer answers to K");
        context.runOnClient(client -> module(MODULE).settings.setSetting("keybind", "none"));
    }

    private static void hudWidgetIsDragged(ClientGameTestContext context) {
        context.runOnClient(client -> {
            AgalarHackClient.HUD_LAYOUT.editorOptions().snapping = false;
            client.gui.setScreen(new HudEditorScreen(null));
        });
        context.waitTicks(3);
        int[] before = widget(context);
        double scale = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
        context.getInput().setCursorPos((before[0] + 6) * scale, (before[1] + 5) * scale);
        context.waitTicks(1);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        context.getInput().moveCursor(30 * scale, 20 * scale);
        context.waitTicks(2);
        context.takeScreenshot("visual-browser-hud-editor");
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        int[] after = widget(context);
        require(Math.abs(after[0] - before[0] - 30) <= 1 && Math.abs(after[1] - before[1] - 20) <= 1,
                "dragging Branding by 30, 20 moved it by " + (after[0] - before[0]) + ", " + (after[1] - before[1]));
        context.runOnClient(client -> {
            AgalarHackClient.HUD_LAYOUT.reset("branding");
            AgalarHackClient.HUD_LAYOUT.editorOptions().snapping = true;
        });
    }

    /** The columns: switch, unfold, bind and drag, and the arrangement survives reopening the menu. */
    private static void panelsLayout(ClientGameTestContext context) {
        openLayout(context, Layout.PANELS, PanelsGuiScreen.class);
        java.util.function.Function<Minecraft, Box> line = client -> ((PanelsGuiScreen) client.gui.screen()).lineOf(module("Fullbright"));
        // The panel holds more than it shows in a window this small, so it is scrolled to, as a player would.
        for (int turn = 0; turn < 40 && context.computeOnClient(line::apply) == null; turn++) {
            double scale = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
            Box title = context.computeOnClient(client -> ((PanelsGuiScreen) client.gui.screen()).titleOf(Category.RENDER));
            context.getInput().setCursorPos((title.x() + title.width() / 2.0) * scale, (title.bottom() + 5) * scale);
            context.getInput().scroll(-1);
            context.waitTicks(4);
        }
        boolean on = context.computeOnClient(client -> module("Fullbright").isToggled());
        click(context, line, InputConstants.MOUSE_BUTTON_LEFT);
        require(context.computeOnClient(client -> module("Fullbright").isToggled()) != on, "Panels: a left click did not switch the module");
        click(context, line, InputConstants.MOUSE_BUTTON_LEFT);

        int before = context.computeOnClient(client -> client.gui.screen().children().size());
        click(context, line, InputConstants.MOUSE_BUTTON_RIGHT);
        require(context.computeOnClient(client -> client.gui.screen().children().size()) > before, "Panels: a right click unfolded nothing");
        context.takeScreenshot("visual-browser-panels");

        click(context, line, InputConstants.MOUSE_BUTTON_MIDDLE);
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitTicks(1);
        require(context.computeOnClient(client -> module("Fullbright").getChord().key()) == InputConstants.KEY_J, "Panels: the middle button did not bind the module");
        context.runOnClient(client -> module("Fullbright").settings.setSetting("keybind", "none"));
        click(context, line, InputConstants.MOUSE_BUTTON_RIGHT);

        double scale = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
        java.util.function.Function<Minecraft, Box> title = client -> ((PanelsGuiScreen) client.gui.screen()).titleOf(Category.WORLD);
        Box from = context.computeOnClient(title::apply);
        context.getInput().setCursorPos((from.x() + 30) * scale, (from.y() + 6) * scale);
        context.waitTicks(1);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        context.getInput().moveCursor(-20 * scale, 60 * scale);
        context.waitTicks(1);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        openLayout(context, Layout.PANELS, PanelsGuiScreen.class);
        Box to = context.computeOnClient(title::apply);
        require(Math.abs(to.x() - from.x() + 20) <= 1 && Math.abs(to.y() - from.y() - 60) <= 1, "Panels: dragged from " + from + ", reopened at " + to);
        context.runOnClient(client -> ClientServices.require(MenuService.class).forgetPanels());
    }

    /** Split was a menu of its own once, and a file that still says so opens this. */
    private static void settingsBesideTheList(ClientGameTestContext context) {
        openLayout(context, Layout.parse("split"), ClickGuiScreen.class);
        int[] window = context.computeOnClient(client -> new int[] { client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight() });
        context.runOnClient(client -> { client.getWindow().setWindowed(960, 540); client.resizeGui(); });
        context.waitTicks(5);
        try {
            context.getInput().typeChars("aura");
            context.waitTicks(2);
            pointAt(context, client -> card(client, "Aura"), 0.4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            settingsOpen(context, "Aura");
            // The list stays where it is, and the next module of it is one click away.
            pointAt(context, client -> card(client, "BedAura"), 0.4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            settingsOpen(context, "BedAura");
            context.takeScreenshot("visual-browser-beside");
            boolean on = context.computeOnClient(client -> module("Aura").isToggled());
            pointAt(context, client -> card(client, "Aura"), 0.4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(1);
            require(context.computeOnClient(client -> module("Aura").isToggled()) != on, "a module beside open settings is not switched by a click");
            require(context.computeOnClient(client -> browser(client).opened() == module("BedAura")), "switching a module closed the settings of another");
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(1);
        } finally {
            context.runOnClient(client -> { client.gui.setScreen(null); client.getWindow().setWindowed(window[0], window[1]); client.resizeGui(); });
            context.waitTicks(5);
        }
    }

    /**
     * The errands a menu is opened for, and that each of them takes no more than it says. A step is a click or a key, and
     * typing a word is one.
     */
    private static void whatAPlayerDoes(ClientGameTestContext context) {
        // On without the mouse: the menu key, "fullb", Enter.
        openLayout(context, Layout.WINDOW, ClickGuiScreen.class);
        boolean on = context.computeOnClient(client -> module("Fullbright").isToggled());
        context.getInput().typeChars("fullb");
        context.waitTicks(1);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(1);
        require(context.computeOnClient(client -> module("Fullbright").isToggled()) != on, "Enter did not switch the first thing the search found");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(1);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(1);

        // What is on: one click, and nothing else is in the list.
        context.runOnClient(client -> module("Sprint").setToggled(true, false));
        clickLabel(context, "On");
        require(context.computeOnClient(client -> browser(client).listed().stream().allMatch(Module::isToggled) && browser(client).listed().contains(module("Sprint"))),
                "the list of what is on holds something else");
        // One switched off by mistake is still there to be switched on again.
        pointAt(context, client -> card(client, "Sprint"), 0.4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        require(context.computeOnClient(client -> !module("Sprint").isToggled() && browser(client).listed().contains(module("Sprint"))), "a module vanished under the mouse when it was switched off");
        clickLabel(context, "All");

        // A setting that was changed says so, and one click puts it back.
        context.runOnClient(client -> { module("Aura").settings.setSetting("range", 3.0); client.gui.setScreen(new ClickGuiScreen(module("Aura"))); });
        context.waitTicks(2);
        clickLabel(context, "Reset Range");
        double normal = context.computeOnClient(client -> SettingLabels.number(module("Aura").settings.getSpecIgnoreCase("range").getDefaultValue()));
        require(context.computeOnClient(client -> module("Aura").getNumberSetting("range", -1)) == normal, "the arrow beside a changed setting did not put it back");
        require(context.computeOnClient(client -> widgets(client).stream().noneMatch(widget -> widget.getMessage().getString().equals("Reset Range"))), "a setting that is as it was offers to be put back");

        // From any place to any other in one click, and from the window to the columns and back.
        for (String place : List.of("AutoGrind", "Targets", "Profiles", "Theme", "Modules")) {
            clickLabel(context, place);
            require(context.computeOnClient(client -> client.gui.screen().children().stream().anyMatch(child -> child instanceof TabButton tab && tab.here() && tab.getMessage().getString().equals(place))),
                    "the tab " + place + " did not lead there");
        }
        // It was left with the settings of a module open, and comes back so.
        require(context.computeOnClient(client -> browser(client).opened() == module("Aura")), "the menu did not come back the way it was left");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(1);
        clickLabel(context, "Columns");
        context.waitForScreen(PanelsGuiScreen.class);
        clickLabel(context, "Window");
        context.waitForScreen(ClickGuiScreen.class);
        context.runOnClient(client -> client.gui.setScreen(null));
    }

    private static void settingsOpen(ClientGameTestContext context, String name) {
        context.waitTicks(2);
        String open = context.computeOnClient(client -> client.gui.screen() instanceof ClickGuiScreen menu && menu.opened() != null ? menu.opened().getName() : "nothing");
        require(open.equals(name), "the settings of " + name + " were asked for and " + open + " is open");
    }

    /** Typed for, picked, started, watched and stopped, all with the mouse and keyboard. */
    private static void autoGrindIsStartedAndStopped(ClientGameTestContext context) {
        var grind = ClientServices.require(me.mrhakan.agalarhack.services.GrindExecutor.class);
        context.runOnClient(client -> client.gui.setScreen(new me.mrhakan.agalarhack.ui.GrindScreen(null)));
        context.waitTicks(2);
        context.getInput().typeChars("stone pick");
        context.waitTicks(2);
        clickLabel(context, "Stone pickaxe");
        context.takeScreenshot("visual-browser-grind");
        clickLabel(context, "Start stone pickaxe");
        require(context.computeOnClient(client -> grind.running()), "AutoGrind did not start");
        context.takeScreenshot("visual-browser-grind-plan");
        clickLabel(context, "Pause");
        require(!context.computeOnClient(client -> grind.running()), "AutoGrind did not pause");
        clickLabel(context, "Go on");
        require(context.computeOnClient(client -> grind.running()), "AutoGrind did not go on");
        clickLabel(context, "Stop");
        require(!context.computeOnClient(client -> grind.running()) && grind.state() == me.mrhakan.agalarhack.services.TaskRunner.State.IDLE, "AutoGrind did not stop");
        context.runOnClient(client -> client.gui.setScreen(null));
    }

    private static void clickLabel(ClientGameTestContext context, String label) {
        require(context.computeOnClient(client -> widgets(client).stream().anyMatch(widget -> widget.getMessage().getString().equals(label))), "nothing called " + label + " is on the screen");
        pointAt(context, client -> widgets(client).stream().filter(widget -> widget.getMessage().getString().equals(label)).findFirst().orElse(null), 0.5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    /** Chosen, closed, and opened with the menu key like a player would. */
    private static void openLayout(ClientGameTestContext context, Layout layout, Class<? extends net.minecraft.client.gui.screens.Screen> screen) {
        context.runOnClient(client -> {
            ClientServices.require(MenuService.class).choose(layout);
            client.gui.setScreen(null);
        });
        context.waitTicks(3);
        context.getInput().pressKey(InputConstants.KEY_RSHIFT);
        context.waitForScreen(screen);
        context.waitTicks(2);
    }

    private static void click(ClientGameTestContext context, java.util.function.Function<Minecraft, Box> box, int button) {
        double[] spot = context.computeOnClient(client -> {
            Box at = box.apply(client);
            double scale = client.getWindow().getGuiScale();
            return at == null ? null : new double[] {(at.x() + at.width() / 2.0) * scale, (at.y() + at.height() / 2.0) * scale};
        });
        require(spot != null, "the line to click is not on the screen");
        context.getInput().setCursorPos(spot[0], spot[1]);
        context.waitTicks(1);
        context.getInput().pressMouse(button);
        context.waitTicks(2);
    }

    /** Minecraft reports no key mappings while a screen is open, so each screen has to ask. */
    private static void menuKeyClosesFromAnyScreen(ClientGameTestContext context) {
        context.runOnClient(client -> client.gui.setScreen(new ClickGuiScreen(module(MODULE))));
        context.waitTicks(2);
        context.getInput().pressKey(InputConstants.KEY_RSHIFT);
        context.waitTicks(3);
        String open = context.computeOnClient(client -> client.gui.screen() == null ? "" : client.gui.screen().getClass().getSimpleName());
        require(open.isEmpty(), "the menu key left " + open + " open");

        // What the menu looks like in use, over a world, for the person reviewing the frames.
        context.runOnClient(client -> {
            for (String name : List.of(MODULE, "Aura", "Sprint", "AutoTotem", "ESP", "Fullbright")) module(name).setToggled(true, false);
            client.gui.setScreen(new ClickGuiScreen());
        });
        context.waitTicks(20);
        context.takeScreenshot("visual-browser-world");
        context.runOnClient(client -> client.gui.setScreen(null));
        context.waitTicks(20);
        context.takeScreenshot("visual-browser-hud");
        context.runOnClient(client -> {
            for (String name : List.of(MODULE, "Aura", "Sprint", "AutoTotem", "ESP", "Fullbright")) module(name).setToggled(false, false);
        });
    }

    // ---------------------------------------------------------------- helpers

    private interface Finder { AbstractWidget find(Minecraft client); }

    private static void pointAt(ClientGameTestContext context, Finder finder, double across) {
        double[] spot = context.computeOnClient(client -> {
            AbstractWidget widget = finder.find(client);
            if (widget == null) return null;
            double scale = client.getWindow().getGuiScale();
            return new double[] {(widget.getX() + (widget.getWidth() - 1) * across) * scale, (widget.getY() + widget.getHeight() / 2.0) * scale};
        });
        require(spot != null, "the widget to click is not on the screen");
        context.getInput().setCursorPos(spot[0], spot[1]);
        context.waitTicks(2);
    }

    private static List<AbstractWidget> widgets(Minecraft client) {
        List<AbstractWidget> widgets = new ArrayList<>();
        for (var child : client.gui.screen().children()) if (child instanceof AbstractWidget widget && widget.isVisible()) widgets.add(widget);
        return widgets;
    }

    private static AbstractWidget card(Minecraft client, String name) {
        return widgets(client).stream().filter(widget -> widget instanceof ModuleRow card && card.module().getName().equals(name))
                .findFirst().orElse(null);
    }

    private static int[] widget(ClientGameTestContext context) {
        return context.computeOnClient(client -> new int[] {
                AgalarHackClient.HUD_LAYOUT.resolveX("branding", client.getWindow().getGuiScaledWidth(), 0),
                AgalarHackClient.HUD_LAYOUT.resolveY("branding", client.getWindow().getGuiScaledHeight(), 0)});
    }

    private static ClickGuiScreen browser(Minecraft client) { return (ClickGuiScreen) client.gui.screen(); }

    private static Module module(String name) { return AgalarHackClient.moduleManager.getModule(name); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError("Module browser: " + message);
    }
}
