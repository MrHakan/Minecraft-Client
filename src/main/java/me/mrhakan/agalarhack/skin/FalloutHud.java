package me.mrhakan.agalarhack.skin;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The HUD of the FALLOUT style. */
final class FalloutHud extends HudDrawing {
    static final FalloutHud INSTANCE = new FalloutHud();

    private FalloutHud() { }

    @Override public void hotbar(GuiGraphicsExtractor g) { }
    @Override public void health(GuiGraphicsExtractor g) { }
    @Override public void armor(GuiGraphicsExtractor g) { }
    @Override public void food(GuiGraphicsExtractor g) { }
    @Override public void air(GuiGraphicsExtractor g) { }
    @Override public void mount(GuiGraphicsExtractor g) { }
    @Override public void level(GuiGraphicsExtractor g) { }
    @Override public void heldItem(GuiGraphicsExtractor g) { }
}
