package me.mrhakan.agalarhack.ui;

import me.mrhakan.agalarhack.ui.FalloutStyle.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The client on the tube of a terminal. The pieces are in {@link FalloutStyle}. */
final class FalloutLook implements Look {
    static final FalloutLook INSTANCE = new FalloutLook();
    /** From here on a shape is a line of a list, which has a bar where it starts and no box. */
    private static final int WIDE = 150, TALL = 21;

    private FalloutLook() { }

    @Override
    public void colours() {
        // What is pointed at is shown in inverse video: dark letters on a lit line.
        ClientUiTheme.PANEL_HOVER = ClientUiTheme.mix(ClientUiTheme.ACCENT, ClientUiTheme.BACKGROUND, 0.08);
        ClientUiTheme.HOT_TEXT = ClientUiTheme.HOT_ACCENT = ClientUiTheme.ON_ACCENT;
        ClientUiTheme.HOT_MUTED = ClientUiTheme.mix(ClientUiTheme.ON_ACCENT, ClientUiTheme.PANEL_HOVER, 0.22);
        ClientUiTheme.FIELD = ClientUiTheme.mix(ClientUiTheme.BACKGROUND, 0xFF000000, 0.4);
        ClientUiTheme.BORDER = ClientUiTheme.mix(ClientUiTheme.PANEL | 0xFF000000, ClientUiTheme.ACCENT, 0.42);
        // Nothing on this tube is red.
        ClientUiTheme.DANGER = ClientUiTheme.mix(ClientUiTheme.DANGER, ClientUiTheme.WARNING, 0.45);
    }

    @Override public int hovered(int fill) { return ClientUiTheme.PANEL_HOVER; }
    @Override public boolean hoverWins() { return true; }

    @Override
    public void surface(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark) {
        int plain = fill & 0xFFFFFF;
        if (plain == (ClientUiTheme.PANEL_HOVER & 0xFFFFFF)) {
            g.fill(x, y, x + width, y + height, fill);
            if (height > 9) FalloutStyle.scan(g, x, y, width, height);
            return;
        }
        if (height > 60) {
            g.fill(x, y, x + width, y + height, fill);
            FalloutStyle.draw(g, Piece.CORNERS, x - 1, y - 1, width + 2, height + 2, mark != 0 ? mark : ClientUiTheme.BORDER);
            return;
        }
        if (width >= WIDE && height >= TALL) {
            FalloutStyle.draw(g, Piece.ROW, x, y, width, height, fill);
            if (mark != 0) FalloutStyle.draw(g, Piece.BEAM, x, y, width, height, ClientUiTheme.withAlpha(mark, 0x60));
            FalloutStyle.draw(g, Piece.RULE, x, y + height - 1, width, 2, FalloutStyle.thin(mark != 0 ? mark : ClientUiTheme.BORDER, 0.8));
            g.fill(x, y, x + (mark != 0 ? 2 : 1), y + height, mark != 0 ? mark : ClientUiTheme.BORDER);
            return;
        }
        g.fill(x, y, x + width, y + height, fill);
        boolean lit = plain == (ClientUiTheme.ACCENT & 0xFFFFFF);
        if (mark != 0) FalloutStyle.draw(g, height > 13 ? Piece.HALO : Piece.FRAME, x, y, width, height, mark);
        else if (plain == (ClientUiTheme.FIELD & 0xFFFFFF)) {
            // Something can be put in here: a line to write on.
            g.fill(x, y + height - 1, x + width, y + height, ClientUiTheme.BORDER);
            g.fill(x, y + height - 4, x + 1, y + height - 1, ClientUiTheme.BORDER);
            g.fill(x + width - 1, y + height - 4, x + width, y + height - 1, ClientUiTheme.BORDER);
        } else if (!lit) FalloutStyle.draw(g, height > 13 && width > 20 ? Piece.BRACKETS : Piece.FRAME, x, y, width, height, ClientUiTheme.BORDER);
    }

    @Override
    public void row(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark) {
        g.fill(x, y, x + width, y + height, fill);
        if ((fill & 0xFFFFFF) == (ClientUiTheme.PANEL_HOVER & 0xFFFFFF)) FalloutStyle.scan(g, x, y, width, height);
        else if (mark != 0) g.fill(x, y, x + 2, y + height, mark);
    }

    @Override
    public void window(GuiGraphicsExtractor g, Box box) {
        FalloutStyle.draw(g, Piece.SHADE, box.x() - 9, box.y() - 9, box.width() + 18, box.height() + 18, 0x70000000);
        FalloutStyle.draw(g, Piece.PANE, box.x() - 7, box.y() - 7, box.width() + 14, box.height() + 14, ClientUiTheme.withAlpha(ClientUiTheme.BACKGROUND, 0xF4));
        FalloutStyle.scan(g, box.x() - 4, box.y() - 4, box.width() + 8, box.height() + 8);
        FalloutStyle.draw(g, Piece.CORNERS, box.x() - 4, box.y() - 4, box.width() + 8, box.height() + 8, ClientUiTheme.ACCENT);
        FalloutStyle.draw(g, Piece.SCALE, box.x() + 18, box.y() - 3, (box.width() - 36) / 40 * 40 + 1, 5, ClientUiTheme.BORDER);
    }

    @Override
    public void veil(GuiGraphicsExtractor g, int width, int height) {
        if (Minecraft.getInstance().level == null) return;
        FalloutStyle.PAUSED.draw(g, width, height, true);
        FalloutStyle.scan(g, 0, 0, width, height);
    }

    @Override
    public void sign(GuiGraphicsExtractor g, int cx, int cy, int size, int colour) {
        FalloutStyle.draw(g, Piece.LAMP, cx - size, cy - size, size * 2 + 1, size * 2 + 1, colour);
    }

    @Override public String label(String text) { return text; }
    @Override public String translated(String text) { return text; }

    @Override
    public void title(GuiGraphicsExtractor g, Font font, String words, int x, int middle, int emblem) {
        FalloutStyle.draw(g, Piece.DIAL, x - 2, middle - 9, 18, 18, emblem);
        g.text(font, words, x + 21, middle - 4, ClientUiTheme.HEADING, false);
        FalloutStyle.draw(g, Piece.RULE, x + 20, middle + 7, Math.max(150, font.width(words) + 60), 2, ClientUiTheme.BORDER);
    }

    @Override
    public void section(GuiGraphicsExtractor g, Font font, String words, int x, int y, int right) {
        sign(g, x + 3, y + 4, 3, ClientUiTheme.MARKING);
        g.text(font, words, x + 11, y, ClientUiTheme.MARKING, false);
        int from = x + 17 + font.width(words);
        if (from >= right - 4) return;
        g.fill(from, y + 4, right, y + 5, ClientUiTheme.BORDER);
        g.fill(right - 1, y + 4, right, y + 8, ClientUiTheme.BORDER);
    }

    @Override
    public void line(GuiGraphicsExtractor g, int x, int y, int width, int height, int alpha) {
        g.fill(x, y, x + width, y + height, ClientUiTheme.withAlpha(FalloutStyle.GLASS, 0xA4 * alpha / 255));
        g.fill(x, y, x + 1, y + height, ClientUiTheme.withAlpha(ClientUiTheme.BORDER, alpha));
    }

    /** As on a prompt that waits for the next command. */
    @Override
    public void brand(GuiGraphicsExtractor g, Font font, String name, String version, int x, int y, int height) {
        int first = font.width("> "), middle = font.width(name + " "), last = font.width(version);
        g.fill(x - 3, y - 2, x + first + middle + last + 14, y + height, ClientUiTheme.withAlpha(FalloutStyle.GLASS, 0xB4));
        g.text(font, ">", x, y + 1, ClientUiTheme.MUTED, false);
        g.text(font, name, x + first, y + 1, ClientUiTheme.ACCENT, false);
        g.text(font, version, x + first + middle, y + 1, ClientUiTheme.MUTED, false);
        g.fill(x + first + middle + last + 4, y, x + first + middle + last + 9, y + 9, ClientUiTheme.ACCENT);
    }
}
