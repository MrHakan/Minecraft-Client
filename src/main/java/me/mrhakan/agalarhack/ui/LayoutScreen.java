package me.mrhakan.agalarhack.ui;

import me.mrhakan.agalarhack.config.MenuCodec.Layout;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.MenuService;
import me.mrhakan.agalarhack.ui.components.LayoutTile;
import me.mrhakan.agalarhack.ui.components.UiButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Chooses which module menu opens, and opens it. */
public final class LayoutScreen extends WindowScreen {
    private static final int TILE_HEIGHT = 84;
    private final MenuService menus = ClientServices.require(MenuService.class);

    public LayoutScreen(Screen parent) { super(parent, "Menu layout", 400, 200); }

    @Override protected int bannerHeight() { return TILE_HEIGHT + 16; }

    @Override
    protected void drawBanner(GuiGraphicsExtractor g, Box banner) {
        g.text(font, ClientUiTheme.truncate(font, menus.layout().description, banner.width()), banner.x(),
                banner.y() + TILE_HEIGHT + 5, ClientUiTheme.MUTED, false);
    }

    @Override
    protected void build() {
        Layout[] layouts = Layout.values();
        int room = window.width() - PAD * 2, tile = (room - (layouts.length - 1) * 5) / layouts.length;
        for (int i = 0; i < layouts.length; i++) {
            Layout layout = layouts[i];
            fixed(new LayoutTile(window.x() + PAD + i * (tile + 5), window.y() + HEADER, tile, TILE_HEIGHT, layout,
                    () -> menus.layout() == layout, () -> choose(layout)));
        }
        action(UiButton.plain("Tidy panels", () -> {
            menus.forgetPanels();
            say("Panels are back in rows", true);
        }).tooltip("Put the panels of the Panels layout back where they started"));
    }

    private void choose(Layout layout) {
        menus.choose(layout);
        minecraft.gui.setScreen(menus.open());
    }

    /** Back to the menu as it is now chosen, not to the one this was opened from. */
    @Override
    public void onClose() {
        if (parent == null) super.onClose();
        else minecraft.gui.setScreen(menus.open());
    }
}
