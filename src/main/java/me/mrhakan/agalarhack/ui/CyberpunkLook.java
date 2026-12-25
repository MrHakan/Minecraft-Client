package me.mrhakan.agalarhack.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The client in the CYBERPUNK 2077 style. The pieces are in {@link CyberpunkStyle}. */
final class CyberpunkLook implements Look {
    static final CyberpunkLook INSTANCE = new CyberpunkLook();

    private CyberpunkLook() { }

    @Override public void colours() { }
    @Override public int hovered(int fill) { return ClientUiTheme.mix(fill, ClientUiTheme.ACCENT, 0.2); }
    @Override public boolean hoverWins() { return false; }

    @Override
    public void surface(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark) {
        g.fill(x, y, x + width, y + height, fill);
        g.outline(x, y, width, height, mark != 0 ? mark : ClientUiTheme.BORDER);
    }

    @Override public void window(GuiGraphicsExtractor g, Box box) { surface(g, box.x(), box.y(), box.width(), box.height(), ClientUiTheme.BACKGROUND, 0); }

    @Override
    public void veil(GuiGraphicsExtractor g, int width, int height) {
        if (Minecraft.getInstance().level != null) CyberpunkStyle.PAUSED.draw(g, width, height, true);
    }

    @Override
    public void sign(GuiGraphicsExtractor g, int cx, int cy, int size, int colour) { g.fill(cx - size, cy - size, cx + size + 1, cy + size + 1, colour); }

    @Override public String label(String text) { return text; }
    @Override public String translated(String text) { return text; }

    @Override
    public void title(GuiGraphicsExtractor g, Font font, String words, int x, int middle, int emblem) {
        sign(g, x + 6, middle, 4, emblem);
        g.text(font, words, x + 19, middle - 4, ClientUiTheme.HEADING, false);
    }

    @Override
    public void section(GuiGraphicsExtractor g, Font font, String words, int x, int y, int right) { g.text(font, words, x + 1, y, ClientUiTheme.MARKING, false); }

    @Override public void line(GuiGraphicsExtractor g, int x, int y, int width, int height, int alpha) { }

    @Override
    public void brand(GuiGraphicsExtractor g, Font font, String name, String version, int x, int y, int height) {
        g.text(font, name + " " + version, x + 1, y + 1, ClientUiTheme.ACCENT, true);
    }
}
