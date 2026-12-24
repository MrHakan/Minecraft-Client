package me.mrhakan.agalarhack.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.components.PanelLine;
import me.mrhakan.agalarhack.ui.components.RowPane;
import me.mrhakan.agalarhack.ui.components.ScrollModel;
import me.mrhakan.agalarhack.ui.components.UiButton;
import me.mrhakan.agalarhack.ui.components.UiField;
import me.mrhakan.agalarhack.ui.components.UiMotion;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Two panes: every module down the left, the settings of the selected one on the right. A click
 * selects, a right click switches, and nothing ever has to be opened or closed to compare two modules.
 */
public final class SplitGuiScreen extends Screen implements ClientScreen {
    private static final int PAD = 8, STRIP = 22;
    /* The module last worked on is the likeliest one to be wanted next. */
    private static String selectedName = "";

    /** A line of the list: a category's name, or one of its modules. */
    private record Entry(Category category, PanelLine line) { }

    private Box window = new Box(0, 0, 1, 1), list = window, pane = window;
    private final List<Entry> entries = new ArrayList<>();
    private final List<UiButton> paneActions = new ArrayList<>();
    private final ScrollModel scroll = new ScrollModel();
    private final RowPane rows = new RowPane(font, this::addWidget, this::say);
    private List<FormattedCharSequence> description = List.of();
    private String query = "";
    private UiField search;
    private String feedback = "";
    private boolean good, dirty, draggingBar;

    public SplitGuiScreen() { super(Translations.text("gui.title", "Agalar Hack")); }

    @Override public boolean isPauseScreen() { return false; }

    private Module selected() {
        Module module = AgalarHackClient.moduleManager.getModule(selectedName);
        return module != null ? module : AgalarHackClient.moduleManager.getModuleList().getFirst();
    }

    private void say(String message, boolean good) {
        feedback = message == null ? "" : message;
        this.good = good;
    }

    // -------------------------------------------------------------------------------------- layout

    @Override
    protected void init() {
        KeyCapture.cancel();
        Box most = Box.centred(width, height, 660, 430);
        // The settings end on a whole row, and the list takes what height that leaves.
        int around = 24 + 26 + STRIP + PAD;
        int fitted = Math.min(most.height(), around + RowPane.heightOf(RowPane.fitting(most.height() - around)));
        window = new Box(most.x(), most.y() + (most.height() - fitted) / 2, most.width(), fitted);
        int listWidth = Math.clamp((int) (window.width() * 0.34), 104, 180);
        int listTop = window.y() + PAD + 22, listRows = Math.max(1, (window.bottom() - STRIP - 4 - listTop) / PanelLine.HEIGHT);
        list = new Box(window.x() + PAD, listTop, listWidth - PAD - 4, listRows * PanelLine.HEIGHT);
        pane = new Box(window.x() + listWidth + 6, window.y(), window.width() - listWidth - 6 - PAD, window.height() - STRIP);

        search = new UiField(font, window.x() + PAD, window.y() + PAD, list.width() + 4, 17, Translations.string("gui.search", "Search modules"));
        search.hint(Translations.string("gui.search", "Search modules"));
        search.setValue(query);
        search.setResponder(text -> {
            if (text.equals(query)) return;
            query = text;
            scroll.reset();
            fillList();
        });
        addRenderableWidget(search);

        List<UiButton> tools = MenuTools.from(this).stream().map(tool -> UiButton.quiet(tool.title(), tool.open())).toList();
        int x = window.x() + 4, room = window.width() - 8;
        int wanted = tools.stream().mapToInt(UiButton::getWidth).sum();
        for (UiButton tool : tools) {
            int w = wanted <= room ? tool.getWidth() : tool.getWidth() * room / wanted;
            addRenderableWidget(tool.bounds(x, window.bottom() - STRIP + 2, w, 17));
            x += w;
        }
        fillList();
        fillPane();
    }

    @Override protected void setInitialFocus() { setInitialFocus(search); }

    private void fillList() {
        for (Entry entry : entries) if (entry.line != null) removeWidget(entry.line);
        entries.clear();
        var manager = AgalarHackClient.moduleManager;
        List<Module> modules = new ArrayList<>(query.isBlank() ? manager.getModuleList() : manager.searchModules(query.trim()));
        modules.sort(Comparator.comparing((Module module) -> module.getCategory())
                .thenComparing(module -> !module.getBooleanSetting("favorite", false))
                .thenComparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
        Category last = null;
        for (Module module : modules) {
            if (module.getCategory() != last) entries.add(new Entry(last = module.getCategory(), null));
            entries.add(new Entry(module.getCategory(), addWidget(PanelLine.module(list.x(), 0, list.width(), module)
                    .selectedWhen(() -> selected() == module).onClick(() -> select(module), module::toggle))));
        }
        scroll.layout(entries.size(), list.height() / PanelLine.HEIGHT);
        placeList();
    }

    private void select(Module module) {
        if (selected() == module) return;
        flush();
        selectedName = module.getName();
        say("", true);
        rows.toTop();
        fillPane();
    }

    private void fillPane() {
        rows.widgets().forEach(this::removeWidget);
        paneActions.forEach(this::removeWidget);
        paneActions.clear();
        KeyCapture.cancel();
        Module module = selected();
        description = font.split(Component.literal(module.getDescription()), pane.width() - 4);
        if (description.size() > 2) description = description.subList(0, 2);
        rows.begin(pane.x(), pane.width() - RowPane.BAR + 2);
        ModuleRows.fill(rows, module, this, this::say, () -> dirty = true);
        rows.fullRow(box -> {
            List<UiButton> buttons = ModuleRows.actions(module, this::say, this::fillPane);
            int each = (box.width() - 8) / buttons.size();
            for (int i = 0; i < buttons.size(); i++) buttons.get(i).bounds(box.x() + i * (each + 4), 3, each, UiButton.HEIGHT);
            return buttons;
        });
        int top = window.y() + 50;
        rows.layout(top, Math.min(rows.size(), RowPane.fitting(window.bottom() - STRIP - PAD - top)));
    }

    private void placeList() {
        double position = scroll.position(UiMotion.now());
        for (int i = 0; i < entries.size(); i++) {
            PanelLine line = entries.get(i).line;
            if (line == null) continue;
            line.setY(list.y() + (int) Math.round((i - position) * PanelLine.HEIGHT));
            line.setVisible(line.getBottom() > list.y() && line.getY() < list.bottom());
        }
    }

    // --------------------------------------------------------------------- what the tests look at

    public Box lineOf(Module module) {
        for (Entry entry : entries) {
            if (entry.line != null && entry.line.module() == module && entry.line.isVisible()) {
                return new Box(entry.line.getX(), entry.line.getY(), entry.line.getWidth(), entry.line.getHeight());
            }
        }
        return null;
    }

    public Module shown() { return selected(); }

    // ------------------------------------------------------------------------------------- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        if (minecraft.level == null) super.extractBackground(g);
        ClientUiTheme.dim(g, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        ClientUiTheme.window(g, window);
        int divider = pane.x() - 6;
        g.enableScissor(window.x(), window.y(), divider, window.bottom());
        ClientUiTheme.surface(g, window.x(), window.y(), window.width(), window.height(), ClientUiTheme.SIDEBAR, ClientUiTheme.BORDER);
        g.disableScissor();
        g.fill(divider, window.y() + 1, divider + 1, window.bottom() - STRIP, ClientUiTheme.BORDER);
        g.fill(window.x() + 1, window.bottom() - STRIP, window.right() - 1, window.bottom() - 1, ClientUiTheme.SIDEBAR);
        g.fill(window.x() + 1, window.bottom() - STRIP, window.right() - 1, window.bottom() - STRIP + 1, ClientUiTheme.BORDER);

        Module module = selected();
        ClientUiTheme.title(g, font, module.getName(), pane.x(), window.y() + 14, pane.width() - 40,
                module.isToggled() ? ClientUiTheme.category(module.getCategory().name) : ClientUiTheme.OFF);
        int note = pane.x() + 30 + font.width(ClientUiTheme.label(module.getName()));
        String aside = feedback.isBlank() ? module.getCategory().name : feedback;
        g.text(font, ClientUiTheme.truncate(font, aside, pane.right() - note), note, window.y() + 10,
                ClientUiTheme.onGround(feedback.isBlank() ? ClientUiTheme.MUTED : good ? ClientUiTheme.SUCCESS : ClientUiTheme.DANGER), false);
        for (int i = 0; i < description.size(); i++) {
            g.text(font, description.get(i), pane.x(), window.y() + 25 + i * 10, ClientUiTheme.ASIDE, false);
        }
        super.extractRenderState(g);
        rows.draw(g);
        drawList(g);
    }

    private void drawList(GuiGraphicsExtractor g) {
        placeList();
        double position = scroll.position(UiMotion.now());
        g.enableScissor(list.x(), list.y(), list.right(), list.bottom());
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (entry.line != null) {
                entry.line.extractRenderState(g);
                continue;
            }
            int y = list.y() + (int) Math.round((i - position) * PanelLine.HEIGHT);
            if (y + PanelLine.HEIGHT <= list.y() || y >= list.bottom()) continue;
            int glaze = ClientUiTheme.category(entry.category.name);
            ClientUiTheme.star(g, list.x() + 3, y + 8, 3, glaze);
            g.text(font, ClientUiTheme.label(entry.category.name), list.x() + 11, y + 4, ClientUiTheme.onGround(glaze), false);
        }
        if (entries.isEmpty()) g.text(font, ClientUiTheme.truncate(font, "No module matches", list.width()), list.x() + 2, list.y() + 6, ClientUiTheme.ASIDE, false);
        g.disableScissor();
        int[] thumb = scroll.thumb(list.height(), 14, UiMotion.now());
        if (thumb != null) g.fill(list.right() + 2, list.y() + thumb[0], list.right() + 4, list.y() + thumb[0] + thumb[1], draggingBar ? ClientUiTheme.MARKING : ClientUiTheme.ASIDE);
    }

    // --------------------------------------------------------------------------------------- input

    @Override
    public Optional<GuiEventListener> getChildAt(double x, double y) {
        for (GuiEventListener child : children()) {
            if (!child.isMouseOver(x, y) || rows.hides(child, x, y)) continue;
            if (child instanceof PanelLine && !list.contains(x, y)) continue;
            return Optional.of(child);
        }
        return Optional.empty();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (KeyCapture.mouse(event) || rows.pressBar(event)) return true;
        if (event.isLeftMouse() && scroll.scrollable() && new Box(list.right(), list.y(), 6, list.height()).contains(event.x(), event.y())) {
            draggingBar = true;
            return dragList(event);
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        setFocused(null);
        return false;
    }

    private boolean dragList(MouseButtonEvent event) {
        if (draggingBar) scroll.scrollTo(scroll.rowAt(event.y() - list.y(), list.height(), 14), UiMotion.now(), 0);
        return draggingBar;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return rows.dragBar(event) || dragList(event) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        rows.releaseBar();
        draggingBar = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int step = scrollY > 0 ? -1 : scrollY < 0 ? 1 : 0;
        if (pane.contains(x, y)) rows.scrollBy(step);
        else if (window.contains(x, y)) scroll.scrollBy(step * 3, UiMotion.now(), UiMotion.duration());
        else return super.mouseScrolled(x, y, scrollX, scrollY);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (KeyCapture.key(event)) return true;
        if (AgalarHackClient.closesMenu(event, getFocused() instanceof UiField)) {
            onClose();
            return true;
        }
        if (event.isEscape() && !query.isEmpty()) {
            search.setValue("");
            return true;
        }
        boolean inList = getFocused() == search || getFocused() instanceof PanelLine;
        if (inList && (event.isUp() || event.isDown())) {
            step(event.isDown() ? 1 : -1);
            return true;
        }
        if (getFocused() == search && event.key() == InputConstants.KEY_RETURN) {
            step(0);
            return true;
        }
        return super.keyPressed(event);
    }

    /** The arrow keys walk the list and show each module as they reach it. */
    private void step(int by) {
        List<Integer> stops = new ArrayList<>();
        int at = -1;
        for (int i = 0; i < entries.size(); i++) {
            PanelLine line = entries.get(i).line;
            if (line == null) continue;
            if (line == getFocused() || getFocused() == search && line.module() == selected() && query.isBlank()) at = stops.size();
            stops.add(i);
        }
        if (stops.isEmpty()) return;
        int next = stops.get(at < 0 ? 0 : Math.clamp(at + by, 0, stops.size() - 1));
        scroll.reveal(next, UiMotion.now(), UiMotion.duration());
        placeList();
        select(entries.get(next).line.module());
        setFocused(entries.get(next).line);
    }

    @Override public boolean keyReleased(KeyEvent event) { return KeyCapture.released(event) || super.keyReleased(event); }

    private void flush() {
        if (dirty) AgalarHackClient.SETTINGS_MANAGER.updateSettings();
        dirty = false;
    }

    @Override
    public void removed() {
        KeyCapture.cancel();
        setFocused(null);
        super.removed();
        flush();
    }
}
