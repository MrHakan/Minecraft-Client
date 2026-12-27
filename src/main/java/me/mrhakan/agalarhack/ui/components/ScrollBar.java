package me.mrhakan.agalarhack.ui.components;

import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/** The one scroll bar: a thin thumb without a track, wider to the mouse than it looks. */
public final class ScrollBar {
    public static final int WIDTH = 6;
    private static final int LEAST = 14;

    private final ScrollModel scroll;
    private Box box = new Box(0, 0, 1, 1);
    private boolean dragging;

    public ScrollBar(ScrollModel scroll) { this.scroll = scroll; }

    /** Puts it along the right edge of a view, outside it. */
    public void beside(Box view) { box = new Box(view.right() + 1, view.y(), WIDTH, view.height()); }

    public void draw(GuiGraphicsExtractor g) {
        int[] thumb = scroll.thumb(box.height(), LEAST, UiMotion.now());
        if (thumb == null) return;
        boolean hot = dragging || box.contains(g.mouseX(), g.mouseY());
        int x = box.x() + 2, y = box.y() + thumb[0];
        g.fill(x, y, x + (hot ? 3 : 2), y + thumb[1], hot ? ClientUiTheme.MARKING : ClientUiTheme.withAlpha(ClientUiTheme.ASIDE, ClientUiTheme.isHighContrast() ? 0xFF : 0x90));
    }

    public boolean press(MouseButtonEvent event) {
        if (!event.isLeftMouse() || !scroll.scrollable() || !box.contains(event.x(), event.y())) return false;
        dragging = true;
        return drag(event);
    }

    public boolean drag(MouseButtonEvent event) {
        if (dragging) scroll.scrollTo(scroll.rowAt(event.y() - box.y(), box.height(), LEAST), UiMotion.now(), 0);
        return dragging;
    }

    public void release() { dragging = false; }
}
