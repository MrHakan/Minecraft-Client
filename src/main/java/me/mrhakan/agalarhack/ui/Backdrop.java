package me.mrhakan.agalarhack.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** A picture as wide as sixteen is to nine that fills the screen behind a menu. */
public record Backdrop(Identifier texture) {
    public static Backdrop of(String style, String name) {
        return new Backdrop(Identifier.fromNamespaceAndPath("agalarhack", "textures/" + style + "/" + name + ".png"));
    }

    /** Cuts off what is too much for the shape of the screen, and lets the rest follow the mouse a little unless it is to be still. */
    public void draw(GuiGraphicsExtractor g, int width, int height, boolean still) {
        double wide = 16 / 9.0, shape = width / (double) Math.max(1, height);
        // The middle of the picture that has the shape of the screen, a little closer than it would have to be.
        double across = 0.97 * Math.min(1, shape / wide), down = 0.97 * Math.min(1, wide / shape);
        double leanX = still ? 0 : Math.clamp(g.mouseX() / (double) Math.max(1, width) - 0.5, -0.5, 0.5) * 0.02;
        double leanY = still ? 0 : Math.clamp(g.mouseY() / (double) Math.max(1, height) - 0.5, -0.5, 0.5) * 0.02;
        double left = 0.5 - across / 2 + leanX, top = 0.5 - down / 2 + leanY;
        g.blit(texture, 0, 0, width, height, (float) left, (float) (left + across), (float) top, (float) (top + down));
    }
}
