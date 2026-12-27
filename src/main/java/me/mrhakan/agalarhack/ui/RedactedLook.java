package me.mrhakan.agalarhack.ui;

import java.util.Locale;
import me.mrhakan.agalarhack.services.ContrastRules;
import me.mrhakan.agalarhack.services.Translations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The client in torn tape, paper and ink. The pieces are in {@link RedactedStyle}. */
final class RedactedLook implements Look {
    static final RedactedLook INSTANCE = new RedactedLook();

    private RedactedLook() { }

    @Override
    public void colours() {
        // What is pointed at turns white, as the chosen line of a menu does in the game this is after.
        ClientUiTheme.PANEL_HOVER = ClientUiTheme.TEXT;
        ClientUiTheme.FIELD = ClientUiTheme.mix(ClientUiTheme.PANEL | 0xFF000000, ClientUiTheme.TEXT, 0.12);
        ClientUiTheme.SIDEBAR = ClientUiTheme.mix(ClientUiTheme.BACKGROUND, 0xFF000000, 0.14);
        ClientUiTheme.HOT_TEXT = ClientUiTheme.FIELD;
        ClientUiTheme.HOT_MUTED = ClientUiTheme.mix(ClientUiTheme.FIELD, ClientUiTheme.PANEL_HOVER, 0.28);
        ClientUiTheme.ON_ACCENT = ContrastRules.isReadable(ClientUiTheme.TEXT, ClientUiTheme.ACCENT, ContrastRules.LARGE_TEXT_RATIO) ? ClientUiTheme.TEXT : RedactedStyle.INK;
    }

    @Override public int hovered(int fill) { return ClientUiTheme.PANEL_HOVER; }
    @Override public boolean hoverWins() { return true; }

    @Override
    public void surface(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark) {
        RedactedStyle.strip(g, x, y, width, height, fill, mark);
    }

    @Override public void row(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int mark) {
        RedactedStyle.strip(g, x, y, width, height, fill, 0);
        if (mark != 0) g.fill(x + 2, y + 3, x + 4, y + height - 3, mark);
    }

    @Override public void window(GuiGraphicsExtractor g, Box box) { RedactedStyle.stack(g, box, ClientUiTheme.BACKGROUND); }

    @Override
    public void veil(GuiGraphicsExtractor g, int width, int height) {
        if (Minecraft.getInstance().level != null) RedactedStyle.PAUSED.draw(g, width, height, true);
    }

    @Override public void sign(GuiGraphicsExtractor g, int cx, int cy, int size, int colour) { RedactedStyle.stroke(g, cx, cy, size, colour); }
    @Override public String label(String text) { return text.toUpperCase(Locale.ROOT); }
    @Override public String translated(String text) { return Translations.capitals(text); }

    @Override
    public void title(GuiGraphicsExtractor g, Font font, String words, int x, int middle, int emblem) {
        surface(g, x - 2, middle - 9, font.width(words) + 28, 18, ClientUiTheme.PANEL | 0xFF000000, 0);
        sign(g, x + 6, middle, 4, emblem);
        g.text(font, words, x + 19, middle - 4, ClientUiTheme.TEXT, false);
    }

    @Override
    public void section(GuiGraphicsExtractor g, Font font, String words, int x, int y, int right) {
        surface(g, x - 1, y - 4, font.width(words) + 18, 15, ClientUiTheme.ACCENT, 0);
        g.text(font, words, x + 8, y, ClientUiTheme.ON_ACCENT, false);
    }

    /** Every line is a strip of its own and as long as what is on it. */
    @Override
    public void line(GuiGraphicsExtractor g, int x, int y, int width, int height, int alpha) {
        surface(g, x, y, width, height, ClientUiTheme.withAlpha(ClientUiTheme.PANEL, (ClientUiTheme.PANEL >>> 24) * alpha / 255), 0);
    }

    @Override
    public void brand(GuiGraphicsExtractor g, Font font, String name, String version, int x, int y, int height) {
        String loud = label(name);
        surface(g, x - 3, y - 3, font.width(loud + " " + version) + 14, height + 4, ClientUiTheme.PANEL, 0);
        g.text(font, loud, x + 5, y + 1, ClientUiTheme.ACCENT, false);
        g.text(font, version, x + 5 + font.width(loud + " "), y + 1, ClientUiTheme.TEXT, false);
    }
}
