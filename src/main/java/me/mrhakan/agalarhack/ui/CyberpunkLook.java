package me.mrhakan.agalarhack.ui;

import java.util.Locale;
import me.mrhakan.agalarhack.services.ContrastRules;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.CyberpunkStyle.Piece;
import me.mrhakan.agalarhack.ui.components.UiMotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The client in thin red frames and solid cyan. The pieces are in {@link CyberpunkStyle}. */
final class CyberpunkLook implements Look {
    static final CyberpunkLook INSTANCE = new CyberpunkLook();
    /** From here on a shape is a line of a list and has a strip on its left, and above that one a window. */
    private static final int WIDE = 110, TALL = 16, PANE = 60;

    private String titled = "";
    private long titledAt, drawnAt;

    private CyberpunkLook() { }

    /** What is written quietly is red here, and so is everything that is only there to hold things together. */
    @Override
    public void colours() {
        ClientUiTheme.PANEL_HOVER = hovered(ClientUiTheme.PANEL);
        ClientUiTheme.HOT_MUTED = ClientUiTheme.mix(ClientUiTheme.MUTED, 0xFFFFFFFF, 0.35);
        ClientUiTheme.FIELD = ClientUiTheme.mix(ClientUiTheme.BACKGROUND, 0xFF000000, 0.4);
        ClientUiTheme.SIDEBAR = ClientUiTheme.mix(ClientUiTheme.BACKGROUND, 0xFF000000, 0.22);
        ClientUiTheme.BORDER = ClientUiTheme.mix(ClientUiTheme.PANEL | 0xFF000000, ClientUiTheme.MUTED, 0.46);
        if (ContrastRules.isReadable(CyberpunkStyle.YELLOW, ClientUiTheme.PANEL, ContrastRules.MINIMUM_RATIO)) ClientUiTheme.WARNING = CyberpunkStyle.YELLOW;
    }

    @Override public int hovered(int fill) { return ClientUiTheme.mix(fill, ClientUiTheme.MUTED, 0.27); }
    @Override public boolean hoverWins() { return false; }

    @Override
    public void surface(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark) {
        if (height > PANE) {
            pane(g, x, y, width, height, fill, mark != 0 ? mark : ClientUiTheme.BORDER);
            return;
        }
        boolean solid = (fill & 0xFFFFFF) == (ClientUiTheme.ACCENT & 0xFFFFFF);
        if (mark != 0 && height > 9) CyberpunkStyle.glow(g, x, y, width, height, ClientUiTheme.withAlpha(mark, solid ? 0x70 : 0x48));
        CyberpunkStyle.draw(g, Piece.PLATE, x, y, width, height, fill);
        CyberpunkStyle.draw(g, Piece.EDGE, x, y, width, height, mark != 0 ? mark : solid ? ClientUiTheme.ACCENT : ClientUiTheme.BORDER);
        if (!solid && width >= WIDE && height >= TALL) g.fill(x, y, x + 2, y + height, mark != 0 ? mark : ClientUiTheme.mix(ClientUiTheme.BORDER, ClientUiTheme.MUTED, 0.5));
    }

    @Override
    public void row(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark) {
        CyberpunkStyle.draw(g, Piece.PLATE, x, y, width, height, fill);
        g.fill(x, y, x + 2, y + height, mark != 0 ? mark : ClientUiTheme.MUTED);
    }

    /** A large box: dark, with red coming in from above. */
    private static void pane(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int edge) {
        CyberpunkStyle.draw(g, Piece.PANE, x, y, width, height, fill);
        CyberpunkStyle.draw(g, Piece.SHEEN, x + 1, y + 1, width - 2, Math.min(150, height * 3 / 5), ClientUiTheme.withAlpha(ClientUiTheme.MUTED, 0x2A));
        CyberpunkStyle.draw(g, Piece.PANE_EDGE, x, y, width, height, edge);
    }

    /** With the thick strip down the left that every box of that game has which says something. */
    @Override
    public void window(GuiGraphicsExtractor g, Box box) {
        int x = box.x() - 3, y = box.y() - 3, height = box.height() + 6, red = ClientUiTheme.ASIDE;
        CyberpunkStyle.glow(g, x, y, box.width() + 6, height, ClientUiTheme.withAlpha(red, 0x3C));
        pane(g, x, y, box.width() + 6, height, ClientUiTheme.withAlpha(ClientUiTheme.BACKGROUND, 0xF6), ClientUiTheme.mix(ClientUiTheme.BORDER, red, 0.35));
        // Where windows stand side by side there is no room for it, nor for the small print under them.
        boolean narrow = box.width() < 200;
        g.fill(x - (narrow ? 0 : 5), y + 4, x + (narrow ? 2 : 0), y + height, ClientUiTheme.mix(ClientUiTheme.BACKGROUND | 0xFF000000, red, 0.78));
        if (!narrow && box.bottom() + 19 < g.guiHeight()) CyberpunkStyle.draw(g, Piece.PRINT, box.right() - 74, box.bottom() + 5, 64, 14, ClientUiTheme.withAlpha(red, 0x90));
    }

    @Override
    public void veil(GuiGraphicsExtractor g, int width, int height) {
        if (Minecraft.getInstance().level != null) CyberpunkStyle.PAUSED.draw(g, width, height, true);
    }

    @Override
    public void sign(GuiGraphicsExtractor g, int cx, int cy, int size, int colour) {
        CyberpunkStyle.draw(g, Piece.BLOCK, cx - size, cy - size, size * 2 + 1, size * 2 + 1, colour);
    }

    @Override public String label(String text) { return text.toUpperCase(Locale.ROOT); }
    @Override public String translated(String text) { return Translations.capitals(text); }

    /** It jumps once when a window opens, and never again while it is open. */
    @Override
    public void title(GuiGraphicsExtractor g, Font font, String words, int x, int middle, int emblem) {
        long now = UiMotion.now();
        if (now - drawnAt > 400 || !words.equals(titled)) titledAt = now;
        titled = words;
        drawnAt = now;
        CyberpunkStyle.draw(g, Piece.CURSOR, x, middle - 6, 13, 13, emblem);
        CyberpunkStyle.torn(g, font, words, x + 19, middle - 4, ClientUiTheme.HEADING, UiMotion.duration() == 0 ? 0 : CyberpunkStyle.jump(now - titledAt));
        CyberpunkStyle.draw(g, Piece.RULE, x, middle + 7, Math.max(170, font.width(words) + 80), 5, ClientUiTheme.ASIDE);
    }

    @Override
    public void section(GuiGraphicsExtractor g, Font font, String words, int x, int y, int right) {
        CyberpunkStyle.draw(g, Piece.TRIANGLE, x, y - 1, 7, 9, ClientUiTheme.MARKING);
        g.text(font, words, x + 11, y, ClientUiTheme.ASIDE, false);
        CyberpunkStyle.draw(g, Piece.RULE, x, y + 10, right - x, 5, CyberpunkStyle.thin(ClientUiTheme.MARKING, 0.75));
    }

    @Override
    public void line(GuiGraphicsExtractor g, int x, int y, int width, int height, int alpha) {
        CyberpunkStyle.draw(g, Piece.PLATE, x, y, width, height, ClientUiTheme.withAlpha(ClientUiTheme.FIELD, 0xA8 * alpha / 255));
        g.fill(x, y, x + 1, y + height, ClientUiTheme.withAlpha(ClientUiTheme.MUTED, 0xC0 * alpha / 255));
    }

    /** The one thing on the screen that is yellow all the time. */
    @Override
    public void brand(GuiGraphicsExtractor g, Font font, String name, String version, int x, int y, int height) {
        String loud = label(name);
        int width = font.width(loud) + 11;
        CyberpunkStyle.draw(g, Piece.PLATE, x + width - 5, y - 1, font.width(version) + 13, height + 1, ClientUiTheme.withAlpha(ClientUiTheme.FIELD, 0xC0));
        CyberpunkStyle.answer(g, x - 1, y - 1, width, height + 1, ClientUiTheme.WARNING, 255);
        g.text(font, loud, x + 3, y + 1, CyberpunkStyle.NIGHT, false);
        g.text(font, version, x + width + 1, y + 1, ClientUiTheme.ACCENT, false);
    }
}
