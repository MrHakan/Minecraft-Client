package me.mrhakan.agalarhack.services;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.config.BoundedJsonFile;
import me.mrhakan.agalarhack.config.MenuCodec;
import me.mrhakan.agalarhack.config.MenuCodec.Layout;
import me.mrhakan.agalarhack.config.MenuCodec.Menu;
import me.mrhakan.agalarhack.config.MenuCodec.Panel;
import me.mrhakan.agalarhack.ui.ClickGuiScreen;
import me.mrhakan.agalarhack.ui.PanelsGuiScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

/** Remembers which menu opens and where its panels are. */
public final class MenuService {
    private final BoundedJsonFile<Menu> file = new BoundedJsonFile<>(
            FabricLoader.getInstance().getConfigDir().resolve("agalarhack-menu.json"), MenuCodec.MAX_BYTES, MenuCodec::decode, MenuCodec::encode);
    private Menu menu = MenuCodec.defaults();

    public void load() {
        try {
            file.load().ifPresent(value -> menu = value);
        } catch (IOException failure) {
            AgalarHackClient.LOGGER.warn("Menu layout preserved; saving disabled until successful reload", failure);
        }
    }

    public Layout layout() { return menu.layout(); }

    /** Keeps a layout and opens it. */
    public Screen choose(Layout layout) {
        save(new Menu(layout, menu.panels()));
        return open();
    }

    public boolean arranged() { return !menu.panels().isEmpty(); }

    public Panel panel(String category) { return menu.panels().get(category); }

    public void place(String category, Panel panel) {
        Map<String, Panel> panels = new LinkedHashMap<>(menu.panels());
        panels.put(category, panel);
        save(new Menu(menu.layout(), panels));
    }

    public void forgetPanels() { save(new Menu(menu.layout(), Map.of())); }

    private void save(Menu value) {
        menu = value;
        try {
            file.save(value);
        } catch (IOException failure) {
            AgalarHackClient.LOGGER.error("Could not save the menu layout", failure);
        }
    }

    /** The menu the player chose. */
    public Screen open() {
        return switch (layout()) {
            case WINDOW -> new ClickGuiScreen();
            case PANELS -> new PanelsGuiScreen();
        };
    }
}
