package me.mrhakan.agalarhack.ui;

import java.util.List;
import me.mrhakan.agalarhack.services.ContrastRules;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.services.ThemeService.Style;
import me.mrhakan.agalarhack.services.ThemeService.Theme;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** What a look makes of a theme's colours: everything written has to be readable where it is written. */
class LookTest {
    @AfterEach void usualTheme() { ClientUiTheme.resolve(new Theme()); }

    private static void wear(Style style, int background, int panel, int accent, int text, int muted) {
        Theme theme = new Theme();
        theme.style = style;
        theme.background = background;
        theme.panel = panel;
        theme.accent = accent;
        theme.text = text;
        theme.muted = muted;
        ClientUiTheme.resolve(theme);
    }

    private static void readable(String what, int ink, int surface, double ratio) {
        assertTrue(ContrastRules.isReadable(ink, surface, ratio), what + ": " + ContrastRules.contrastRatio(ink, surface));
    }

    /** Every palette there is, on every style there is: anybody can put the one on the other. */
    @Test void everyTextCanBeReadWhereItStandsInEveryStyle() {
        List<int[]> palettes = ThemeService.PRESETS.stream().map(ThemeService::named).map(theme -> new int[] { theme.background, theme.panel, theme.accent, theme.text, theme.muted }).toList();
        for (Style style : Style.values()) {
            for (int[] p : palettes) {
                wear(style, p[0], p[1], p[2], p[3], p[4]);
                String where = style + " on " + Integer.toHexString(p[0]);
                readable(where + ", title", ClientUiTheme.HEADING, ClientUiTheme.BACKGROUND, 4.5);
                readable(where + ", rail", ClientUiTheme.ASIDE, ClientUiTheme.SIDEBAR, 4.5);
                readable(where + ", card", ClientUiTheme.TEXT, ClientUiTheme.PANEL, 4.5);
                readable(where + ", quiet", ClientUiTheme.MUTED, ClientUiTheme.PANEL, 4.4);
                readable(where + ", pointed at", ClientUiTheme.HOT_TEXT, ClientUiTheme.PANEL_HOVER, 4.5);
                readable(where + ", a line of a list", ClientUiTheme.rowText(false, false), ClientUiTheme.BACKGROUND, 4.5);
                readable(where + ", one that is on", ClientUiTheme.rowText(false, true), ClientUiTheme.litFill(false), 4.5);
                readable(where + ", the key beside it", ClientUiTheme.rowAside(false, true), ClientUiTheme.litFill(false), 4.4);
                if (!ClientUiTheme.hoverWins()) {
                    readable(where + ", one that is on and pointed at", ClientUiTheme.rowText(true, true), ClientUiTheme.litFill(true), 4.5);
                    readable(where + ", the key beside that", ClientUiTheme.rowAside(true, true), ClientUiTheme.litFill(true), 4.4);
                }
                readable(where + ", quiet and pointed at", ClientUiTheme.HOT_MUTED, ClientUiTheme.PANEL_HOVER, 4.4);
            }
        }
    }

    @Test void whatIsPointedAtTurnsDarkOnWhiteInRedacted() {
        wear(Style.REDACTED, 0xffb8baab, 0xff0f0f10, 0xffe0424a, 0xfff4f3ec, 0xffaaaaa3);
        assertTrue(ContrastRules.relativeLuminance(ClientUiTheme.PANEL_HOVER) > 0.8);
        assertTrue(ContrastRules.contrastRatio(ClientUiTheme.HOT_TEXT, ClientUiTheme.PANEL_HOVER) > 10, "grey on white");
    }

    @Test void highContrastTakesEveryStyleOff() {
        Theme theme = new Theme();
        theme.style = Style.ELDEN_RING;
        ClientUiTheme.resolve(theme);
        assertNotNull(ClientUiTheme.look());
        theme.highContrast = true;
        ClientUiTheme.resolve(theme);
        assertNull(ClientUiTheme.look());
    }
}
