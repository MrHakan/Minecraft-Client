package me.mrhakan.agalarhack.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.services.Translations;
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
 * The window most screens of this client are: a header with a way back, a scrolling list of rows, and
 * a footer of actions with room for a message.
 *
 * <p>A subclass says what its rows and actions are and never works out a coordinate. That is what
 * keeps the client usable at every GUI scale: the window gives way, the list scrolls and the footer
 * wraps, in one place, instead of each screen having its own arithmetic to get wrong.
 */
public abstract class WindowScreen extends Screen implements ClientScreen {
    protected static final int HEADER = 28, PAD = 10;

    protected final Screen parent;
    private final int wantedWidth, wantedHeight;
    protected Box window = new Box(0, 0, 1, 1);
    protected final RowPane rows = new RowPane(font, this::addWidget, this::say);
    private final List<UiButton> actions = new ArrayList<>();
    private final List<AbstractWidget> fixedWidgets = new ArrayList<>();
    private int banner;
    /** Whether messages fit to the left of the actions, or need a line of their own above them. */
    private boolean messageBeside;
    private String feedback = "";
    private int feedbackColor = ClientUiTheme.MUTED;

    protected WindowScreen(Screen parent, String title, int wantedWidth, int wantedHeight) {
        super(Component.literal(title));
        this.parent = parent;
        this.wantedWidth = wantedWidth;
        this.wantedHeight = wantedHeight;
    }

    @Override public Screen parentScreen() { return parent; }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    // -------------------------------------------------------------------------- what a screen says

    /** Adds the rows and actions. Called on every layout, so it must read current values. */
    protected abstract void build();

    /** Space between the header and the list for something of the screen's own. */
    protected int bannerHeight() { return 0; }

    protected void drawBanner(GuiGraphicsExtractor g, Box banner) { }

    /** The colour of the star in the header. */
    protected int emblem() { return ClientUiTheme.ACCENT; }

    /** Whether to keep room for messages by the actions. */
    protected boolean feedbackLine() { return true; }

    /** Whether the window shrinks to a short list. One whose rows come and go should keep its size. */
    protected boolean fitsContent() { return true; }

    /** Runs once everything has its place, for a screen that starts with something focused. */
    protected void laidOut() { }

    protected final void action(UiButton button) { actions.add(button); }

    /** A widget of the banner's, placed relative to the window as it is during {@link #build}. */
    protected final <T extends AbstractWidget> T fixed(T widget) {
        fixedWidgets.add(widget);
        return widget;
    }

    protected final void say(String message, boolean good) {
        feedback = message == null ? "" : message;
        feedbackColor = good ? ClientUiTheme.SUCCESS : ClientUiTheme.DANGER;
    }

    /** Lays the screen out again with current values, keeping the scroll position. */
    protected final void refresh() { rebuildWidgets(); }

    // -------------------------------------------------------------------------------------- layout

    @Override
    protected final void init() {
        KeyCapture.cancel();
        actions.clear();
        window = Box.centred(width, height, wantedWidth, wantedHeight);
        banner = bannerHeight();
        // Rows and actions are laid out for the window's width; only then is it known how tall it must be.
        rows.begin(window.x() + PAD, window.width() - PAD * 2 - RowPane.BAR);
        build();

        List<List<UiButton>> lines = wrapActions();
        messageBeside = lines.size() == 1 && window.width() - PAD * 2 - lineWidth(lines.getFirst()) >= 110;
        int footer = (lines.isEmpty() ? 0 : lines.size() * (UiButton.HEIGHT + 3) - 3) + (feedbackLine() && !messageBeside ? 11 : 0);
        int around = HEADER + banner + (footer == 0 ? 0 : footer + 7) + PAD;
        int visible = RowPane.fitting(window.height() - around);
        // The window ends where its content does, on a whole row, instead of trailing an empty strip.
        int shown = rows.size() == 0 ? 0 : fitsContent() ? Math.min(visible, rows.size()) : visible;
        int fitted = Math.min(window.height(), around + (shown == 0 ? 0 : RowPane.heightOf(shown)));
        int shift = (window.height() - fitted) / 2;
        window = new Box(window.x(), window.y() + shift, window.width(), fitted);
        rows.layout(window.y() + HEADER + banner, shown);

        for (AbstractWidget fixed : fixedWidgets) {
            fixed.setY(fixed.getY() + shift);
            addRenderableWidget(fixed);
        }
        fixedWidgets.clear();
        placeActions(lines);
        String back = parent == null ? Translations.string("gui.close", "Close") : Translations.string("gui.back", "Back");
        UiButton leave = UiButton.quiet(back, this::onClose);
        addRenderableWidget(leave.bounds(window.right() - PAD - leave.getWidth() + 4, window.y() + 5, leave.getWidth(), UiButton.HEIGHT));
        laidOut();
    }

    private int lineWidth(List<UiButton> line) {
        return line.stream().mapToInt(button -> Math.min(window.width() - PAD * 2, button.getWidth())).sum() + 4 * (line.size() - 1);
    }

    /** As many lines as a narrow window needs, in order. */
    private List<List<UiButton>> wrapActions() {
        int room = window.width() - PAD * 2;
        List<List<UiButton>> lines = new ArrayList<>();
        for (UiButton button : actions) {
            if (lines.isEmpty() || lineWidth(lines.getLast()) + 4 + Math.min(room, button.getWidth()) > room) lines.add(new ArrayList<>());
            lines.getLast().add(button);
        }
        return lines;
    }

    /** Right-aligned, with the last line on the window's bottom edge. */
    private void placeActions(List<List<UiButton>> lines) {
        int y = window.bottom() - PAD - lines.size() * (UiButton.HEIGHT + 3) + 3;
        for (List<UiButton> line : lines) {
            int x = window.right() - PAD - lineWidth(line);
            for (UiButton button : line) {
                int buttonWidth = Math.min(window.width() - PAD * 2, button.getWidth());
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
        ClientUiTheme.window(g, window);
        int middle = window.y() + 14;
        ClientUiTheme.star(g, window.x() + PAD + 6, middle, 6, emblem());
        g.text(font, ClientUiTheme.truncate(font, getTitle().getString(), window.width() - 110), window.x() + PAD + 19,
                middle - 4, ClientUiTheme.TEXT, false);
        g.fill(window.x() + 1, window.y() + HEADER - 5, window.right() - 1, window.y() + HEADER - 4, ClientUiTheme.BORDER);
        if (banner > 0) drawBanner(g, new Box(window.x() + PAD, window.y() + HEADER, window.width() - PAD * 2, banner));
        super.extractRenderState(g);
        rows.draw(g);
        if (feedbackLine() && !feedback.isBlank()) {
            int top = actions.stream().mapToInt(UiButton::getY).min().orElse(window.bottom() - PAD + 3);
            int room = messageBeside ? actions.stream().mapToInt(UiButton::getX).min().orElse(window.right()) - 8 - window.x() - PAD
                    : window.width() - PAD * 2;
            g.text(font, ClientUiTheme.truncate(font, feedback, room), window.x() + PAD,
                    messageBeside ? ClientUiTheme.textY(top, UiButton.HEIGHT) : top - 12, feedbackColor, false);
        }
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
