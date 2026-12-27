package me.mrhakan.agalarhack.ui;

import me.mrhakan.agalarhack.ui.EldenStyle.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The client in dark glass and thin gold. The pieces are in {@link EldenStyle}. */
final class EldenLook implements Look {
    static final EldenLook INSTANCE = new EldenLook();
    /** From here on a shape is a row of a list, which has no frame but a line under it. */
    private static final int WIDE = 150, TALL = 21;

    private EldenLook() { }

    @Override
    public void colours() {
        ClientUiTheme.PANEL_HOVER = ClientUiTheme.mix(ClientUiTheme.PANEL, ClientUiTheme.ACCENT, 0.16);
        ClientUiTheme.HOT_MUTED = ClientUiTheme.mix(ClientUiTheme.MUTED, ClientUiTheme.TEXT, 0.4);
        ClientUiTheme.FIELD = ClientUiTheme.mix(ClientUiTheme.BACKGROUND, 0xFF000000, 0.45);
        ClientUiTheme.BORDER = ClientUiTheme.mix(ClientUiTheme.PANEL | 0xFF000000, ClientUiTheme.ACCENT, 0.36);
    }

    @Override public int hovered(int fill) { return ClientUiTheme.mix(fill, ClientUiTheme.ACCENT, 0.22); }
    @Override public boolean hoverWins() { return false; }

    @Override
    public void surface(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark) {
        boolean bright = (fill & 0xFFFFFF) == (ClientUiTheme.ACCENT & 0xFFFFFF);
        if (height > 60) {
            EldenStyle.framed(g, x, y, width, height, fill, EldenStyle.thin(mark != 0 ? mark : ClientUiTheme.BORDER, mark != 0 ? 1 : 0.7));
            if (mark != 0) EldenStyle.draw(g, Piece.HALO, x, y, width, height, ClientUiTheme.withAlpha(mark, 0x34));
            return;
        }
        if (width >= WIDE && height >= TALL) {
            // A row is dark glass that fades out to both sides. What is chosen lights up from the middle.
            EldenStyle.draw(g, Piece.BAND, x, y, width, height, EldenStyle.thin(fill, 0.72));
            if (mark != 0) EldenStyle.draw(g, Piece.GLOW, x, y, width, height, ClientUiTheme.withAlpha(mark, 0xB0));
            else EldenStyle.draw(g, Piece.HAIRLINE, x, y + height - 1, width, 2, ClientUiTheme.withAlpha(ClientUiTheme.ACCENT, 0x60));
            return;
        }
        EldenStyle.framed(g, x, y, width, height, bright ? ClientUiTheme.mix(ClientUiTheme.PANEL | 0xFF000000, fill, 0.55) : fill, mark != 0 ? mark : bright ? ClientUiTheme.ACCENT : EldenStyle.thin(ClientUiTheme.BORDER, 0.9));
        if (mark != 0 && height > 9) EldenStyle.draw(g, Piece.GLOW, x, y, width, height, ClientUiTheme.withAlpha(mark, 0x70));
    }

    @Override
    public void row(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark) {
        EldenStyle.draw(g, Piece.BAND, x, y, width, height, EldenStyle.thin(fill, 0.8));
        EldenStyle.draw(g, mark != 0 ? Piece.GLOW : Piece.HAIRLINE, x, mark != 0 ? y : y + height - 1, width, mark != 0 ? height : 2, ClientUiTheme.withAlpha(ClientUiTheme.ACCENT, mark != 0 ? 0x48 : 0x90));
    }

    @Override
    public void window(GuiGraphicsExtractor g, Box box) {
        EldenStyle.draw(g, Piece.PANE, box.x() - 9, box.y() - 9, box.width() + 18, box.height() + 18, ClientUiTheme.withAlpha(ClientUiTheme.BACKGROUND, 0xEE));
        EldenStyle.draw(g, Piece.HAIRLINE, box.x() - 6, box.y() - 2, box.width() + 12, 2, ClientUiTheme.ACCENT);
        EldenStyle.draw(g, Piece.HAIRLINE, box.x() - 6, box.bottom(), box.width() + 12, 2, ClientUiTheme.ACCENT);
    }

    @Override
    public void veil(GuiGraphicsExtractor g, int width, int height) {
        if (Minecraft.getInstance().level != null) EldenStyle.PAUSED.draw(g, width, height, true);
    }

    @Override
    public void sign(GuiGraphicsExtractor g, int cx, int cy, int size, int colour) {
        EldenStyle.draw(g, Piece.DIAMOND, cx - size, cy - size, size * 2 + 1, size * 2 + 1, colour);
    }

    @Override public String label(String text) { return text; }
    @Override public String translated(String text) { return text; }

    @Override
    public void title(GuiGraphicsExtractor g, Font font, String words, int x, int middle, int emblem) {
        EldenStyle.draw(g, Piece.EMBLEM, x - 3, middle - 9, 18, 18, emblem);
        g.text(font, words, x + 20, middle - 4, ClientUiTheme.HEADING, false);
        EldenStyle.draw(g, Piece.HAIRLINE_LEFT, x - 2, middle + 8, Math.max(150, font.width(words) + 60), 2, ClientUiTheme.ACCENT);
    }

    @Override
    public void section(GuiGraphicsExtractor g, Font font, String words, int x, int y, int right) {
        sign(g, x + 3, y + 4, 3, ClientUiTheme.MARKING);
        g.text(font, words, x + 11, y, ClientUiTheme.MARKING, false);
        EldenStyle.draw(g, Piece.HAIRLINE_LEFT, x, y + 11, right - x, 2, EldenStyle.thin(ClientUiTheme.ACCENT, 0.7));
    }

    @Override
    public void line(GuiGraphicsExtractor g, int x, int y, int width, int height, int alpha) {
        EldenStyle.draw(g, Piece.BAND, x - 10, y, width + 20, height, ClientUiTheme.withAlpha(EldenStyle.NIGHT, 0x96 * alpha / 255));
    }

    @Override
    public void brand(GuiGraphicsExtractor g, Font font, String name, String version, int x, int y, int height) {
        int width = font.width(name + "  " + version);
        EldenStyle.draw(g, Piece.HAIRLINE_LEFT, x, y + height - 1, width + 40, 2, ClientUiTheme.ACCENT);
        g.text(font, name, x + 1, y + 1, ClientUiTheme.ACCENT, true);
        g.text(font, version, x + 1 + font.width(name + "  "), y + 1, ClientUiTheme.MUTED, true);
    }
}
