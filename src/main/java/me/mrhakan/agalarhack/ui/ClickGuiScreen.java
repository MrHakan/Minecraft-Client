package me.mrhakan.agalarhack.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ScreenTransition;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.components.ModuleCard;
import me.mrhakan.agalarhack.ui.components.RailItem;
import me.mrhakan.agalarhack.ui.components.ScrollModel;
import me.mrhakan.agalarhack.ui.components.UiChoice;
import me.mrhakan.agalarhack.ui.components.UiField;
import me.mrhakan.agalarhack.ui.components.UiMotion;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * The module browser: a rail of categories, a search that filters as you type, and a card per module.
 *
 * <p>A click on a card switches the module; a right click, or the dots on its edge, opens its
 * settings; the middle button binds its key. The search has the keyboard from the start, so opening the menu and typing "fly" is
 * enough, and Enter moves on to the first result.
 */
public final class ClickGuiScreen extends Screen implements ClientScreen {
    private static final List<String> FILTERS = List.of("All", "Enabled", "Bound", "Favorites", "Recent");
    private static final List<String> SORTS = List.of("Name", "Category", "Recent");
    private static final int PAD = 8, BAR = 5, GAP = 3, PITCH = ModuleCard.HEIGHT + GAP, HEADER = 34;

    /* How the list is arranged is a preference, so it outlives the screen; what was searched is not. */
    private static String filter = "All";
    private static String sort = "Name";

    private String query = "";
    private int categoryIndex;
    /** Where the stripe behind the selected category slides from, and since when. */
    private int cameFrom;
    private long changedAt = UiMotion.now();

    private Box window = new Box(0, 0, 1, 1), rail = window, view = window;
    private int stripeTop, stripeStep = 1, stripeHeight = 1;
    /** Rail position of each category, by category index + 1; "All" is 0 and empty ones are skipped. */
    private final int[] railSlots = new int[Category.values().length + 1];

    private UiField search;
    private final List<ModuleCard> cards = new ArrayList<>();
    private final ScrollModel scroll = new ScrollModel();
    private int columns = 1;
    private boolean draggingBar;

    public ClickGuiScreen() { super(Translations.text("gui.title", "Agalar Hack")); }

    @Override public boolean isPauseScreen() { return false; }

    // -------------------------------------------------------------------------------------- layout

    @Override
    protected void init() {
        KeyCapture.cancel();
        Box most = Box.centred(width, height, 640, 420);
        int visible = Math.max(1, (most.height() - HEADER - PAD + GAP) / PITCH);
        int fitted = Math.min(most.height(), HEADER + visible * PITCH - GAP + PAD);
        window = new Box(most.x(), most.y() + (most.height() - fitted) / 2, most.width(), fitted);
        boolean narrow = window.width() < 440;
        rail = new Box(window.x(), window.y(), narrow ? narrowRail() : 106, window.height());
        // On a small screen the margins give way first. "Recent" fills its chip and the hint of the search its field.
        int side = narrow ? 6 : PAD, gap = narrow ? 3 : 4;
        int left = rail.right() + side, right = window.right() - side;

        int chip = right - left >= 340 ? 88 : 54;
        int fieldWidth = right - left - (chip + gap) * 2;
        search = new UiField(font, left, window.y() + PAD, fieldWidth, 18, Translations.string("gui.search", "Search modules"));
        search.hint(Translations.string("gui.search", "Search modules"));
        search.setMaxLength(64);
        search.setValue(query);
        search.setResponder(text -> {
            if (text.equals(query)) return;
            query = text;
            scroll.reset();
            layoutCards();
        });
        addRenderableWidget(search);
        // The stored choice is also what the switches below compare against, so it is not translated.
        addRenderableWidget(new UiChoice(left + fieldWidth + gap, window.y() + PAD, chip, 18, Translations.string("gui.filter", "Show"),
                FILTERS, () -> filter, choice -> { filter = choice; rearranged(); }).labelled());
        addRenderableWidget(new UiChoice(right - chip, window.y() + PAD, chip, 18, Translations.string("gui.sort", "Sort"),
                SORTS, () -> sort, choice -> { sort = choice; rearranged(); }).labelled());

        layoutRail();
        int top = window.y() + HEADER;
        view = new Box(left, top, right - left - BAR - 2, visible * PITCH - GAP);
        columns = Math.clamp((view.width() + GAP) / 190, 1, 3);
        layoutCards();
    }

    @Override protected void setInitialFocus() { setInitialFocus(search); }

    private void layoutRail() {
        List<Category> shown = new ArrayList<>();
        for (Category category : Category.values()) {
            if (AgalarHackClient.moduleManager.getModuleList().stream().anyMatch(module -> module.getCategory() == category)) shown.add(category);
        }
        List<MenuTools.Tool> others = MenuTools.from(this);
        int entries = shown.size() + 1, tools = others.size();
        stripeTop = window.y() + 36;
        int room = window.bottom() - 7 - stripeTop - 6;
        stripeStep = Math.clamp(room / (entries + tools), 11, 20);
        stripeHeight = Math.max(10, stripeStep - 2);

        java.util.Arrays.fill(railSlots, 0);
        addRail(Translations.string("gui.all", "All"), 0, 0, null);
        for (int slot = 1; slot <= shown.size(); slot++) {
            Category category = shown.get(slot - 1);
            railSlots[category.ordinal() + 1] = slot;
            addRail(category.name, category.ordinal() + 1, slot, category);
        }
        for (int i = 0; i < tools; i++) {
            int y = window.bottom() - 7 - (tools - i) * stripeStep;
            addRenderableWidget(new RailItem(rail.x() + 5, y, rail.width() - 10, stripeHeight, others.get(i).title(), null,
                    () -> false, () -> 0, others.get(i).open()));
        }
    }

    private void addRail(String label, int index, int slot, Category category) {
        addRenderableWidget(new RailItem(rail.x() + 5, stripeTop + slot * stripeStep, rail.width() - 10, stripeHeight, label,
                category == null ? "" : category.name, () -> categoryIndex == index, () -> enabledIn(category), () -> choose(index)));
    }

    private static int enabledIn(Category category) {
        int count = 0;
        for (Module module : AgalarHackClient.moduleManager.getModuleList()) {
            if (module.isToggled() && (category == null || module.getCategory() == category)) count++;
        }
        return count;
    }

    private void open(Screen screen) { minecraft.gui.setScreen(screen); }

    private void choose(int index) {
        if (index == categoryIndex) return;
        cameFrom = categoryIndex;
        categoryIndex = index;
        rearranged();
    }

    private void rearranged() {
        changedAt = UiMotion.now();
        scroll.reset();
        layoutCards();
    }

    /** The modules that pass the search, the category and the filter, in the chosen order. */
    private List<Module> matches() {
        List<Module> found = new ArrayList<>(query.isBlank() ? AgalarHackClient.moduleManager.getModuleList()
                : AgalarHackClient.moduleManager.searchModules(query.trim()));
        Category wanted = categoryIndex == 0 ? null : Category.values()[categoryIndex - 1];
        found.removeIf(module -> wanted != null && module.getCategory() != wanted || switch (filter) {
            case "Enabled" -> !module.isToggled();
            case "Bound" -> module.getChord().unbound();
            case "Favorites" -> !module.getBooleanSetting("favorite", false);
            case "Recent" -> module.getNumberSetting("lastUsed", 0) == 0;
            default -> false;
        });
        Comparator<Module> byName = Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER);
        Comparator<Module> order = switch (sort) {
            case "Category" -> Comparator.comparing((Module module) -> module.getCategory()).thenComparing(byName);
            case "Recent" -> Comparator.comparingDouble((Module module) -> module.getNumberSetting("lastUsed", 0)).reversed().thenComparing(byName);
            default -> Comparator.comparing((Module module) -> !module.getBooleanSetting("favorite", false)).thenComparing(byName);
        };
        // A module whose name contains the search is what was meant; the rest matched on a description.
        String wantedName = query.trim().toLowerCase(java.util.Locale.ROOT);
        if (!wantedName.isEmpty()) {
            order = Comparator.comparing((Module module) -> !module.getName().toLowerCase(java.util.Locale.ROOT).contains(wantedName)).thenComparing(order);
        }
        found.sort(order);
        return found;
    }

    private void layoutCards() {
        for (ModuleCard card : cards) removeWidget(card);
        cards.clear();
        List<Module> modules = matches();
        int cardWidth = (view.width() - (columns - 1) * GAP) / columns;
        for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            cards.add(addWidget(new ModuleCard(view.x() + i % columns * (cardWidth + GAP), view.y(), cardWidth, module,
                    () -> toggle(module), () -> open(new ModuleSettingsScreen(this, module)))));
        }
        scroll.layout((modules.size() + columns - 1) / columns, (view.height() + GAP) / PITCH);
        placeCards();
    }

    private void placeCards() {
        double position = scroll.position(UiMotion.now());
        for (int i = 0; i < cards.size(); i++) {
            ModuleCard card = cards.get(i);
            card.setY(view.y() + (int) Math.round((i / columns - position) * PITCH));
            card.setVisible(card.getBottom() > view.y() && card.getY() < view.bottom());
        }
    }

    /** Switches a module, and only lays the list out again when that moves it. */
    private void toggle(Module module) {
        module.toggle();
        if (filter.equals("Enabled") || sort.equals("Recent")) layoutCards();
    }

    // --------------------------------------------------------------------- what the tests look at

    /** Where a category's row sits. Exposed for the game test that clicks one and watches the stripe. */
    public int categoryRowY(int index) { return stripeTop + railSlots[Math.clamp(index, 0, railSlots.length - 1)] * stripeStep; }
    public int categoryRowHeight() { return stripeHeight; }
    public int categoryRowX() { return rail.x() + rail.width() / 2; }

    /** Where the stripe is drawn this instant, which is the whole of what the transition does. */
    public int stripeY() {
        return (int) Math.round(ScreenTransition.between(categoryRowY(cameFrom), categoryRowY(categoryIndex), progress()));
    }

    /**
     * How strongly the cards are still veiled, 0 once settled. The veil is drawn over the top and moves
     * nothing, so a card is always where it answers clicks.
     */
    public double contentVeil() { return 1 - ScreenTransition.ease(progress()); }

    /** The modules currently listed, in order. */
    public List<Module> listed() { return cards.stream().map(ModuleCard::module).toList(); }

    /** On a small screen the rail is as wide as its longest name with a digit clear of it, which depends on the font. */
    private int narrowRail() {
        int widest = 0;
        for (Category category : Category.values()) widest = Math.max(widest, font.width(category.name));
        return Math.clamp(widest + 32 + RailItem.SPACE + font.width("8"), 80, 100);
    }

    private double progress() { return ScreenTransition.progress(UiMotion.now() - changedAt, UiMotion.duration()); }

    // ------------------------------------------------------------------------------------- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        if (minecraft.level == null) super.extractBackground(g);
        ClientUiTheme.dim(g, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        ClientUiTheme.window(g, window);
        drawRail(g);
        super.extractRenderState(g);

        placeCards();
        g.enableScissor(view.x(), view.y(), view.right(), view.bottom());
        for (ModuleCard card : cards) if (card.isVisible()) card.extractRenderState(g);
        double veil = contentVeil();
        if (veil > 0.01) {
            g.fill(view.x(), view.y(), view.right(), view.bottom(), ClientUiTheme.withAlpha(ClientUiTheme.BACKGROUND, (int) Math.round(veil * 255)));
        }
        g.disableScissor();
        drawBar(g);
        if (cards.isEmpty()) {
            String reason = query.isBlank() ? "Nothing here with Show set to " + filter : "No module matches \u201C" + query.trim() + "\u201D";
            String line = ClientUiTheme.truncate(font, reason, view.width());
            int x = view.x() + (view.width() - font.width(line)) / 2;
            ClientUiTheme.star(g, view.x() + view.width() / 2, view.y() + 24, 7, ClientUiTheme.FIELD);
            g.text(font, line, x, view.y() + 40, ClientUiTheme.ASIDE, false);
        }
    }

    private void drawRail(GuiGraphicsExtractor g) {
        // Drawn as the window's own shape, cut off at the rail's edge, so the corners match exactly.
        g.enableScissor(rail.x(), rail.y(), rail.right(), rail.bottom());
        ClientUiTheme.surface(g, window.x(), window.y(), window.width(), window.height(), ClientUiTheme.SIDEBAR, ClientUiTheme.BORDER);
        g.disableScissor();
        g.fill(rail.right() - 1, rail.y() + 1, rail.right(), rail.bottom() - 1, ClientUiTheme.BORDER);

        ClientUiTheme.mark(g, rail.x() + 17, rail.y() + 18, 8);
        g.text(font, ClientUiTheme.label("Agalar"), rail.x() + 31, rail.y() + 9, ClientUiTheme.HEADING, false);
        g.text(font, ClientUiTheme.truncate(font, AgalarHackClient.VERSION, rail.width() - 35), rail.x() + 31, rail.y() + 20, ClientUiTheme.ASIDE, false);

        int y = stripeY();
        ClientUiTheme.surface(g, rail.x() + 5, y, rail.width() - 10, stripeHeight, ClientUiTheme.PANEL, ClientUiTheme.BORDER);
        g.fill(rail.x() + 1, y, rail.x() + 3, y + stripeHeight, ClientUiTheme.ACCENT);
    }

    private Box bar() { return new Box(view.right() + 3, view.y(), BAR, view.height()); }

    private void drawBar(GuiGraphicsExtractor g) {
        Box bar = bar();
        int[] thumb = scroll.thumb(bar.height(), 16, UiMotion.now());
        if (thumb == null) return;
        g.fill(bar.x() + 2, bar.y(), bar.x() + 3, bar.bottom(), ClientUiTheme.BORDER);
        g.fill(bar.x() + 1, bar.y() + thumb[0], bar.x() + 4, bar.y() + thumb[0] + thumb[1],
                draggingBar || bar.contains(g.mouseX(), g.mouseY()) ? ClientUiTheme.MARKING : ClientUiTheme.ASIDE);
    }

    // --------------------------------------------------------------------------------------- input

    @Override
    public Optional<GuiEventListener> getChildAt(double x, double y) {
        boolean inView = view.contains(x, y);
        for (GuiEventListener child : children()) {
            if (child.isMouseOver(x, y) && (inView || !(child instanceof ModuleCard))) return Optional.of(child);
        }
        return Optional.empty();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!scroll.scrollable() || !window.contains(x, y) || rail.contains(x, y)) return super.mouseScrolled(x, y, scrollX, scrollY);
        scroll.scrollBy(scrollY > 0 ? -1 : scrollY < 0 ? 1 : 0, UiMotion.now(), UiMotion.duration());
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (KeyCapture.mouse(event)) return true;
        if (event.isLeftMouse() && scroll.scrollable() && bar().contains(event.x(), event.y())) {
            draggingBar = true;
            dragBar(event.y());
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void dragBar(double y) { scroll.scrollTo(scroll.rowAt(y - bar().y(), bar().height(), 16), UiMotion.now(), 0); }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!draggingBar) return super.mouseDragged(event, dx, dy);
        dragBar(event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingBar = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (KeyCapture.key(event)) return true;
        if (AgalarHackClient.closesMenu(event, getFocused() == search)) {
            onClose();
            return true;
        }
        if (event.isEscape() && !query.isEmpty()) {
            search.setValue("");
            return true;
        }
        if (getFocused() == search && !cards.isEmpty() && (event.isConfirmation() || event.isDown())) {
            focusCard(scroll.top() * columns);
            return true;
        }
        if (getFocused() instanceof ModuleCard card && (event.isUp() || event.isDown() || event.isLeft() || event.isRight())) {
            int index = cards.indexOf(card) + (event.isUp() ? -columns : event.isDown() ? columns : event.isLeft() ? -1 : 1);
            if (index < 0) setFocused(search);
            else focusCard(Math.min(index, cards.size() - 1));
            return true;
        }
        int page = Math.max(1, scroll.visibleRows() - 1);
        int step = event.key() == InputConstants.KEY_PAGEUP ? -page : event.key() == InputConstants.KEY_PAGEDOWN ? page : 0;
        if (step != 0) {
            scroll.scrollBy(step, UiMotion.now(), UiMotion.duration());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public boolean keyReleased(KeyEvent event) { return KeyCapture.released(event) || super.keyReleased(event); }

    @Override
    public void removed() {
        KeyCapture.cancel();
        super.removed();
    }

    /** Arrow keys walk the whole list, including the part that is scrolled away. */
    private void focusCard(int index) {
        scroll.reveal(index / columns, UiMotion.now(), UiMotion.duration());
        placeCards();
        setFocused(cards.get(index));
    }
}
