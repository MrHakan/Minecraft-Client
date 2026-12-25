package me.mrhakan.agalarhack.skin;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.Backdrop;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientScreen;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.CyberpunkStyle;
import me.mrhakan.agalarhack.ui.CyberpunkStyle.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Red writing on a ground that runs from maroon to navy, cyan for what is chosen, and a city at night behind the first menu. */
final class CyberpunkSkin implements Skin {
    static final CyberpunkSkin INSTANCE = new CyberpunkSkin();
    /** Panels of dark maroon, slots of dark navy, and red lines round both. */
    private static final Recolour PAINT = Recolour.coloured(new int[][] { { 0, 0x05050B }, { 45, 0x120A14 }, { 55, 0x5A2229 }, { 85, 0x64262C }, { 139, 0x13212E }, { 172, 0x1C1420 }, { 198, 0x21101A },
            { 226, 0x4A1D26 }, { 255, 0x983A3B } }, 242, 0x4A3A4A);
    /** How the labels of buttons are written: as they are, pointed at, and where nothing happens. */
    private static final int LABEL = 0xFF6158, LIT = 0x8CF8FF, DEAD = 0xB4666A, SAID = 0x5EF6FF;
    /** Half as wide as the strip that the buttons of the first screen stand on. */
    private static final int STRIP = 124;

    /** What was made of a label, which is asked for again in every frame and hardly ever changes. */
    private record Written(Component message, int colour, int width, Component label) { }
    private final Map<AbstractWidget, Written> labels = new WeakHashMap<>();

    private CyberpunkSkin() { }

    @Override public String folder() { return "cyberpunk"; }
    @Override public String title() { return "CYBERPUNK 2077"; }
    @Override public Recolour paint() { return PAINT; }
    @Override public HudParts hud() { return CyberpunkHud.INSTANCE; }
    @Override public float askew(AbstractWidget widget, boolean ours) { return 0; }

    /** What the game writes in white is cyan here, and what it writes in grey is red. */
    @Override
    public int ink(int colour) {
        return switch (colour & 0xFFFFFF) {
            case 0xFFFFFF, 0xE0E0E0 -> colour & 0xFF000000 | 0xA6F3F8;
            case 0x404040, 0xA0A0A0, 0xAAAAAA, 0xBABABA -> colour & 0xFF000000 | 0xF0685F;
            case 0x808080, 0x707070 -> colour & 0xFF000000 | 0xD9675F;
            default -> colour;
        };
    }

    @Override
    public Component label(AbstractWidget widget, Component message, boolean lit) {
        int colour = lit ? LIT : widget.isActive() ? LABEL : DEAD;
        Written last = labels.get(widget);
        if (last != null && last.message == message && last.colour == colour && last.width == widget.getWidth()) return last.label;
        Component label = written(message, colour, widget.getWidth());
        labels.put(widget, new Written(message, colour, widget.getWidth(), label));
        return label;
    }

    /** A command in capitals; a setting as it is, with its value in cyan. */
    private static Component written(Component message, int colour, int room) {
        String whole = message.getString();
        int value = whole.indexOf(": ");
        boolean loud = value < 0 && Minecraft.getInstance().font.width(Translations.capitals(whole)) <= room - 8;
        MutableComponent label = Component.empty();
        int[] at = { 0 };
        message.visitWithoutResult((style, text) -> {
            int cut = value < 0 || colour != LABEL ? text.length() : Math.clamp(value + 1 - at[0], 0, text.length());
            at[0] += text.length();
            // The game greys out what cannot be pressed, and that is the one colour of its own that has no meaning here.
            boolean ours = style.getColor() == null || colour == DEAD;
            Style crisp = style.withoutShadow();
            if (cut > 0) label.append(Component.literal(loud ? Translations.capitals(text) : text.substring(0, cut)).withStyle(ours ? crisp.withColor(colour) : crisp));
            if (cut < text.length()) label.append(Component.literal(text.substring(cut)).withStyle(ours ? crisp.withColor(SAID) : crisp));
            return Optional.empty();
        }, Style.EMPTY);
        return label;
    }

    @Override
    public void ground(GuiGraphicsExtractor g, StringWidget text, Screen screen) {
        int x = text.getX() - 26, width = text.getWidth() + 52, y = text.getY() + text.getHeight() / 2, middle = x + width / 2;
        CyberpunkStyle.draw(g, Piece.BAND, x, y - 8, width, 15, ClientUiTheme.withAlpha(CyberpunkStyle.NIGHT, 0xB4));
        CyberpunkStyle.draw(g, Piece.BAND, x, y + 7, width, 1, CyberpunkStyle.thin(CyberpunkStyle.RED, 0.62));
        g.fill(middle - 12, y + 7, middle + 12, y + 9, CyberpunkStyle.thin(CyberpunkStyle.RED, 0.9));
    }

    @Override
    public void backdrop(GuiGraphicsExtractor g, Screen screen, boolean still) {
        boolean first = screen instanceof TitleScreen;
        Backdrop picture = first ? CyberpunkStyle.TITLE : screen instanceof ClientScreen || screen.getClass().getName().contains(".options.") ? CyberpunkStyle.SETTINGS : CyberpunkStyle.WORLDS;
        picture.draw(g, screen.width, screen.height, still);
        if (first) CyberpunkStyle.draw(g, Piece.COLUMN, screen.width / 2 - STRIP, 0, STRIP * 2, screen.height, 0xC4FFFFFF);
    }

    @Override public void veil(GuiGraphicsExtractor g, Screen screen) { CyberpunkStyle.PAUSED.draw(g, screen.width, screen.height, true); }

    /** Behind the two words there are when somebody has died: the same ground as everywhere, and a heart that has stopped. */
    @Override
    public void under(GuiGraphicsExtractor g, Screen screen) {
        if (!(screen instanceof DeathScreen)) return;
        int middle = screen.width / 2;
        CyberpunkStyle.PAUSED.draw(g, screen.width, screen.height, true);
        CyberpunkStyle.draw(g, Piece.COLUMN, middle - STRIP, 0, STRIP * 2, screen.height, 0xFFFFFFFF);
        CyberpunkStyle.draw(g, Piece.PULSE, middle - 160, 16, 320, 40, CyberpunkStyle.RED);
        CyberpunkStyle.draw(g, Piece.PRINT, middle - STRIP + 26, screen.height - 26, 64, 14, CyberpunkStyle.thin(CyberpunkStyle.RED, 0.7));
    }

    /** Nothing: whatever that game writes in the corners of its menus is on the pictures. */
    @Override public void stamp(GuiGraphicsExtractor g, Screen screen, String name, List<Box> taken) { }
}
