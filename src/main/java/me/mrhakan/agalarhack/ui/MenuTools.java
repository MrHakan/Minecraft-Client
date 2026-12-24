package me.mrhakan.agalarhack.ui;

import java.util.List;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.MenuService;
import me.mrhakan.agalarhack.services.Translations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** The other screens every module menu leads to, in the order they are offered. */
public final class MenuTools {
    public record Tool(String title, Runnable open) { }

    private MenuTools() { }

    public static List<Tool> from(Screen menu) {
        return List.of(tool("gui.grind", "AutoGrind", new Opener(() -> new GrindScreen(menu))),
                tool("gui.targets", "Targets", new Opener(() -> new TargetPolicyScreen(menu))),
                tool("gui.hud", "HUD", new Opener(() -> new HudEditorScreen(menu))),
                tool("gui.profiles", "Profiles", new Opener(() -> new ProfileScreen(menu))),
                tool("gui.themes", "Theme", new Opener(() -> new ThemeScreen(menu))),
                tool("gui.layout", "Layout", new Opener(() -> new LayoutScreen(menu))));
    }

    /** Opens the player's menu, whichever it is. */
    public static Screen menu() { return ClientServices.require(MenuService.class).open(); }

    private static Tool tool(String key, String title, Opener opener) { return new Tool(Translations.string(key, title), opener); }

    private record Opener(java.util.function.Supplier<Screen> screen) implements Runnable {
        @Override public void run() { Minecraft.getInstance().gui.setScreen(screen.get()); }
    }
}
