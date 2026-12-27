package me.mrhakan.agalarhack.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.components.Explained;
import me.mrhakan.agalarhack.ui.components.HelpLine;
import me.mrhakan.agalarhack.ui.components.RowPane;
import me.mrhakan.agalarhack.ui.components.UiButton;
import me.mrhakan.agalarhack.ui.components.UiField;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * What every screen but the module menu is made of: a scrolling list of rows, a line of actions and a foot
 * that explains.
 *
 * <p>There are two kinds. A place of the menu has the {@link MenuFrame} with its tabs; a dialog, which asks one
 * thing and goes away again, is as small as what is in it and has a way back.
 *
 * <p>A subclass says what its rows and actions are and never works out a coordinate. That is what
 * keeps the client usable at every GUI scale: the window gives way, the list scrolls and the actions
 * wrap, in one place, instead of each screen having its own arithmetic to get wrong.
 */
public abstract class WindowScreen extends Screen implements ClientScreen {
    protected static final int HEADER = 26, PAD = 8;

    protected final Screen parent;
    private final MenuTools.Place place;
    private final int wantedWidth, wantedHeight;
    private final MenuFrame frame = new MenuFrame();
    private final HelpLine help;
    /** The window, and what there is of it for rows, banner and actions. */
    protected Box window = new Box(0, 0, 1, 1), inside = window;
    protected final RowPane rows = new RowPane(font, this::addWidget, this::say);
    private final List<UiButton> actions = new ArrayList<>();
    private final List<AbstractWidget> fixedWidgets = new ArrayList<>();
    private int banner;

    /** A dialog. */
    protected WindowScreen(Screen parent, String title, int wantedWidth, int wantedHeight) {
        this(parent, title, null, wantedWidth, wantedHeight);
    }

    /** One of the places of the menu. */
    protected WindowScreen(Screen parent, MenuTools.Place place) { this(parent, place.title(), place, 0, 0); }

    private WindowScreen(Screen parent, String title, MenuTools.Place place, int wantedWidth, int wantedHeight) {
        super(Component.literal(title));
        this.parent = parent;
        this.place = place;
        this.wantedWidth = wantedWidth;
        this.wantedHeight = wantedHeight;
        help = place != null ? frame.help : new HelpLine();
    }

    @Override public Screen parentScreen() { return parent; }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    // -------------------------------------------------------------------------- what a screen says

    /** Adds the rows and actions. Called on every layout, so it must read current values. */
    protected abstract void build();

    /** Space over the list for something of the screen's own. */
    protected int bannerHeight() { return 0; }

    protected void drawBanner(GuiGraphicsExtractor g, Box banner) { }

    /** The colour of the sign in the header of a dialog. */
    protected int emblem() { return ClientUiTheme.ACCENT; }

    /** What the foot says while the mouse is on nothing, or null for a dialog that needs no foot. */
    protected String hint() { return ""; }

    /** Runs once everything has its place, for a screen that starts with something focused. */
    protected void laidOut() { }

    protected final void action(UiButton button) { actions.add(button); }

    /** A widget of the banner's, placed relative to {@link #inside} as it is during {@link #build}. */
    protected final <T extends AbstractWidget> T fixed(T widget) {
        fixedWidgets.add(widget);
        return widget;
    }

    protected final void say(String message, boolean good) { help.say(message, good); }

    /** Lays the screen out again with current values, keeping the scroll position. */
    protected final void refresh() { rebuildWidgets(); }

    // -------------------------------------------------------------------------------------- layout

    @Override
    protected final void init() {
        KeyCapture.cancel();
        actions.clear();
        int foot = hint() == null || place != null ? 0 : HelpLine.heightOf(1) + 2;
        if (place != null) {
            frame.layout(font, width, height, place, parent, this::addRenderableWidget);
            window = frame.window();
            inside = frame.inside();
        } else {
            window = Box.centred(width, height, wantedWidth, wantedHeight);
            inside = new Box(window.x() + PAD, window.y() + HEADER, window.width() - PAD * 2, window.height() - HEADER - PAD - foot);
        }
        banner = bannerHeight();
        // Rows and actions are laid out for the window's width; only then is it known how tall it must be.
        rows.begin(inside.x(), inside.width() - RowPane.BAR);
        build();

        List<List<UiButton>> lines = wrapActions();
        int below = lines.isEmpty() ? 0 : lines.size() * (UiButton.HEIGHT + 3) + 2;
        int visible = RowPane.fitting(inside.height() - banner - below), shown = Math.min(visible, rows.size());
        int shift = 0;
        if (place == null) {
            // A dialog ends where its content does, on a whole row, instead of trailing an empty strip.
            int fitted = Math.min(inside.height(), banner + below + (shown == 0 ? 0 : RowPane.heightOf(shown)));
            shift = (inside.height() - fitted) / 2;
            window = new Box(window.x(), window.y() + shift, window.width(), window.height() - inside.height() + fitted);
            inside = new Box(inside.x(), inside.y() + shift, inside.width(), fitted);
            help.place(new Box(inside.x(), inside.bottom() + 5, inside.width(), HelpLine.heightOf(1)));
        }
        rows.layout(inside.y() + banner, shown);

        for (AbstractWidget fixed : fixedWidgets) {
            fixed.setY(fixed.getY() + shift);
            addRenderableWidget(fixed);
        }
        fixedWidgets.clear();
        placeActions(lines);
        if (place == null) {
            String back = parent == null ? Translations.string("gui.close", "Close") : Translations.string("gui.back", "Back");
            UiButton leave = UiButton.quiet(ClientUiTheme.look() != null ? ClientUiTheme.look().translated(back) : back, this::onClose);
            addRenderableWidget(leave.bounds(window.right() - PAD - leave.getWidth() + 4, window.y() + 4, leave.getWidth(), UiButton.HEIGHT));
        }
        laidOut();
    }

    private int lineWidth(List<UiButton> line) {
        return line.stream().mapToInt(button -> Math.min(inside.width(), button.getWidth())).sum() + 4 * (line.size() - 1);
    }

    /** As many lines as a narrow window needs, in order. */
    private List<List<UiButton>> wrapActions() {
        int room = inside.width();
        List<List<UiButton>> lines = new ArrayList<>();
        for (UiButton button : actions) {
            if (lines.isEmpty() || lineWidth(lines.getLast()) + 4 + Math.min(room, button.getWidth()) > room) lines.add(new ArrayList<>());
            lines.getLast().add(button);
        }
        return lines;
    }

    /** Right-aligned, with the last line on the lower edge. */
    private void placeActions(List<List<UiButton>> lines) {
        int y = inside.bottom() - lines.size() * (UiButton.HEIGHT + 3) + 3;
        for (List<UiButton> line : lines) {
            int x = inside.right() - lineWidth(line);
            for (UiButton button : line) {
                int buttonWidth = Math.min(inside.width(), button.getWidth());
                addRenderableWidget(button.bounds(x, y, buttonWidth, UiButton.HEIGHT));
                x += buttonWidth + 4;
            }
            y += UiButton.HEIGHT + 3;
        }
    }

    // ------------------------------------------------------------------------------------- drawing

    /** The world stays visible: these are settings for what is on screen behind them. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        if (minecraft.level == null) super.extractBackground(g);
        ClientUiTheme.dim(g, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        if (place != null) frame.draw(g);
        else {
            ClientUiTheme.window(g, window);
            ClientUiTheme.title(g, font, getTitle().getString(), window.x() + PAD, window.y() + 13, window.width() - 100, emblem());
        }
        if (banner > 0) drawBanner(g, new Box(inside.x(), inside.y(), inside.width(), banner));
        super.extractRenderState(g);
        rows.draw(g);
        if (hint() == null) return;
        Explained pointed = rows.explained(g.mouseX(), g.mouseY());
        help.draw(g, font, pointed != null ? pointed : Explained.current(children()), hint());
    }

    // --------------------------------------------------------------------------------------- input

    @Override
    public Optional<GuiEventListener> getChildAt(double x, double y) {
        for (GuiEventListener child : children()) {
            if (child.isMouseOver(x, y) && !rows.hides(child, x, y)) return Optional.of(child);
        }
        return Optional.empty();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!rows.scrollable() || !window.contains(x, y)) return super.mouseScrolled(x, y, scrollX, scrollY);
        rows.scrollBy(scrollY > 0 ? -1 : scrollY < 0 ? 1 : 0);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (KeyCapture.mouse(event) || rows.pressBar(event) || super.mouseClicked(event, doubleClick)) return true;
        // Clicking away from a field leaves it, which is what commits what was typed.
        setFocused(null);
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return rows.dragBar(event) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        rows.releaseBar();
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (KeyCapture.key(event)) return true;
        if (AgalarHackClient.closesMenu(event, getFocused() instanceof UiField)) {
            ClientScreen.closeAll();
            return true;
        }
        int page = event.key() == InputConstants.KEY_PAGEUP ? -1 : event.key() == InputConstants.KEY_PAGEDOWN ? 1 : 0;
        if (page != 0 && rows.scrollable()) {
            rows.page(page);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public boolean keyReleased(KeyEvent event) { return KeyCapture.released(event) || super.keyReleased(event); }

    /** What was typed into a field and not entered yet is committed by leaving, as clicking away does. */
    @Override
    public void removed() {
        KeyCapture.cancel();
        setFocused(null);
        super.removed();
    }
}
