package me.mrhakan.agalarhack.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.MenuService;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.components.TabButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/** The places of the menu, which stand in the same order along the top of every one of them. */
public final class MenuTools {
    /** The height of the tabs, and what lies left and right of them. */
    public static final int TABS = 21, EDGE = 8;

    public enum Place {
        MODULES("gui.modules", "Modules", "Everything this client can do, and what is on", null),
        GRIND("gui.grind", "AutoGrind", "Sends the client to gather, craft and build by itself", GrindScreen::new),
        TARGETS("gui.targets", "Targets", "Whom every module may go for", TargetPolicyScreen::new),
        HUD("gui.hud", "HUD", "Where things stand on the screen while you play", HudEditorScreen::new),
        PROFILES("gui.profiles", "Profiles", "Keeps all of this under a name, to come back to", ProfileScreen::new),
        THEME("gui.themes", "Theme", "How the client looks, and Minecraft with it", ThemeScreen::new);

        private final String key, title, help;
        private final Function<Screen, Screen> open;

        Place(String key, String title, String help, Function<Screen, Screen> open) {
            this.key = key;
            this.title = title;
            this.help = help;
            this.open = open;
        }

        public String title() { return Translations.string(key, title); }
    }

    private MenuTools() { }

    /** Opens the player's menu, whichever it is. */
    public static Screen menu() { return ClientServices.require(MenuService.class).open(); }

    /**
     * Lays the tabs out from left to right. Where there is little room the space between them gives way first.
     *
     * @param menu the module menu this was reached from, to go back to as it was left, or null
     */
    public static void tabs(int x, int y, int room, Place here, Screen menu, Consumer<AbstractWidget> add) {
        Place[] places = Place.values();
        List<String> titles = new ArrayList<>();
        int needed = 0;
        for (Place place : places) {
            titles.add(place.title());
            needed += TabButton.labelWidth(titles.getLast());
        }
        int between = Math.clamp((room - needed) / places.length, 2, 18);
        for (int i = 0; i < places.length; i++) {
            Place place = places[i];
            // Capitals that do not fit are written small, which TabButton does by itself.
            int width = Math.min(TabButton.labelWidth(titles.get(i)) + between, i == places.length - 1 ? room : room - 1);
            if (needed + between * places.length > room) width = (int) ((long) width * room / (needed + between * places.length));
            add.accept(new TabButton(x, y, width, TABS - 4, titles.get(i), place.help, place == here, () -> go(place, menu)));
            x += width;
        }
    }

    private static void go(Place place, Screen menu) {
        Screen back = menu != null ? menu : menu();
        Minecraft.getInstance().gui.setScreen(place.open == null ? back : place.open.apply(back));
    }
}
