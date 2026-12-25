package me.mrhakan.agalarhack.skin;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The HUD of the CYBERPUNK 2077 style. */
final class CyberpunkHud extends HudDrawing {
    static final CyberpunkHud INSTANCE = new CyberpunkHud();

    private CyberpunkHud() { }

    @Override public void hotbar(GuiGraphicsExtractor g) { }
    @Override public void health(GuiGraphicsExtractor g) { }
    @Override public void armor(GuiGraphicsExtractor g) { }
    @Override public void food(GuiGraphicsExtractor g) { }
    @Override public void air(GuiGraphicsExtractor g) { }
    @Override public void mount(GuiGraphicsExtractor g) { }
    @Override public void level(GuiGraphicsExtractor g) { }
    @Override public void heldItem(GuiGraphicsExtractor g) { }
}
