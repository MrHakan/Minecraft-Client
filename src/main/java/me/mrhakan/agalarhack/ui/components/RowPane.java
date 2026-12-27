package me.mrhakan.agalarhack.ui.components;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;
import me.mrhakan.agalarhack.managers.Settings;
import me.mrhakan.agalarhack.managers.Settings.SettingSpec;
import me.mrhakan.agalarhack.managers.Settings.SettingType;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.SettingLabels;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * A scrolling list of labelled controls, inside whatever box a screen gives it.
 *
 * <p>A line is a name and a control and has no box of its own. What it means is said at the foot of the
 * window while the mouse is on it, so a page holds as many settings as it has room for names.
 *
 * <p>The screen adds the widgets to itself, so focus, narration and key presses stay vanilla's; the
 * pane places them, draws them clipped to its view and keeps the ones scrolled away from answering
 * the mouse.
 */
public final class RowPane {
    public static final int ROW = 18;
    /** The height of a control inside a row, and where that puts it. */
    public static final int CONTROL = 15, CONTROL_Y = (ROW - CONTROL) / 2;
    /** What the scrollbar needs to the right of the view. */
    public static final int BAR = ScrollBar.WIDTH;

    private enum Kind { HEADING, TEXT, CONTROL_ROW }

    /** One line of the list: a section heading, a sentence, or a control with or without a label. */
    private record Row(String title, String help, String fine, Kind kind, List<AbstractWidget> widgets, List<Integer> offsets) implements Explained { }

    private final Font font;
    private final Consumer<AbstractWidget> adopt;
    private final BiConsumer<String, Boolean> say;
    private final List<Row> rows = new ArrayList<>();
    private final ScrollModel scroll = new ScrollModel();
    private Box view = new Box(0, 0, 1, 1);
    private final ScrollBar bar = new ScrollBar(scroll);

    /**
     * @param adopt adds a widget to the screen without having the screen draw it
     * @param say shows a message, and whether it is good news
     */
    public RowPane(Font font, Consumer<AbstractWidget> adopt, BiConsumer<String, Boolean> say) {
        this.font = font;
        this.adopt = adopt;
        this.say = say;
    }

    // ------------------------------------------------------------------------------------ contents

    /** Empties the list for a view of this width; its height is settled by {@link #layout}. */
    public void begin(int x, int width) {
        rows.clear();
        view = new Box(x, view.y(), width, view.height());
    }

    public int size() { return rows.size(); }
    public List<AbstractWidget> widgets() { return rows.stream().flatMap(row -> row.widgets.stream()).toList(); }
    public int width() { return view.width(); }
    public void toTop() { scroll.reset(); }

    /** The rows that fit in a height, and the height that many take. */
    public static int fitting(int height) { return Math.max(1, height / ROW); }
    public static int heightOf(int rows) { return Math.max(1, rows * ROW); }

    public void layout(int y, int shown) {
        view = new Box(view.x(), y, view.width(), heightOf(shown));
        scroll.layout(rows.size(), Math.max(1, shown));
        bar.beside(view);
        place();
    }

    public void heading(String title) { rows.add(new Row(title, "", "", Kind.HEADING, List.of(), List.of())); }

    /** A part of the list that is only there once it is asked for: add its rows after this if it is {@code open}. */
    public void fold(String title, String help, java.util.function.Supplier<String> note, boolean open, Runnable turn) {
        fullRow(box -> List.of(new FoldRow(box.x(), 1, box.width(), ROW - 2, title, help, note, open, turn)));
    }

    /** Sentences in place of controls, for a list with nothing in it yet, as many lines as they take. */
    public void note(String first, String second) {
        rows.add(new Row(first, "", "", Kind.TEXT, List.of(), List.of()));
        for (var line : font.getSplitter().splitLines(second, view.width(), net.minecraft.network.chat.Style.EMPTY)) {
            rows.add(new Row("", line.getString(512), "", Kind.TEXT, List.of(), List.of()));
        }
    }

    /**
     * A labelled control. The widget is created for the box it is given, on the right of the row.
     *
     * @param help what it means, for the foot of the window
     */
    public void row(String title, String help, Function<Box, List<? extends AbstractWidget>> controls) { row(title, help, "", controls); }

    private void row(String title, String help, String fine, Function<Box, List<? extends AbstractWidget>> controls) {
        int width = view.width() - 10;
        int controlWidth = Math.clamp((int) (width * 0.44), 80, 170);
        add(new Row(title, help == null ? "" : help, fine, Kind.CONTROL_ROW, new ArrayList<>(), new ArrayList<>()),
                controls.apply(new Box(view.x() + width - controlWidth + 6, 0, controlWidth, ROW)));
    }

    /** Controls across the whole row, for a list of things to pick from. */
    public void fullRow(Function<Box, List<? extends AbstractWidget>> controls) {
        add(new Row("", "", "", Kind.CONTROL_ROW, new ArrayList<>(), new ArrayList<>()),
                controls.apply(new Box(view.x(), 0, view.width(), ROW)));
    }

    private void add(Row row, List<? extends AbstractWidget> widgets) {
        for (AbstractWidget widget : widgets) {
            row.widgets.add(widget);
            if (widget instanceof Hinted hinted) hinted.explain(row.help);
            row.offsets.add(widget.getY());
            adopt.accept(widget);
        }
        rows.add(row);
    }

    public void switchRow(String title, String detail, BooleanSupplier value, Consumer<Boolean> change) {
        row(title, detail, box -> List.of(toggle(box, title, value, change)));
    }

    public static UiToggle toggle(Box box, String name, BooleanSupplier value, Consumer<Boolean> change) {
        return new UiToggle(box.right() - UiToggle.WIDTH, (box.height() - UiToggle.HEIGHT) / 2, name, value, change);
    }

    /** A slider with its value beside it. */
    public void sliderRow(String title, String detail, double minimum, double maximum, double initial, DoubleConsumer changed) {
        String[] shown = { "" };
        row(title, detail, box -> {
            NumberSlider slider = new NumberSlider(box.x(), (ROW - NumberSlider.HEIGHT) / 2, box.width() - 32, title,
                    minimum, maximum, initial, value -> {
                        shown[0] = NumberSlider.format(value);
                        changed.accept(value);
                    });
            shown[0] = NumberSlider.format(slider.actual());
            return List.of(slider, new Readout(box.right() - 28, CONTROL_Y, 28, CONTROL, () -> shown[0]));
        });
    }

    /**
     * The row for one typed setting, chosen by its type.
     *
     * @param changed runs after every change, once the value is in the settings
     */
    public void settingRow(Settings settings, SettingSpec spec, Runnable changed) {
        String name = spec.getName(), title = SettingLabels.humanize(name);
        Consumer<Object> set = value -> { settings.setSetting(name, value); changed.run(); };
        row(title, spec.getDescription(), SettingLabels.fine(spec), box -> {
            List<AbstractWidget> widgets = new ArrayList<>();
            Object current = settings.getSetting(name);
            Consumer<Object> shown = value -> { };
            if (spec.getType() == SettingType.BOOLEAN) {
                widgets.add(toggle(box, title, () -> Boolean.TRUE.equals(settings.getSetting(name)), set::accept));
            } else if (spec.getType() == SettingType.CHOICE) {
                widgets.add(new UiChoice(box.x(), CONTROL_Y, box.width(), CONTROL, title, spec.getChoices(),
                        () -> String.valueOf(settings.getSetting(name)), set::accept));
            } else {
                boolean ranged = SettingLabels.ranged(spec);
                int fieldWidth = ranged ? Math.min(46, box.width() / 2) : box.width();
                UiField field = new UiField(font, box.right() - fieldWidth, CONTROL_Y, fieldWidth, CONTROL, title);
                field.setMaxLength(ranged ? 24 : 256);
                field.show(SettingLabels.value(current));
                field.moveCursorToStart(false);
                NumberSlider slider = !ranged ? null : new NumberSlider(box.x(), (ROW - NumberSlider.HEIGHT) / 2,
                        box.width() - fieldWidth - 6, title, spec.getMin(), spec.getMax(), SettingLabels.number(current), value -> {
                            set.accept(value);
                            field.show(NumberSlider.format(value));
                            field.moveCursorToStart(false);
                        });
                field.onCommit(text -> {
                    try {
                        Object parsed = settings.parseSettingValue(name, text.trim());
                        set.accept(parsed);
                        if (slider != null) slider.show(SettingLabels.number(parsed));
                        field.show(SettingLabels.value(parsed));
                        say.accept(title + " set to " + SettingLabels.value(parsed), true);
                    } catch (IllegalArgumentException invalid) {
                        field.show(SettingLabels.value(settings.getSetting(name)));
                        say.accept(invalid.getMessage(), false);
                    }
                });
                if (slider != null) widgets.add(slider);
                widgets.add(field);
                shown = value -> {
                    if (slider != null) slider.show(SettingLabels.number(value));
                    field.show(SettingLabels.value(value));
                    field.moveCursorToStart(false);
                };
            }
            Consumer<Object> showing = shown;
            int first = widgets.stream().mapToInt(widget -> widget instanceof UiField field ? field.getX() - UiField.PAD_X : widget.getX()).min().orElse(box.x());
            widgets.add(new ResetMark(first - ResetMark.SIZE - 3, (ROW - ResetMark.SIZE) / 2, title, SettingLabels.value(spec.getDefaultValue()),
                    () -> SettingLabels.changed(settings, spec), () -> { set.accept(spec.getDefaultValue()); showing.accept(spec.getDefaultValue()); }));
            return widgets;
        });
    }

    // ------------------------------------------------------------------------------------- drawing

    private int rowTop(int index, double position) { return view.y() + (int) Math.round((index - position) * ROW); }

    private void place() {
        double position = scroll.position(UiMotion.now());
        for (int index = 0; index < rows.size(); index++) {
            Row row = rows.get(index);
            int top = rowTop(index, position);
            boolean shown = top + ROW > view.y() && top < view.bottom();
            for (int i = 0; i < row.widgets.size(); i++) {
                AbstractWidget widget = row.widgets.get(i);
                widget.setY(top + row.offsets.get(i));
                widget.setVisible(shown && !(widget instanceof ResetMark mark && !mark.changed()));
            }
        }
    }

    public void draw(GuiGraphicsExtractor g) {
        if (rows.isEmpty()) return;
        place();
        double position = scroll.position(UiMotion.now());
        g.enableScissor(view.x(), view.y(), view.right(), view.bottom());
        for (int index = 0; index < rows.size(); index++) {
            int top = rowTop(index, position);
            if (top + ROW <= view.y() || top >= view.bottom()) continue;
            Row row = rows.get(index);
            switch (row.kind) {
                case TEXT -> g.text(font, row.title.isEmpty() ? row.help : ClientUiTheme.truncate(font, row.title, view.width()), view.x() + 4,
                        ClientUiTheme.textY(top, ROW), row.title.isEmpty() ? ClientUiTheme.ASIDE : ClientUiTheme.HEADING, false);
                case HEADING -> ClientUiTheme.section(g, font, row.title, view.x(), top + 5, view.right());
                case CONTROL_ROW -> {
                    if (row.title.isEmpty()) break;
                    if (row == at(g.mouseX(), g.mouseY())) ClientUiTheme.glimmer(g, view.x(), top, view.width(), ROW);
                    int room = row.widgets.stream().filter(AbstractWidget::isVisible).mapToInt(AbstractWidget::getX).min().orElse(view.right()) - view.x() - 10;
                    g.text(font, ClientUiTheme.truncate(font, row.title, room), view.x() + 5, ClientUiTheme.textY(top, ROW), ClientUiTheme.HEADING, false);
                }
            }
            for (AbstractWidget widget : row.widgets) widget.extractRenderState(g);
        }
        g.disableScissor();
        bar.draw(g);
    }

    private Row at(double x, double y) {
        if (!view.contains(x, y)) return null;
        for (int index = 0; index < rows.size(); index++) {
            int top = rowTop(index, scroll.position(UiMotion.now()));
            if (y >= top && y < top + ROW) return rows.get(index);
        }
        return null;
    }

    /** What the player is at: a control that explains itself, or else the row the mouse or the keyboard is on. */
    public Explained explained(double x, double y) {
        Row row = at(x, y);
        if (row == null) {
            for (Row candidate : rows) if (candidate.widgets.stream().anyMatch(AbstractWidget::isFocused)) row = candidate;
        }
        if (row == null || row.kind == Kind.TEXT) return null;
        Explained own = Explained.current(row.widgets);
        return own != null && !own.help().isBlank() ? own : row;
    }

    // --------------------------------------------------------------------------------------- input

    /** A row scrolled out of the view is still a child of the screen; it must not answer the mouse. */
    public boolean hides(GuiEventListener child, double x, double y) {
        if (view.contains(x, y)) return false;
        for (Row row : rows) for (AbstractWidget widget : row.widgets) if (widget == child) return true;
        return false;
    }

    public boolean scrollable() { return scroll.scrollable(); }

    /** @param rows positive is further down the list */
    public void scrollBy(int rows) { scroll.scrollBy(rows, UiMotion.now(), UiMotion.duration()); }

    public void page(int direction) { scrollBy(direction * Math.max(1, scroll.visibleRows() - 1)); }

    public boolean pressBar(MouseButtonEvent event) { return bar.press(event); }
    public boolean dragBar(MouseButtonEvent event) { return bar.drag(event); }
    public void releaseBar() { bar.release(); }
}
