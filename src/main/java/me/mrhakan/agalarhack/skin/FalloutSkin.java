package me.mrhakan.agalarhack.skin;

import java.util.List;
import me.mrhakan.agalarhack.ui.Backdrop;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientScreen;
import me.mrhakan.agalarhack.ui.FalloutStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/** Minecraft in the FALLOUT style. */
final class FalloutSkin implements Skin {
    static final FalloutSkin INSTANCE = new FalloutSkin();

    private FalloutSkin() { }

    @Override public String folder() { return "fallout"; }
    @Override public String title() { return "FALLOUT"; }
    @Override public Recolour paint() { return Recolour.GLASS; }
    @Override public HudParts hud() { return FalloutHud.INSTANCE; }
    @Override public int ink(int colour) { return colour; }
    @Override public float askew(AbstractWidget widget, boolean ours) { return 0; }
    @Override public Component label(AbstractWidget widget, Component message, boolean lit) { return message; }
    @Override public void ground(GuiGraphicsExtractor g, StringWidget text, Screen screen) { }

    @Override
    public void backdrop(GuiGraphicsExtractor g, Screen screen, boolean still) {
        Backdrop picture = screen instanceof TitleScreen ? FalloutStyle.TITLE : screen instanceof ClientScreen || screen.getClass().getName().contains(".options.") ? FalloutStyle.SETTINGS : FalloutStyle.WORLDS;
        picture.draw(g, screen.width, screen.height, still);
    }

    @Override public void veil(GuiGraphicsExtractor g, Screen screen) { FalloutStyle.PAUSED.draw(g, screen.width, screen.height, true); }
    @Override public void stamp(GuiGraphicsExtractor g, Screen screen, String name, List<Box> taken) { }
}
