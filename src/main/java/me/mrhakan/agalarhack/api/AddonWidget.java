package me.mrhakan.agalarhack.api;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Something of an addon's own on the HUD. It can be moved, hidden and put in front or behind in the
 * HUD editor like every other widget, and where the player puts it is saved.
 */
public interface AddonWidget {
    /** Lower-case letters, digits, {@code _} and {@code -}. The addon's id is put in front of it. */
    String id();

    /** What the HUD editor calls it. */
    String title();

    /** Asked for every frame, so it may change with what there is to show. */
    int width();
    int height();

    /** Draws it, with its top left corner at 0, 0. */
    void render(GuiGraphicsExtractor graphics);
}
