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
import me.mrhakan.agalarhack.ui.ClickGuiScreen;
import me.mrhakan.agalarhack.ui.GrindScreen;
import me.mrhakan.agalarhack.ui.HudEditorScreen;
import me.mrhakan.agalarhack.ui.PanelsGuiScreen;
import me.mrhakan.agalarhack.ui.ProfileScreen;
import me.mrhakan.agalarhack.ui.TargetPolicyScreen;
import me.mrhakan.agalarhack.ui.ThemeScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;

/** Pictures of the whole interface in use, for looking at it. */
public final class InterfaceTourGameTest implements FabricClientGameTest {
    /** What somebody who plays with this client has on. */
    static final List<String> USUAL = List.of("Sprint", "AutoTool", "AutoEat", "AutoTotem", "AutoArmor", "Fullbright", "ESP", "Nametags", "Coordinates",
            "Durability", "EffectTimers", "TargetHUD", "ModuleList", "Notifications", "Step", "NoFall", "Velocity", "Radar", "Keystrokes", "AutoReconnect");

    private record Size(int width, int height, int scale) {
        String slug() { return width / scale + "x" + height / scale; }
    }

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
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.runOnClient(client -> { for (String name : USUAL) module(name).setToggled(true, false); });
            for (String look : looks) {
                if (!only.getFirst().isEmpty() && !only.contains(look)) continue;
                context.runOnClient(client -> { themes.preview(themes.preset(look)); themes.save(); });
                context.waitTicks(5);
                context.waitFor(client -> !(client.gui.overlay() instanceof LoadingOverlay), 1200);
                List<Size> sizes = look.equals(ThemeService.DEFAULT) ? List.of(new Size(1280, 720, 2), new Size(1280, 960, 4), new Size(960, 540, 2), new Size(1280, 720, 1))
                        : List.of(new Size(960, 540, 2), new Size(1280, 960, 4));
                for (Size size : sizes) {
                    context.runOnClient(client -> {
                        client.gui.setScreen(null);
                        client.getWindow().setWindowed(size.width(), size.height());
                        client.options.guiScale().set(size.scale());
                        client.resizeGui();
                    });
                    context.waitTicks(10);
                    screens.forEach((name, screen) -> {
                        context.runOnClient(client -> client.gui.setScreen(screen.apply(client)));
                        context.waitTicks(8);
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
    }

    private static Module module(String name) {
        Module module = AgalarHackClient.moduleManager.getModule(name);
        if (module == null) throw new AssertionError("no module " + name);
        return module;
    }
}
