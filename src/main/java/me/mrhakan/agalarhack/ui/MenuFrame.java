package me.mrhakan.agalarhack.ui;

import java.util.function.Consumer;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.components.Explained;
import me.mrhakan.agalarhack.ui.components.HelpLine;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/**
 * The window every place of the menu is shown in: always the same size, with the tabs along its top
 * and one or two lines at its foot that say what the player is pointing at.
 *
 * <p>Nothing moves on the way from one place to the next but what is in the middle.
 */
public final class MenuFrame {
    private static final int WIDTH = 640, HEIGHT = 400, PAD = 8;

    private Box window = new Box(0, 0, 1, 1), inside = window;
    public final HelpLine help = new HelpLine();

    /** @param menu the module menu this was reached from, or null */
    public void layout(Font font, int width, int height, MenuTools.Place here, Screen menu, Consumer<AbstractWidget> add) {
        window = Box.centred(width, height, WIDTH, HEIGHT);
        // As many lines as the longest description takes here, so that none of them is ever cut off.
        int lines = Explained.lines(font, AgalarHackClient.moduleManager.getModuleList().stream().map(Module::getDescription).toList(), window.width() - PAD * 2);
        int foot = HelpLine.heightOf(Math.clamp(lines, 2, 4));
        inside = new Box(window.x() + PAD, window.y() + MenuTools.TABS + 7, window.width() - PAD * 2, window.height() - MenuTools.TABS - 7 - foot - 6);
        help.place(new Box(inside.x(), window.bottom() - foot - 2, inside.width(), foot));
        boolean mark = window.width() >= 440;
        int left = window.x() + (mark ? 30 : 4);
        MenuTools.tabs(left, window.y() + 3, window.right() - 4 - left, here, menu, add);
    }

    public Box window() { return window; }
    /** What is between the tabs and the foot. */
    public Box inside() { return inside; }

    public void draw(GuiGraphicsExtractor g) {
        ClientUiTheme.window(g, window);
        if (window.width() >= 440) ClientUiTheme.mark(g, window.x() + 16, window.y() + 11, 6);
        Explained.rule(g, window.x() + 1, window.y() + MenuTools.TABS - 1, window.right() - 1);
    }

    public void drawFoot(GuiGraphicsExtractor g, Font font, Explained pointed, String otherwise) { help.draw(g, font, pointed, otherwise); }
}
