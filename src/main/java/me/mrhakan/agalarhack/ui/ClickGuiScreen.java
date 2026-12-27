package me.mrhakan.agalarhack.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.config.MenuCodec.Layout;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.MenuService;
import me.mrhakan.agalarhack.services.ScreenTransition;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.ModuleBrowse.Place;
import me.mrhakan.agalarhack.ui.ModuleBrowse.Sort;
import me.mrhakan.agalarhack.ui.components.Explained;
import me.mrhakan.agalarhack.ui.components.IconButton;
import me.mrhakan.agalarhack.ui.components.IconButton.Icon;
import me.mrhakan.agalarhack.ui.components.ModuleGrid;
import me.mrhakan.agalarhack.ui.components.ModuleRow;
import me.mrhakan.agalarhack.ui.components.RailItem;
import me.mrhakan.agalarhack.ui.components.UiChoice;
import me.mrhakan.agalarhack.ui.components.UiField;
import me.mrhakan.agalarhack.ui.components.UiMotion;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * The module menu: where to look on the left, the modules beside it, and the settings of one of them once they are asked for.
 *
 * <p>A click on a module switches it; a right click, or the arrow at its end, opens its settings beside
 * the list; the middle button binds its key. The search has the keyboard from the start, looks everywhere, and
 * Enter switches the first thing it found: opening the menu and typing "fly", Enter is the whole way.
 */
public final class ClickGuiScreen extends Screen implements ClientScreen {
    /** With less than this between the edges the settings take the place of the list, and with less than the other that of the rail. */
    private static final int BESIDE_LIST = 400, BESIDE_RAIL = 560;
    private static final int TOP = 23, FIELD = 17;
    private static final List<Place> CHOICES = List.of(Place.ALL, Place.ON, Place.FAVORITES, Place.KEYS);

    /* How the list is arranged is a preference, so it outlives the screen; what was searched is not. */
    private static Place place = Place.ALL;
    private static Sort sort = Sort.NAME;

    private String query = "";
    private Module opened;
    /** Where the stripe behind the chosen place slides from, and since when. */
    private Place cameFrom = place;
    private long changedAt = UiMotion.now();

    private final MenuFrame frame = new MenuFrame();
    private Box rail = new Box(0, 0, 1, 1), pane = rail;
    private int railStep = 1;
    private int[] railTops = new int[CHOICES.size() + Category.values().length];
    private boolean railShown, listShown;
    private UiField search;
    private final ModuleGrid grid = new ModuleGrid(font, this::addWidget, this::removeWidget);
    private final SettingsPane settings = new SettingsPane(this, font, this::addRenderableWidget, this::addWidget, this::removeWidget, this::say);

    public ClickGuiScreen() { this(null); }

    /** @param opened the module whose settings are open from the start, or null */
    public ClickGuiScreen(Module opened) {
        super(Translations.text("gui.title", "Agalar Hack"));
        this.opened = opened;
    }

    @Override public boolean isPauseScreen() { return false; }

    // -------------------------------------------------------------------------------------- layout

    @Override
    protected void init() {
        KeyCapture.cancel();
        frame.layout(font, width, height, MenuTools.Place.MODULES, this, this::addRenderableWidget);
        Box inside = frame.inside();
        boolean open = opened != null;
        railShown = !open || inside.width() >= BESIDE_RAIL;
        listShown = !open || inside.width() >= BESIDE_LIST;
        int left = inside.x();
        rail = new Box(left, inside.y(), railWidth(), inside.height());
        if (railShown) {
            layoutRail();
            left = rail.right() + 9;
        }
        search = null;
        if (listShown) {
            int right = open ? left + Math.clamp((int) (inside.width() * 0.33), 146, 180) : inside.right();
            layoutList(new Box(left, inside.y(), right - left, inside.height()), !open);
            left = right + 10;
        } else grid.fill(List.of(), module -> null);
        if (open) {
            pane = new Box(left, inside.y(), inside.right() - left, inside.height());
            settings.show(opened, pane);
            addRenderableWidget(new IconButton(pane.x(), pane.y() + 1, 16, Icon.BACK, "Close settings", "Back to the list. Esc does the same", this::closeSettings));
        }
    }

    /** @param tools whether there is room for more than the search over the list */
    private void layoutList(Box box, boolean tools) {
        int fieldRight = box.right();
        if (tools) {
            fieldRight -= IconButton.WIDTH;
            addRenderableWidget(new IconButton(fieldRight, box.y(), FIELD, Icon.COLUMNS, "Columns", "Shows every category as a column of its own, to be dragged where you like",
                    () -> minecraft.gui.setScreen(ClientServices.require(MenuService.class).choose(Layout.PANELS))));
            int chip = box.width() >= 320 ? 92 : 58;
            fieldRight -= chip + 3;
            addRenderableWidget(new UiChoice(fieldRight, box.y(), chip, FIELD, Translations.string("gui.sort", "Sort"), Sort.titles(), () -> sort.title,
                    choice -> { sort = Sort.of(choice); rearranged(); }).labelled());
            fieldRight -= 4;
        }
        String hint = Translations.string("gui.search", "Search modules");
        search = new UiField(font, box.x(), box.y(), fieldRight - box.x(), FIELD, hint).hint(hint);
        search.setMaxLength(64);
        search.setValue(query);
        search.setResponder(text -> {
            if (text.equals(query)) return;
            query = text;
            grid.toTop();
            fillList();
        });
        addRenderableWidget(search);
        grid.place(new Box(box.x(), box.y() + TOP, box.width(), box.height() - TOP));
        fillList();
    }

    @Override protected void setInitialFocus() { if (search != null) setInitialFocus(search); }

    /** As wide as its longest name with a number clear of it, which depends on the font. */
    private int railWidth() {
        int widest = 0;
        for (Category category : Category.values()) widest = Math.max(widest, font.width(category.name));
        return Math.clamp(widest + 20 + RailItem.SPACE + font.width("88"), 78, 104);
    }

    private void layoutRail() {
        List<Category> shown = Arrays.stream(Category.values())
                .filter(category -> AgalarHackClient.moduleManager.getModuleList().stream().anyMatch(module -> module.getCategory() == category)).toList();
        int gap = 7, entries = CHOICES.size() + shown.size();
        railStep = Math.clamp((rail.height() - gap) / entries, 11, 17);
        String[] names = { Translations.string("gui.all", "All"), Translations.string("gui.on", "On"), Translations.string("gui.favorites", "Favorites"), Translations.string("gui.keys", "With a key") };
        int y = rail.y();
        for (int i = 0; i < CHOICES.size(); i++, y += railStep) addRail(names[i], CHOICES.get(i), null, y);
        y += gap;
        for (Category category : shown) {
            addRail(category.name, Place.of(category), category.name, y);
            y += railStep;
        }
    }

    private void addRail(String label, Place where, String category, int y) {
        railTops[slot(where)] = y;
        addRenderableWidget(new RailItem(rail.x(), y, rail.width(), railStep, label, category, () -> query.isBlank() && place.equals(where), () -> count(where), () -> choose(where)));
    }

    private static int slot(Place where) { return where.kind() == Place.Kind.CATEGORY ? CHOICES.size() + where.category().ordinal() : CHOICES.indexOf(where); }

    /** How many are on in a category, and how many there are of a choice. Everything needs no number. */
    private static int count(Place where) {
        if (where.equals(Place.ALL)) return 0;
        int count = 0;
        for (Module module : AgalarHackClient.moduleManager.getModuleList()) {
            if (switch (where.kind()) {
                case FAVORITES -> module.getBooleanSetting("favorite", false);
                case KEYS -> !module.getChord().unbound();
                case CATEGORY -> module.isToggled() && module.getCategory() == where.category();
                default -> module.isToggled();
            }) count++;
        }
        return count;
    }

    private void choose(Place where) {
        // A search looks everywhere, so going somewhere ends it.
        if (!query.isEmpty() && search != null) search.setValue("");
        if (where.equals(place)) return;
        cameFrom = place;
        place = where;
        rearranged();
    }

    private void rearranged() {
        changedAt = UiMotion.now();
        grid.toTop();
        fillList();
    }

    private void fillList() {
        List<ModuleBrowse.Item<Module>> found = AgalarHackClient.moduleManager.searchModules(query.trim()).stream().map(ClickGuiScreen::item).toList();
        boolean mixed = !query.isBlank() || place.kind() != Place.Kind.CATEGORY && place.kind() != Place.Kind.ALL && sort != Sort.CATEGORY;
        grid.fill(ModuleBrowse.arrange(found, query, place, sort), module -> new ModuleRow(0, 0, 1, module, mixed ? module.getCategory().name : "",
                () -> opened == module, module::toggle, () -> openSettings(module), message -> say(message, true)));
        ModuleRow first = grid.first();
        if (first != null && !query.isBlank()) first.offeredWhen(() -> getFocused() == search);
    }

    private static ModuleBrowse.Item<Module> item(Module module) {
        return new ModuleBrowse.Item<>(module.getName(), module.getCategory(), module.isToggled(), module.getBooleanSetting("favorite", false), !module.getChord().unbound(),
                module.getNumberSetting("lastUsed", 0), module);
    }

    private void openSettings(Module module) {
        boolean beside = opened != null;
        opened = module;
        if (beside && listShown) {
            settings.show(module, pane);
            return;
        }
        rebuildWidgets();
        ModuleRow row = grid.rowOf(module);
        if (row != null) grid.reveal(row);
    }

    private void closeSettings() {
        Module module = opened;
        opened = null;
        settings.close();
        rebuildWidgets();
        ModuleRow row = grid.rowOf(module);
        if (row != null) grid.reveal(row);
    }

    private void say(String message, boolean good) { frame.help.say(message, good); }

    // --------------------------------------------------------------------- what the tests look at

    /** Where the row of a category is: 0 for all of them, and from 1 on in their own order. */
    public int categoryRowY(int index) { return railTops[index <= 0 ? 0 : Math.min(CHOICES.size() + index - 1, railTops.length - 1)]; }
    public int categoryRowHeight() { return railStep; }
    public int categoryRowX() { return rail.x() + rail.width() / 2; }

    /** Where the stripe is drawn this instant, which is the whole of what the transition does. */
    public int stripeY() { return (int) Math.round(ScreenTransition.between(railTops[slot(cameFrom)], railTops[slot(place)], progress())); }

    /**
     * How strongly the list is still veiled, 0 once settled. The veil is drawn over the top and moves
     * nothing, so a module is always where it answers clicks.
     */
    public double contentVeil() { return 1 - ScreenTransition.ease(progress()); }

    /** The modules currently listed, in order. */
    public List<Module> listed() { return grid.modules(); }

    /** The module whose settings are open, or null. */
    public Module opened() { return opened; }

    private double progress() { return ScreenTransition.progress(UiMotion.now() - changedAt, UiMotion.duration()); }

    // ------------------------------------------------------------------------------------- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        if (minecraft.level == null) super.extractBackground(g);
        ClientUiTheme.dim(g, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        frame.draw(g);
        if (railShown && query.isBlank()) ClientUiTheme.row(g, rail.x(), stripeY(), rail.width(), railStep, false, true);
        super.extractRenderState(g);
        if (listShown) drawList(g);
        if (opened != null) {
            if (listShown) g.fill(pane.x() - 6, pane.y(), pane.x() - 5, pane.bottom(), ClientUiTheme.withAlpha(ClientUiTheme.ASIDE, 0x50));
            settings.draw(g, IconButton.WIDTH - 5);
        }
        frame.drawFoot(g, font, explained(g.mouseX(), g.mouseY()), opened != null ? opened.getDescription()
                : "Click a module to switch it. Right click opens its settings, the middle button gives it a key");
    }

    private void drawList(GuiGraphicsExtractor g) {
        grid.draw(g);
        Box view = grid.view();
        double veil = contentVeil();
        if (veil > 0.01) g.fill(view.x(), view.y(), view.right(), view.bottom(), ClientUiTheme.withAlpha(ClientUiTheme.BACKGROUND, (int) Math.round(veil * 255)));
        if (!grid.isEmpty()) return;
        String reason = !query.isBlank() ? "No module matches \u201C" + query.trim() + "\u201D" : switch (place.kind()) {
            case ON -> "Nothing is on";
            case FAVORITES -> "No favorites yet. A module's settings make it one";
            case KEYS -> "No module has a key yet";
            default -> "Nothing here";
        };
        int y = view.y() + 12;
        for (var line : font.split(net.minecraft.network.chat.Component.literal(reason), view.width() - 16)) {
            g.text(font, line, view.x() + (view.width() - font.width(line)) / 2, y, ClientUiTheme.ASIDE, false);
            y += 11;
        }
    }

    private Explained explained(double x, double y) {
        if (settings.contains(x, y)) {
            Explained own = settings.explained(x, y);
            if (own != null) return own;
        }
        Explained pointed = Explained.current(children());
        if (pointed != null) return pointed;
        if (opened != null) return settings.explained(x, y);
        return !query.isBlank() && getFocused() == search ? grid.first() : null;
    }

    // --------------------------------------------------------------------------------------- input

    @Override
    public Optional<GuiEventListener> getChildAt(double x, double y) {
        for (GuiEventListener child : children()) {
            if (child.isMouseOver(x, y) && !grid.hides(child, x, y) && !settings.rows().hides(child, x, y)) return Optional.of(child);
        }
        return Optional.empty();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int step = scrollY > 0 ? -1 : scrollY < 0 ? 1 : 0;
        if (settings.contains(x, y)) settings.rows().scrollBy(step);
        else if (listShown && frame.window().contains(x, y)) grid.scrollBy(step * 2);
        else return super.mouseScrolled(x, y, scrollX, scrollY);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (KeyCapture.mouse(event) || listShown && grid.press(event) || opened != null && settings.rows().pressBar(event)) return true;
        if (super.mouseClicked(event, doubleClick)) return true;
        // Clicking away from a field leaves it, which is what commits what was typed.
        if (getFocused() != search) setFocused(null);
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return grid.drag(event) || settings.rows().dragBar(event) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        grid.release();
        settings.rows().releaseBar();
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (KeyCapture.key(event)) return true;
        if (AgalarHackClient.closesMenu(event, getFocused() instanceof UiField)) {
            onClose();
            return true;
        }
        if (event.isEscape() && opened != null) {
            closeSettings();
            return true;
        }
        if (event.isEscape() && !query.isEmpty()) {
            search.setValue("");
            return true;
        }
        if (search != null && getFocused() == search && !grid.isEmpty()) {
            boolean enter = event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER;
            if (enter && !query.isBlank()) {
                grid.first().onPress(event);
                return true;
            }
            if (enter || event.isDown()) {
                focus(grid.first());
                return true;
            }
        }
        if (getFocused() instanceof ModuleRow row && (event.isUp() || event.isDown() || event.isLeft() || event.isRight())) {
            ModuleRow next = grid.next(row, event);
            if (next == null) setFocused(search);
            else focus(next);
            return true;
        }
        int page = event.key() == InputConstants.KEY_PAGEUP ? -1 : event.key() == InputConstants.KEY_PAGEDOWN ? 1 : 0;
        if (page != 0) {
            if (opened != null) settings.rows().page(page);
            else grid.page(page);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public boolean keyReleased(KeyEvent event) { return KeyCapture.released(event) || super.keyReleased(event); }

    @Override
    public void removed() {
        KeyCapture.cancel();
        if (opened != null) setFocused(null);
        super.removed();
        settings.flush();
    }

    /** Arrow keys walk the whole list, including the part that is scrolled away. */
    private void focus(ModuleRow row) {
        grid.reveal(row);
        setFocused(row);
    }
}
