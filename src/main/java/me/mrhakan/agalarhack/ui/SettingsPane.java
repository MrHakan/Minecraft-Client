package me.mrhakan.agalarhack.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.components.Explained;
import me.mrhakan.agalarhack.ui.components.KeyButton;
import me.mrhakan.agalarhack.ui.components.RowPane;
import me.mrhakan.agalarhack.ui.components.UiButton;
import me.mrhakan.agalarhack.ui.components.UiChip;
import me.mrhakan.agalarhack.ui.components.UiToggle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/**
 * Everything about one module: its name and switch, one line for its key and where it is listed, and then its settings.
 *
 * <p>What is set once and left alone has one line between all of it, so that the settings begin at once.
 */
public final class SettingsPane {
    private static final int TITLE = 20, LINE = 21;

    private final Screen screen;
    private final Font font;
    private final Consumer<AbstractWidget> add, adopt, drop;
    private final BiConsumer<String, Boolean> say;
    private final RowPane rows;
    /** The switch, the key and the two chips, which the screen draws by itself. */
    private final List<AbstractWidget> head = new ArrayList<>();
    private Box box = new Box(0, 0, 1, 1);
    private Module module;
    private boolean dirty;

    /**
     * @param add adds a widget that the screen draws, {@code adopt} one that is drawn here, {@code drop} takes either away
     */
    public SettingsPane(Screen screen, Font font, Consumer<AbstractWidget> add, Consumer<AbstractWidget> adopt, Consumer<AbstractWidget> drop, BiConsumer<String, Boolean> say) {
        this.screen = screen;
        this.font = font;
        this.add = add;
        this.adopt = adopt;
        this.drop = drop;
        this.say = say;
        rows = new RowPane(font, adopt, say);
    }

    public Module module() { return module; }
    public boolean contains(double x, double y) { return module != null && box.contains(x, y); }
    public RowPane rows() { return rows; }

    /** Shows a module from the top of its settings. */
    public void show(Module module, Box box) {
        if (this.module != module) rows.toTop();
        this.module = module;
        this.box = box;
        fill();
    }

    public void close() {
        flush();
        clear();
        module = null;
    }

    private void clear() {
        rows.widgets().forEach(drop);
        head.forEach(drop);
        head.clear();
        KeyCapture.cancel();
    }

    private void fill() {
        clear();
        Module module = this.module;
        Runnable changed = () -> dirty = true;
        head.add(new UiToggle(box.right() - UiToggle.WIDTH - RowPane.BAR, box.y() + 3, module.getName(), module::isToggled, module::setToggled));
        int y = box.y() + TITLE;
        UiChip listed = new UiChip(0, y, RowPane.CONTROL, "In HUD", "Name it in the list of modules on the screen while it is on",
                () -> module.getBooleanSetting("showInHud", true), on -> { module.settings.setSetting("showInHud", on); changed.run(); });
        UiChip favorite = new UiChip(0, y, RowPane.CONTROL, "Favorite", "List it before the others, and under Favorites",
                () -> module.getBooleanSetting("favorite", false), on -> { module.settings.setSetting("favorite", on); changed.run(); });
        int right = box.right() - RowPane.BAR;
        listed.setX(right - listed.getWidth());
        favorite.setX(listed.getX() - favorite.getWidth() - 2);
        int keyX = box.x() + 5 + font.width("Key") + 6;
        head.add(new KeyButton(keyX, y, Math.clamp(favorite.getX() - 6 - keyX, 40, 110), RowPane.CONTROL, module, message -> say.accept(message, true)));
        head.add(favorite);
        head.add(listed);
        head.forEach(add);

        rows.begin(box.x(), box.width() - RowPane.BAR);
        ModuleRows.fill(rows, module, screen, changed, this::fill);
        rows.fullRow(line -> {
            List<UiButton> buttons = ModuleRows.actions(module, say, this::fill);
            int x = line.right();
            for (UiButton button : buttons.reversed()) button.bounds(x -= button.getWidth() + 3, 1, button.getWidth(), RowPane.ROW - 2);
            return buttons;
        });
        int top = box.y() + TITLE + LINE;
        rows.layout(top, Math.min(rows.size(), RowPane.fitting(box.bottom() - top)));
    }

    /** @param margin what the name keeps free on its left, for a way back */
    public void draw(GuiGraphicsExtractor g, int margin) {
        int x = box.x() + 5 + margin, middle = box.y() + 9;
        String name = ClientUiTheme.label(font, module.getName(), box.width() - 60 - margin);
        g.text(font, name, x, middle - 3, module.isToggled() ? ClientUiTheme.MARKING : ClientUiTheme.HEADING, false);
        String category = module.getCategory().name;
        int after = x + font.width(name) + 7;
        String state = module.isToggled() ? "On" : "Off";
        int switchX = head.getFirst().getX() - 5 - font.width(state);
        g.text(font, state, switchX, middle - 3, module.isToggled() ? ClientUiTheme.MARKING : ClientUiTheme.ASIDE, false);
        if (after + font.width(category) < switchX - 6) g.text(font, category, after, middle - 3, ClientUiTheme.ASIDE, false);
        g.text(font, "Key", box.x() + 5, ClientUiTheme.textY(box.y() + TITLE, RowPane.CONTROL), ClientUiTheme.ASIDE, false);
        rows.draw(g);
    }

    /** What the player is at, or what the module does while that is nothing in particular. */
    public Explained explained(double x, double y) {
        Explained own = Explained.current(head);
        return own != null ? own : rows.explained(x, y);
    }

    /** Sliders report every step of a drag, so the file is written once, on the way out. */
    public void flush() {
        if (dirty) AgalarHackClient.SETTINGS_MANAGER.updateSettings();
        dirty = false;
    }
}
