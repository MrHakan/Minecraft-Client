package me.mrhakan.agalarhack.ui;

import java.util.Locale;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.services.ContrastRules;
import me.mrhakan.agalarhack.services.ThemeService;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The client's visual language: the colours a theme resolves to and the few shapes built from them.
 *
 * <p>A theme names seven colours. Everything else here - hover, borders, input wells, the tint of an
 * enabled card - is mixed from those seven, so a theme somebody else wrote gets a complete and
 * consistent set of states without having to know they exist.
 *
 * <p>Minecraft draws on a coarse pixel grid with a pixel font, so shapes are made of whole pixels
 * and nothing is antialiased. The mark is an eight-pointed star, the Seljuk star of Anatolian
 * tilework: a square laid over the same square turned 45 degrees, which happens to be a shape that
 * grid draws perfectly. It is the logo, the lamp on a module that is on, and the knob of a switch.
 */
public final class ClientUiTheme {
    public static int BACKGROUND, SIDEBAR, PANEL, PANEL_HOVER, FIELD, BORDER, ACCENT, ON_ACCENT, TEXT, MUTED,
            SUCCESS, WARNING, DANGER, OFF;
    /** What is written on the window itself rather than on a card, quieter there, and marked there. */
    public static int HEADING, ASIDE, MARKING;
    /** The same three as {@link #TEXT}, {@link #MUTED} and {@link #ACCENT}, on something that is pointed at. */
    public static int HOT_TEXT, HOT_MUTED, HOT_ACCENT;

    /** The ground of a line that is on, and what is written on it: as it lies there, and pointed at. */
    private static final int[] LIT = new int[2], LIT_TEXT = new int[2], LIT_MUTED = new int[2];

    private static int radius;
    private static boolean shadows;
    private static boolean highContrast;
    /** What draws the shapes, or null for tiles, which are drawn here. */
    private static Look look;
    private static boolean enforced;

    private static final int INK = 0xFF0A0A0B;

    static { resolve(new ThemeService.Theme()); }

    private ClientUiTheme() { }

    public static void apply(ThemeService.Theme theme) {
        resolve(theme);
        // The HUD scale lives on the theme but is used by the layout, so applying a theme is where
        // the two are kept in step - including a preview, so the editor shows the size being tried.
        if (AgalarHackClient.HUD_LAYOUT != null) AgalarHackClient.HUD_LAYOUT.setScale(theme.hudScale);
    }

    /** Works out every colour from the theme's seven, and nothing else. */
    static void resolve(ThemeService.Theme theme) {
        colours(theme);
        HOT_TEXT = readable(TEXT, PANEL_HOVER, ContrastRules.MINIMUM_RATIO);
        HOT_MUTED = readable(MUTED, PANEL_HOVER, ContrastRules.MINIMUM_RATIO);
        HOT_ACCENT = readable(ACCENT, PANEL_HOVER, ContrastRules.LARGE_TEXT_RATIO);
        if (look != null) {
            look.colours();
            // With a palette it was not made for, a look may come to colours nobody can read.
            HOT_TEXT = readable(HOT_TEXT, PANEL_HOVER, ContrastRules.MINIMUM_RATIO);
            HOT_MUTED = readable(HOT_MUTED, PANEL_HOVER, ContrastRules.MINIMUM_RATIO);
        }
        for (int hot = 0; hot < 2; hot++) {
            LIT[hot] = highContrast ? PANEL : mix(PANEL | 0xFF000000, ACCENT, hot == 1 ? 0.24 : 0.14);
            LIT_TEXT[hot] = readable(TEXT, LIT[hot], ContrastRules.MINIMUM_RATIO);
            LIT_MUTED[hot] = readable(MUTED, LIT[hot], ContrastRules.MINIMUM_RATIO);
        }
        HEADING = onGround(TEXT);
        ASIDE = onGround(MUTED);
        MARKING = onGround(ACCENT);
    }

    /** A colour as it has to be to be read on the window and on its sidebar. */
    public static int onGround(int color) {
        return readable(readable(color, BACKGROUND, ContrastRules.MINIMUM_RATIO), SIDEBAR, ContrastRules.MINIMUM_RATIO);
    }

    private static int readable(int color, int surface, double ratio) {
        if (!enforced) return color;
        // On what is neither light nor dark only one of the two ends can be read, and it is not always the usual one.
        if (ContrastRules.isReadable(color, surface, ratio)) return color;
        int raised = ContrastRules.ensureReadable(color, surface, ratio);
        return ContrastRules.isReadable(raised, surface, ratio) ? raised : INK;
    }

    private static void colours(ThemeService.Theme theme) {
        highContrast = theme.highContrast;
        look = highContrast ? null : Look.of(theme.style);
        // A look may turn light and dark round on purpose, so what is written on it has to follow.
        enforced = theme.enforceContrast || look != null;
        radius = theme.cornerRadius;
        shadows = theme.shadows && !highContrast;

        if (highContrast) {
            BACKGROUND = SIDEBAR = PANEL = PANEL_HOVER = FIELD = ON_ACCENT = 0xFF000000;
            TEXT = MUTED = BORDER = 0xFFFFFFFF;
            ACCENT = WARNING = 0xFFFFFF00;
            SUCCESS = 0xFF64C8FF;
            DANGER = 0xFFFFA64D;
            OFF = 0xFFFFFFFF;
            return;
        }

        int ground = opaque(theme.background), panel = opaque(theme.panel);
        boolean light = ContrastRules.relativeLuminance(panel) > 0.4;
        TEXT = opaque(theme.text);
        MUTED = opaque(theme.muted);
        ACCENT = opaque(theme.accent);
        SUCCESS = opaque(theme.on);
        OFF = opaque(theme.off);
        WARNING = light ? 0xFF9A5B00 : 0xFFF2B84B;
        DANGER = light ? 0xFFB5301F : 0xFFF26B54;

        BACKGROUND = ground;
        SIDEBAR = mix(ground, 0xFF000000, light ? 0.05 : 0.28);
        FIELD = light ? mix(panel, TEXT, 0.07) : mix(ground, 0xFF000000, 0.35);
        BORDER = mix(panel, TEXT, 0.17);
        int panelAlpha = (int) Math.round(theme.panelOpacity * 255);
        PANEL = withAlpha(panel, panelAlpha);
        PANEL_HOVER = withAlpha(mix(panel, TEXT, 0.08), panelAlpha);
        if (theme.enforceContrast) enforceContrast(panel);
        ON_ACCENT = ContrastRules.contrastRatio(0x000000, ACCENT) >= ContrastRules.contrastRatio(0xFFFFFF, ACCENT)
                ? mix(ground, 0xFF000000, light ? 1 : 0.4) : 0xFFFFFFFF;
    }

    /**
     * Raises text that would be unreadable against the surface it sits on.
     *
     * <p>The high-contrast switch is all-or-nothing and nobody turns it on for this; the case that
     * actually happens is a picked or imported theme whose muted text disappears into its panel.
     * Text is measured against the panel, since that is what it is drawn on almost everywhere.
     *
     * <p>The accent is held to the gentler large-text ratio because it is used for marks, tracks and
     * borders rather than body copy, and forcing it to 4.5 would flatten every theme's identity.
     */
    private static void enforceContrast(int surface) {
        TEXT = ContrastRules.ensureReadable(TEXT, surface, ContrastRules.MINIMUM_RATIO);
        MUTED = ContrastRules.ensureReadable(MUTED, surface, ContrastRules.MINIMUM_RATIO);
        SUCCESS = ContrastRules.ensureReadable(SUCCESS, surface, ContrastRules.MINIMUM_RATIO);
        WARNING = ContrastRules.ensureReadable(WARNING, surface, ContrastRules.MINIMUM_RATIO);
        DANGER = ContrastRules.ensureReadable(DANGER, surface, ContrastRules.MINIMUM_RATIO);
        ACCENT = ContrastRules.ensureReadable(ACCENT, surface, ContrastRules.LARGE_TEXT_RATIO);
    }

    // ------------------------------------------------------------------------------------- colours

    public static boolean isHighContrast() { return highContrast; }
    /** What the theme is drawn with, or null for the usual tiles. */
    public static Look look() { return look; }

    /** A fill while the mouse is on it, for lines that are mixed from more than the panel's colour. */
    public static int hovered(int fill) { return look != null ? look.hovered(fill) : mix(fill, TEXT, 0.1); }

    /** Whether something chosen looks pointed at rather than chosen while the mouse is on it. */
    public static boolean hoverWins() { return look != null && look.hoverWins(); }

    public static int text(boolean hot) { return hot ? HOT_TEXT : TEXT; }
    public static int muted(boolean hot) { return hot ? HOT_MUTED : MUTED; }
    public static int accent(boolean hot) { return hot ? HOT_ACCENT : ACCENT; }

    /**
     * The glaze a category is painted in: its star in the browser, its rows in the module list.
     *
     * <p>Seven hues at one lightness, so no category reads as more important than another, and kept
     * readable on whatever panel the theme has.
     */
    public static int category(String name) {
        if (highContrast) return ACCENT;
        int glaze = switch (name == null ? "" : name.toLowerCase(Locale.ROOT)) {
            case "combat" -> 0xFFF2705B;
            case "exploits" -> 0xFFF0A347;
            case "movement" -> 0xFF62B5F5;
            case "player" -> 0xFF7FCB84;
            case "render" -> 0xFFBFA3F5;
            case "world" -> 0xFF4FD1BC;
            case "misc" -> 0xFFE2C878;
            default -> ACCENT;
        };
        return ContrastRules.ensureReadable(glaze, PANEL, ContrastRules.LARGE_TEXT_RATIO);
    }

    /** Blends the colour and keeps the first one's alpha. */
    public static int mix(int from, int to, double amount) {
        return (from & 0xFF000000) | ContrastRules.blend(from, to, amount);
    }

    public static int withAlpha(int color, int alpha) {
        return Math.clamp(alpha, 0, 255) << 24 | color & 0xFFFFFF;
    }

    private static int opaque(int color) { return color | 0xFF000000; }

    // -------------------------------------------------------------------------------------- shapes

    /**
     * A filled shape with cut corners and a one-pixel border.
     *
     * <p>Every pixel is covered exactly once. Panels are translucent over the world, and two
     * overlapping fills of a translucent colour show as a visibly darker band where they meet.
     */
    public static void surface(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int border) {
        if (width <= 0 || height <= 0) return;
        if (look != null && fill >>> 24 != 0) {
            // A border says that something is chosen, pointed at or on. An ordinary one says nothing.
            look.surface(g, x, y, width, height, fill, border == BORDER || border == fill ? 0 : border);
            return;
        }
        int r = Math.min(radius, Math.min(width, height) / 2);
        int right = x + width, bottom = y + height;
        int edge = Math.max(1, r);
        for (int row = 0; row < edge; row++) {
            int inset = PixelShapes.cornerInset(r, row);
            int inner = row == 0 ? Integer.MAX_VALUE : Math.max(inset + 1, PixelShapes.cornerInset(r, row - 1));
            edgeRow(g, x, right, y + row, inset, inner, fill, border);
            if (bottom - 1 - row > y + row) edgeRow(g, x, right, bottom - 1 - row, inset, inner, fill, border);
        }
        int top = y + edge, base = bottom - edge;
        if (top >= base) return;
        g.fill(x, top, x + 1, base, border);
        if (width > 2) g.fill(x + 1, top, right - 1, base, fill);
        if (width > 1) g.fill(right - 1, top, right, base, border);
    }

    private static void edgeRow(GuiGraphicsExtractor g, int left, int right, int y, int inset, int inner, int fill, int border) {
        if (inner >= (right - left) / 2) {
            g.fill(left + inset, y, right - inset, y + 1, border);
            return;
        }
        g.fill(left + inset, y, left + inner, y + 1, border);
        g.fill(left + inner, y, right - inner, y + 1, fill);
        g.fill(right - inner, y, right - inset, y + 1, border);
    }

    /**
     * A line of a list, which has no box: nothing is drawn unless there is something to say about it.
     *
     * @param hot pointed at @param lit on, or chosen
     */
    public static void row(GuiGraphicsExtractor g, int x, int y, int width, int height, boolean hot, boolean lit) {
        if (!hot && !lit || width <= 0) return;
        int fill = hot && (!lit || hoverWins()) ? PANEL_HOVER : litFill(hot);
        if (look != null) {
            look.row(g, x, y, width, height - 1, fill, lit ? ACCENT : 0);
            return;
        }
        // A pixel short, so that two that are on under each other stay two.
        surface(g, x, y, width, height - 1, fill, highContrast && hot ? ACCENT : fill);
        if (lit) g.fill(x, y, x + 2, y + height - 1, ACCENT);
    }

    /** Something to type into or choose from: a ground a little darker than the window, and a line under it while it is in use. */
    public static void well(GuiGraphicsExtractor g, int x, int y, int width, int height, boolean used) {
        surface(g, x, y, width, height, FIELD, look != null && used || highContrast ? ACCENT : FIELD);
        if (used && look == null) g.fill(x + 1, y + height - 1, x + width - 1, y + height, ACCENT);
    }

    static int litFill(boolean hot) { return LIT[hot ? 1 : 0]; }

    /** What is written on a {@link #row}: loud when it is on, chosen or pointed at, and quiet otherwise. */
    public static int rowText(boolean hot, boolean lit) { return hot && (!lit || hoverWins()) ? HOT_TEXT : lit ? LIT_TEXT[hot ? 1 : 0] : ASIDE; }

    /** What stands beside it, such as a key. */
    public static int rowAside(boolean hot, boolean lit) { return hot && (!lit || hoverWins()) ? HOT_MUTED : lit ? LIT_MUTED[hot ? 1 : 0] : ASIDE; }

    /** The faint light under a line of settings while the mouse is on it. What is written on it does not change. */
    public static void glimmer(GuiGraphicsExtractor g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, withAlpha(HEADING, highContrast ? 0x30 : 0x12));
    }

    /** A card in the theme's panel colour. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int width, int height, boolean highlighted) {
        surface(g, x, y, width, height, highlighted ? PANEL_HOVER : PANEL, highlighted ? ACCENT : BORDER);
    }

    /** The floating window every screen of this client is drawn in. */
    public static void window(GuiGraphicsExtractor g, Box box) {
        if (look != null) {
            look.window(g, box);
            return;
        }
        if (shadows) {
            for (int ring = 3; ring >= 1; ring--) {
                frame(g, box.x() - ring, box.y() - ring + 1, box.width() + ring * 2, box.height() + ring * 2, 0x48000000 / ring & 0xFF000000);
            }
        }
        surface(g, box.x(), box.y(), box.width(), box.height(), BACKGROUND, BORDER);
    }

    private static void frame(GuiGraphicsExtractor g, int x, int y, int width, int height, int color) {
        g.fill(x + 1, y, x + width - 1, y + 1, color);
        g.fill(x + 1, y + height - 1, x + width - 1, y + height, color);
        g.fill(x, y + 1, x + 1, y + height - 1, color);
        g.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /** The ground of a line of the HUD in the usual style. @param alpha 0 to 255, for one on its way in or out */
    public static void shade(GuiGraphicsExtractor g, int x, int y, int width, int height, int alpha) {
        g.fill(x, y, x + width, y + height, withAlpha(SIDEBAR, (highContrast ? 0xD0 : 0x82) * alpha / 255));
    }

    /** What a line of the HUD is written on, whatever the style. */
    public static void hudLine(GuiGraphicsExtractor g, int x, int y, int width, int height) {
        if (look != null) look.line(g, x - 5, y - 2, width + 10, height + 3, 255);
        else shade(g, x - 3, y - 1, width + 6, height + 1, 255);
    }

    /** Darkens the world behind a window without hiding it. */
    public static void dim(GuiGraphicsExtractor g, int width, int height) {
        if (look != null) {
            look.veil(g, width, height);
            return;
        }
        g.fillGradient(0, 0, width, height, withAlpha(SIDEBAR, 0x70), withAlpha(SIDEBAR, 0xB4));
    }

    /** The mark, {@code size * 2 + 1} pixels across, centred on the pixel at {@code cx, cy}. */
    public static void star(GuiGraphicsExtractor g, int cx, int cy, int size, int color) {
        if (look != null) {
            look.sign(g, cx, cy, size, color);
            return;
        }
        int start = -size;
        while (start <= size) {
            int half = PixelShapes.starHalfWidth(size, start), end = start;
            while (end < size && PixelShapes.starHalfWidth(size, end + 1) == half) end++;
            g.fill(cx - half, cy + start, cx + half + 1, cy + end + 1, color);
            start = end + 1;
        }
    }

    /** The logo: a star with a smaller one set into it. */
    public static void mark(GuiGraphicsExtractor g, int cx, int cy, int size) {
        star(g, cx, cy, size, ACCENT);
        star(g, cx, cy, size > 6 ? 3 : 2, highContrast ? BACKGROUND : DANGER);
    }

    // ---------------------------------------------------------------------------------------- text

    /** A label as the style writes it. @param text English, or already in capitals */
    public static String label(String text) { return look != null ? look.label(text) : text; }

    /** The same for a text in the language of the game, whose capitals have rules of their own. */
    public static String translated(String text) { return look != null ? look.translated(text) : text; }

    public static String translated(Font font, String text, int room) {
        String loud = translated(text);
        return truncate(font, font.width(loud) <= room ? loud : text, room);
    }

    /** The same where there is only so much room: capitals are wide, and a whole word is worth more than a loud one. */
    public static String label(Font font, String text, int room) {
        String loud = label(text);
        return truncate(font, font.width(loud) <= room ? loud : text, room);
    }

    /** The title of a window, {@code x} being where its mark starts. */
    public static void title(GuiGraphicsExtractor g, Font font, String title, int x, int middle, int room, int emblem) {
        String words = label(font, title, room);
        if (look != null) {
            look.title(g, font, words, x, middle, emblem);
            return;
        }
        star(g, x + 6, middle, 6, emblem);
        g.text(font, words, x + 19, middle - 4, HEADING, false);
    }

    /** The heading of a section, over the line that sets it off. */
    public static void section(GuiGraphicsExtractor g, Font font, String title, int x, int y, int right) {
        String words = label(title);
        if (look != null) {
            look.section(g, font, words, x, y, right);
            return;
        }
        g.text(font, words, x + 1, y, MARKING, false);
        g.fill(x + font.width(words) + 8, y + 4, right, y + 5, BORDER);
    }

    /** Vertically centres one line of text in a box, by the height of its capitals. */
    public static int textY(int top, int height) { return top + (height - 8) / 2 + (height % 2 == 0 ? 0 : 1); }

    /**
     * Truncates at a code-point boundary with logarithmic width checks.
     *
     * <p>Screen render methods can run every frame. Removing one character and measuring the whole
     * string again for each step made long feedback and profile summaries quadratic work per frame.
     */
    public static String truncate(Font font, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) return "";
        if (font.width(text) <= maxWidth) return text;
        String suffix = "…";
        int suffixWidth = font.width(suffix);
        if (suffixWidth > maxWidth) return "";

        int codePoints = text.codePointCount(0, text.length());
        int low = 0;
        int high = codePoints;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            int end = text.offsetByCodePoints(0, mid);
            if (font.width(text.substring(0, end)) + suffixWidth <= maxWidth) low = mid;
            else high = mid - 1;
        }
        return text.substring(0, text.offsetByCodePoints(0, low)).stripTrailing() + suffix;
    }
}
