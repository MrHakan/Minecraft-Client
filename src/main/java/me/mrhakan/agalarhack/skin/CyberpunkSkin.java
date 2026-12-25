package me.mrhakan.agalarhack.skin;

import java.util.List;
import me.mrhakan.agalarhack.ui.Backdrop;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientScreen;
import me.mrhakan.agalarhack.ui.CyberpunkStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/** Minecraft in the CYBERPUNK 2077 style. */
final class CyberpunkSkin implements Skin {
    static final CyberpunkSkin INSTANCE = new CyberpunkSkin();

    private CyberpunkSkin() { }

    @Override public String folder() { return "cyberpunk"; }
    @Override public String title() { return "CYBERPUNK 2077"; }
    @Override public Recolour paint() { return Recolour.GLASS; }
    @Override public HudParts hud() { return CyberpunkHud.INSTANCE; }
    @Override public int ink(int colour) { return colour; }
    @Override public float askew(AbstractWidget widget, boolean ours) { return 0; }
    @Override public Component label(AbstractWidget widget, Component message, boolean lit) { return message; }
    @Override public void ground(GuiGraphicsExtractor g, StringWidget text, Screen screen) { }

    @Override
    public void backdrop(GuiGraphicsExtractor g, Screen screen, boolean still) {
        Backdrop picture = screen instanceof TitleScreen ? CyberpunkStyle.TITLE : screen instanceof ClientScreen || screen.getClass().getName().contains(".options.") ? CyberpunkStyle.SETTINGS : CyberpunkStyle.WORLDS;
        picture.draw(g, screen.width, screen.height, still);
    }

    @Override public void veil(GuiGraphicsExtractor g, Screen screen) { CyberpunkStyle.PAUSED.draw(g, screen.width, screen.height, true); }
    @Override public void stamp(GuiGraphicsExtractor g, Screen screen, String name, List<Box> taken) { }
}
