package me.mrhakan.agalarhack.ui.components;

import java.util.List;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** The foot of a window: what the thing under the mouse is for, what just happened, or what can be done here. */
public final class HelpLine {
    /** What just happened is read before what is pointed at, for this long. */
    private static final long NEWS = 2500;
    private static final int LINE = 10;

    private Box box = new Box(0, 0, 1, 1);
    private String shown = "", news = "";
    private int width, newsColour;
    private long saidAt = Long.MIN_VALUE / 2;
    private List<FormattedCharSequence> lines = List.of();

    public static int heightOf(int lines) { return lines * LINE + 4; }

    public void place(Box box) { this.box = box; }

    public void say(String message, boolean good) {
        news = message == null ? "" : message;
        newsColour = good ? ClientUiTheme.SUCCESS : ClientUiTheme.DANGER;
        saidAt = UiMotion.now();
    }

    /** @param pointed what the player is at, or null @param otherwise what to say when that has nothing to say */
    public void draw(GuiGraphicsExtractor g, Font font, Explained pointed, String otherwise) {
        Explained.rule(g, box.x(), box.y(), box.right());
        String help = pointed == null ? "" : pointed.help(), fine = pointed == null ? "" : pointed.fine();
        boolean telling = !news.isBlank() && (UiMotion.now() - saidAt < NEWS || help.isBlank());
        String text = telling ? news : help.isBlank() ? otherwise : help;
        int most = Math.max(1, (box.height() - 4) / LINE);
        if (!text.equals(shown) || width != box.width()) {
            shown = text;
            width = box.width();
            lines = font.split(Component.literal(text), width);
        }
        int y = box.y() + 5;
        int ink = telling ? ClientUiTheme.onGround(newsColour) : help.isBlank() ? ClientUiTheme.ASIDE : ClientUiTheme.HEADING;
        for (int i = 0; i < Math.min(most, lines.size()); i++, y += LINE) g.text(font, lines.get(i), box.x(), y, ink, false);
        if (!telling && !fine.isEmpty() && lines.size() < most) g.text(font, ClientUiTheme.truncate(font, fine, box.width()), box.x(), y, ClientUiTheme.ASIDE, false);
    }
}
