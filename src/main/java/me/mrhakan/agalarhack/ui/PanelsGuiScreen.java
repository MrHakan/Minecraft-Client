package me.mrhakan.agalarhack.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.config.MenuCodec;
import me.mrhakan.agalarhack.managers.Settings.SettingSpec;
import me.mrhakan.agalarhack.managers.Settings.SettingType;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.MenuService;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.config.MenuCodec.Layout;
import me.mrhakan.agalarhack.ui.components.Explained;
import me.mrhakan.agalarhack.ui.components.HelpLine;
import me.mrhakan.agalarhack.ui.components.IconButton;
import me.mrhakan.agalarhack.ui.components.IconButton.Icon;
import me.mrhakan.agalarhack.ui.components.ModuleRow;
import me.mrhakan.agalarhack.ui.components.PanelLine;
import me.mrhakan.agalarhack.ui.components.PanelSlider;
import me.mrhakan.agalarhack.ui.components.ScrollModel;
import me.mrhakan.agalarhack.ui.components.UiField;
import me.mrhakan.agalarhack.ui.components.UiMotion;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * The menu of the classic clients: a column for each category, dragged by its title to wherever it
 * suits. Left click switches a module, right click unfolds its settings underneath it, and the middle
 * button binds its key. Nothing here ever opens over the game but the columns themselves.
 */
public final class PanelsGuiScreen extends Screen implements ClientScreen {
    private static final int TITLE = 15, GAP = 6, BAR = 17;
    /** Narrower than this, too many names are cut off. */
    private static final int NARROWEST = 96, WIDEST = 124;
    /* Which modules are unfolded is remembered for as long as the game runs. */
    private static final Set<String> UNFOLDED = new HashSet<>();

    private final class Panel {
        final Category category;
        final ScrollModel scroll = new ScrollModel();
        final List<AbstractWidget> lines = new ArrayList<>();
        /** Where it is, how many lines it shows, and how many it may show there. */
        int x, y, shown, room;
        boolean open = true;

        Panel(Category category) { this.category = category; }

        Box title() { return new Box(x, y, panelWidth, TITLE); }
        Box body() { return new Box(x, y + TITLE, panelWidth, shown * PanelLine.HEIGHT); }
        Box all() { return new Box(x, y, panelWidth, TITLE + shown * PanelLine.HEIGHT); }
    }

    private final MenuService menus = ClientServices.require(MenuService.class);
    /** Bottom to top. */
    private final List<Panel> panels = new ArrayList<>();
    private int panelWidth = 100, top, bottom;
    private final HelpLine help = new HelpLine();
    private String query = "";
    private UiField search;
    private Panel dragging;
    private double grabX, grabY;
    private int startX, startY;
    private boolean dirty;

    public PanelsGuiScreen() { super(Translations.text("gui.title", "Agalar Hack")); }

    @Override public boolean isPauseScreen() { return false; }

    // -------------------------------------------------------------------------------------- layout

    @Override
    protected void init() {
        KeyCapture.cancel();
        layoutBar();
        if (panels.isEmpty()) {
            for (Category category : Category.values()) {
                if (AgalarHackClient.moduleManager.getModuleList().stream().anyMatch(module -> module.getCategory() == category)) {
                    panels.add(new Panel(category));
                }
            }
        }
        int lines = Math.min(4, Explained.lines(font, AgalarHackClient.moduleManager.getModuleList().stream().map(Module::getDescription).toList(), width - 16));
        bottom = height - HelpLine.heightOf(lines) - 3;
        help.place(new Box(8, bottom, width - 16, height - bottom));
        List<Panel> ordered = new ArrayList<>(panels);
        ordered.sort(Comparator.comparing(panel -> panel.category));
        int abreast = Math.clamp((width - GAP) / (NARROWEST + GAP), 1, ordered.size());
        panelWidth = Math.min(WIDEST, (width - GAP * (abreast + 1)) / abreast);
        var plan = ColumnPlan.stack(ordered.stream().map(panel -> of(panel.category).size()).toList(), abreast, bottom - top - GAP, TITLE, PanelLine.HEIGHT, GAP);
        int left = (width - abreast * panelWidth - (abreast - 1) * GAP) / 2;
        for (int i = 0; i < ordered.size(); i++) {
            Panel panel = ordered.get(i);
            MenuCodec.Panel saved = menus.panel(panel.category.name);
            var spot = plan.get(i);
            panel.x = saved == null ? left + spot.column() * (panelWidth + GAP) : saved.x();
            panel.y = saved == null ? top + spot.y() : saved.y();
            panel.open = saved == null || saved.open();
            keepOnScreen(panel);
            panel.room = saved == null ? spot.rows() : roomBelow(panel);
            refill(panel);
        }
    }

    private static List<Module> of(Category category) {
        return AgalarHackClient.moduleManager.getModuleList().stream().filter(module -> module.getCategory() == category).toList();
    }

    private int roomBelow(Panel panel) { return Math.max(1, (bottom - GAP - panel.y - TITLE) / PanelLine.HEIGHT); }

    /** The tabs in the place they have in the window, and the search. */
    private void layoutBar() {
        int icons = IconButton.WIDTH * (menus.arranged() ? 2 : 1), searchWidth = 110;
        boolean oneLine = width >= 440;
        int y = oneLine ? 3 : 3 + BAR + 3, right = width - GAP;
        MenuTools.tabs(oneLine ? 24 : 4, 3, oneLine ? width - 24 - searchWidth - icons - GAP - 8 : width - 8, MenuTools.Place.MODULES, this, this::addRenderableWidget);
        addRenderableWidget(new IconButton(right -= IconButton.WIDTH, y, BAR, Icon.WINDOW, "Window", "Shows the modules in one window, with their settings beside them",
                () -> minecraft.gui.setScreen(menus.choose(Layout.WINDOW))));
        if (menus.arranged()) addRenderableWidget(new IconButton(right -= IconButton.WIDTH, y, BAR, Icon.TIDY, "Tidy up", "Puts the columns back where they were before any of them was moved", () -> {
            menus.forgetPanels();
            rebuildWidgets();
        }));
        String hint = Translations.string("gui.search", "Search modules");
        int x = oneLine ? right - 3 - searchWidth : GAP;
        search = new UiField(font, x, y, right - 3 - x, BAR, hint).hint(hint);
        search.setValue(query);
        search.setResponder(text -> {
            if (text.equals(query)) return;
            query = text;
            for (Panel panel : panels) {
                panel.scroll.reset();
                refill(panel);
            }
        });
        addRenderableWidget(search);
        top = y + BAR + GAP;
    }

    @Override protected void setInitialFocus() { setInitialFocus(search); }

    /** The title always stays within reach, whatever the window has been resized to. */
    private void keepOnScreen(Panel panel) {
        panel.x = Math.clamp(panel.x, 0, Math.max(0, width - panelWidth));
        panel.y = Math.clamp(panel.y, 0, Math.max(0, height - TITLE - PanelLine.HEIGHT));
    }

    private void refill(Panel panel) {
        panel.lines.forEach(this::removeWidget);
        panel.lines.clear();
        if (!panel.open) {
            panel.shown = 0;
            return;
        }
        List<Module> modules = new ArrayList<>(AgalarHackClient.moduleManager.searchModules(query.trim()));
        modules.removeIf(module -> module.getCategory() != panel.category);
        modules.sort(Comparator.comparing((Module module) -> !module.getBooleanSetting("favorite", false))
                .thenComparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
        for (Module module : modules) {
            boolean unfolded = UNFOLDED.contains(module.getName());
            panel.lines.add(PanelLine.module(panel.x, 0, panelWidth, module).folds(unfolded).telling(message -> help.say(message, true)).onClick(module::toggle, () -> {
                if (!UNFOLDED.remove(module.getName())) UNFOLDED.add(module.getName());
                refill(panel);
            }));
            if (unfolded) unfold(panel, module);
        }
        panel.lines.forEach(this::addWidget);
        panel.shown = Math.min(panel.lines.size(), Math.max(1, panel.room));
        panel.scroll.layout(panel.lines.size(), Math.max(1, panel.shown));
        place(panel);
    }

    private void unfold(Panel panel, Module module) {
        List<AbstractWidget> lines = panel.lines;
        int x = panel.x;
        Runnable changed = () -> dirty = true;
        lines.add(PanelLine.setting(x, 0, panelWidth, "Key", () -> KeyCapture.label(module), null)
                .explain("Click, then press a key. Backspace removes it, Esc leaves it as it was.")
                .onClick(() -> KeyCapture.begin(module, message -> help.say(message, true)), () -> { }));
        if (ModuleRows.hasColor(module)) {
            lines.add(PanelLine.setting(x, 0, panelWidth, "Color",
                    () -> me.mrhakan.agalarhack.ui.components.ColorValue.hex(ModuleRows.color(module)).substring(0, 7), null)
                    .onClick(() -> ModuleRows.pickColor(module, this, changed), () -> { }));
        }
        for (ModuleRows.Part part : ModuleRows.parts(ModuleRows.own(module))) {
            if (!part.title().isEmpty()) {
                lines.add(PanelLine.heading(x, 0, panelWidth, part.title(), () -> part.open(module) ? "" : part.summary(module), part.open(module)).explain(part.help()).onClick(() -> {
                    part.turn(module);
                    refill(panel);
                }, () -> { }));
            }
            if (part.open(module)) settings(panel, module, part.specs(), changed);
        }
    }

    private void settings(Panel panel, Module module, List<SettingSpec> specs, Runnable changed) {
        List<AbstractWidget> lines = panel.lines;
        int x = panel.x;
        for (SettingSpec spec : specs) {
            String name = spec.getName(), title = SettingLabels.humanize(name), explanation = spec.getDescription(), fine = SettingLabels.fine(spec);
            Object current = module.settings.getSetting(name);
            java.util.function.Consumer<Object> set = value -> { module.settings.setSetting(name, value); changed.run(); };
            if (spec.getType() == SettingType.BOOLEAN) {
                java.util.function.BooleanSupplier on = () -> Boolean.TRUE.equals(module.settings.getSetting(name));
                lines.add(PanelLine.setting(x, 0, panelWidth, title, null, on).explain(explanation, fine).onClick(() -> set.accept(!on.getAsBoolean()), () -> { }));
            } else if (spec.getType() == SettingType.CHOICE) {
                java.util.function.Supplier<String> value = () -> String.valueOf(module.settings.getSetting(name));
                lines.add(PanelLine.setting(x, 0, panelWidth, title, value, null).explain(explanation, fine).onClick(
                        () -> set.accept(me.mrhakan.agalarhack.ui.components.UiChoice.step(spec.getChoices(), value.get(), 1)),
                        () -> set.accept(me.mrhakan.agalarhack.ui.components.UiChoice.step(spec.getChoices(), value.get(), -1))));
            } else if (SettingLabels.ranged(spec)) {
                lines.add(new PanelSlider(x, 0, panelWidth, title, explanation, fine, spec.getMin(), spec.getMax(), SettingLabels.number(current), set::accept));
            } else {
                UiField field = new UiField(font, x, 0, panelWidth, PanelLine.HEIGHT, title).hint(title);
                field.setMaxLength(256);
                field.show(SettingLabels.value(current));
                field.onCommit(text -> {
                    try { set.accept(module.settings.parseSettingValue(name, text.trim())); }
                    catch (IllegalArgumentException invalid) { field.show(SettingLabels.value(module.settings.getSetting(name))); }
                });
                field.explain(explanation);
                lines.add(field);
            }
        }
    }

    private void place(Panel panel) {
        double position = panel.scroll.position(UiMotion.now());
        Box body = panel.body();
        for (int i = 0; i < panel.lines.size(); i++) {
            AbstractWidget line = panel.lines.get(i);
            int y = body.y() + (int) Math.round((i - position) * PanelLine.HEIGHT);
            boolean field = line instanceof UiField;
            line.setX(panel.x + (field ? UiField.PAD_X : 0));
            line.setY(y + (field ? (PanelLine.HEIGHT - 8) / 2 : 0));
            line.setVisible(y + PanelLine.HEIGHT > body.y() && y < body.bottom());
        }
    }

    // --------------------------------------------------------------------- what the tests look at

    /** Where a module's line is, or null when it is folded away or scrolled out of its panel. */
    public Box lineOf(Module module) {
        for (Panel panel : panels) {
            for (AbstractWidget line : panel.lines) {
                if (line instanceof PanelLine candidate && candidate.module() == module && line.isVisible()) {
                    return new Box(line.getX(), line.getY(), line.getWidth(), line.getHeight());
                }
            }
        }
        return null;
    }

    /** Where a category's title is. */
    public Box titleOf(Category category) {
        return panels.stream().filter(panel -> panel.category == category).findFirst().map(Panel::title).orElse(null);
    }

    // ------------------------------------------------------------------------------------- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        if (minecraft.level == null) super.extractBackground(g);
        // As dark as behind the window, or a bright sky shines through between the columns.
        ClientUiTheme.dim(g, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int bar = ClientUiTheme.withAlpha(ClientUiTheme.BACKGROUND, 0xF0);
        g.fill(0, 0, width, top - GAP + 2, bar);
        g.fill(0, bottom, width, height, bar);
        if (width >= 440) ClientUiTheme.mark(g, 12, 11, 6);
        super.extractRenderState(g);
        for (Panel panel : panels) draw(g, panel);
        Panel under = panelAt(g.mouseX(), g.mouseY());
        help.draw(g, font, Explained.current(under != null ? under.lines : children()), under != null && under.title().contains(g.mouseX(), g.mouseY())
                ? "Drag a column by its name. A right click on it folds it up" : "Click a module to switch it. Right click unfolds its settings, the middle button gives it a key");
    }

    private void draw(GuiGraphicsExtractor g, Panel panel) {
        place(panel);
        Box all = panel.all(), body = panel.body();
        int glaze = ClientUiTheme.category(panel.category.name);
        ClientUiTheme.window(g, new Box(all.x() - 1, all.y() - 1, all.width() + 2, all.height() + 2));
        ClientUiTheme.star(g, all.x() + 8, all.y() + 7, 3, glaze);
        Explained.rule(g, all.x() + 4, all.y() + TITLE - 2, all.right() - 4);
        int on = 0;
        for (Module module : AgalarHackClient.moduleManager.getModuleList()) if (module.getCategory() == panel.category && module.isToggled()) on++;
        String count = on == 0 ? "" : Integer.toString(on);
        g.text(font, count, all.right() - 5 - font.width(count), all.y() + 4, ClientUiTheme.ASIDE, false);
        g.text(font, ClientUiTheme.label(font, panel.category.name, panelWidth - 30), all.x() + 16, all.y() + 4, ClientUiTheme.HEADING, false);

        g.enableScissor(body.x(), body.y(), body.right(), body.bottom());
        for (AbstractWidget line : panel.lines) line.extractRenderState(g);
        g.disableScissor();
        // A list that goes on fades out over an arrow, which is seen without looking for a scroll bar.
        if (panel.scroll.top() < panel.scroll.maximum()) {
            g.fillGradient(body.x(), body.bottom() - PanelLine.HEIGHT, body.right(), body.bottom(), ClientUiTheme.withAlpha(ClientUiTheme.BACKGROUND, 0), ClientUiTheme.withAlpha(ClientUiTheme.BACKGROUND, 0xC0));
            ModuleRow.arrowDown(g, body.right() - 12, body.bottom() - 6, ClientUiTheme.ASIDE);
        }
        int[] thumb = panel.scroll.thumb(body.height(), 10, UiMotion.now());
        if (thumb != null) g.fill(body.right() - 1, body.y() + thumb[0], body.right(), body.y() + thumb[0] + thumb[1], body.contains(g.mouseX(), g.mouseY()) ? ClientUiTheme.MARKING : ClientUiTheme.withAlpha(ClientUiTheme.ASIDE, 0x70));
    }

    // --------------------------------------------------------------------------------------- input

    private Panel panelAt(double x, double y) {
        for (int i = panels.size() - 1; i >= 0; i--) if (panels.get(i).all().contains(x, y)) return panels.get(i);
        return null;
    }

    /** Panels may overlap, and only the one on top answers. */
    @Override
    public Optional<GuiEventListener> getChildAt(double x, double y) {
        Panel panel = panelAt(x, y);
        if (panel == null) return super.getChildAt(x, y).filter(child -> panels.stream().noneMatch(other -> other.lines.contains(child)));
        for (AbstractWidget line : panel.lines) if (line.isMouseOver(x, y) && panel.body().contains(x, y)) return Optional.of(line);
        return Optional.empty();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (KeyCapture.mouse(event)) return true;
        Panel panel = panelAt(event.x(), event.y());
        if (panel != null) {
            panels.remove(panel);
            panels.add(panel);
            if (panel.title().contains(event.x(), event.y())) {
                if (event.isRightMouse()) {
                    panel.open = !panel.open;
                    remember(panel);
                    refill(panel);
                } else if (event.isLeftMouse()) {
                    dragging = panel;
                    startX = panel.x;
                    startY = panel.y;
                    grabX = event.x() - panel.x;
                    grabY = event.y() - panel.y;
                }
                return true;
            }
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        setFocused(null);
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        dragging.x = (int) Math.round(event.x() - grabX);
        dragging.y = (int) Math.round(event.y() - grabY);
        keepOnScreen(dragging);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != null) {
            Panel panel = dragging;
            dragging = null;
            // A click on the title is not a decision about where the panel goes.
            boolean first = !menus.arranged();
            if (panel.x != startX || panel.y != startY) remember(panel);
            panel.room = panel.x == startX && panel.y == startY ? panel.room : roomBelow(panel);
            refill(panel);
            // From now on there is something to tidy up.
            if (first && menus.arranged()) rebuildWidgets();
            return true;
        }
        return super.mouseReleased(event);
    }

    private void remember(Panel panel) { menus.place(panel.category.name, new MenuCodec.Panel(panel.x, panel.y, panel.open)); }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        Panel panel = panelAt(x, y);
        if (panel == null) return super.mouseScrolled(x, y, scrollX, scrollY);
        panel.scroll.scrollBy(scrollY > 0 ? -2 : scrollY < 0 ? 2 : 0, UiMotion.now(), UiMotion.duration());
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
        if (getFocused() instanceof PanelLine line && (event.isUp() || event.isDown())) {
            for (Panel panel : panels) {
                int index = panel.lines.indexOf(line);
                if (index < 0) continue;
                int next = Math.clamp(index + (event.isDown() ? 1 : -1), 0, panel.lines.size() - 1);
                panel.scroll.reveal(next, UiMotion.now(), UiMotion.duration());
                place(panel);
                setFocused(panel.lines.get(next));
                return true;
            }
        }
        if (getFocused() == search && (event.isDown() || event.key() == InputConstants.KEY_RETURN)) {
            for (Panel panel : panels) {
                if (panel.lines.isEmpty()) continue;
                setFocused(panel.lines.get(panel.scroll.top()));
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override public boolean keyReleased(KeyEvent event) { return KeyCapture.released(event) || super.keyReleased(event); }

    @Override
    public void removed() {
        KeyCapture.cancel();
        setFocused(null);
        super.removed();
        if (dirty) AgalarHackClient.SETTINGS_MANAGER.updateSettings();
        dirty = false;
    }
}
