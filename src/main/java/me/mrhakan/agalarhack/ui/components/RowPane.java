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
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * A scrolling list of labelled controls, inside whatever box a screen gives it.
 *
 * <p>The screen adds the widgets to itself, so focus, narration and key presses stay vanilla's; the
 * pane places them, draws them clipped to its view and keeps the ones scrolled away from answering
 * the mouse.
 */
public final class RowPane {
    public static final int ROW = 28, GAP = 3;
    /** The height of a control inside a row, and where that puts it. */
    public static final int CONTROL = 17, CONTROL_Y = (ROW - GAP - CONTROL) / 2;
    /** What the scrollbar needs to the right of the view. */
    public static final int BAR = 8;

    private enum Kind { HEADING, NOTE, CONTROL_ROW }

    /** One line of the list: a section heading, a sentence, or a control with or without a label. */
    private record Row(String title, String detail, Kind kind, List<AbstractWidget> widgets, List<Integer> offsets) { }

    private final Font font;
    private final Consumer<AbstractWidget> adopt;
    private final BiConsumer<String, Boolean> say;
    private final List<Row> rows = new ArrayList<>();
    private final ScrollModel scroll = new ScrollModel();
    private Box view = new Box(0, 0, 1, 1);
    private boolean draggingBar;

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
    public static int fitting(int height) { return Math.max(1, (height + GAP) / ROW); }
    public static int heightOf(int rows) { return Math.max(1, rows * ROW - GAP); }

    public void layout(int y, int shown) {
        view = new Box(view.x(), y, view.width(), heightOf(shown));
        scroll.layout(rows.size(), Math.max(1, shown));
        place();
    }

    public void heading(String title) { rows.add(new Row(title, "", Kind.HEADING, List.of(), List.of())); }

    /** A sentence in place of controls, for a list with nothing in it yet. */
    public void note(String first, String second) { rows.add(new Row(first, second, Kind.NOTE, List.of(), List.of())); }

    /**
     * A labelled control. The widget is created for the box it is given, on the right of the row.
     *
     * @param detail one line under the title; what does not fit is in the tooltip of the row's control
     */
    public void row(String title, String detail, Function<Box, List<? extends AbstractWidget>> controls) {
        int width = view.width() - 12;
        int controlWidth = Math.clamp((int) (width * 0.46), 80, 190);
        add(new Row(title, detail == null ? "" : detail, Kind.CONTROL_ROW, new ArrayList<>(), new ArrayList<>()),
                controls.apply(new Box(view.x() + width - controlWidth + 6, 0, controlWidth, ROW - GAP)));
    }

    /** Controls across the whole row, for a list of things to pick from. */
    public void fullRow(Function<Box, List<? extends AbstractWidget>> controls) {
        add(new Row("", "", Kind.CONTROL_ROW, new ArrayList<>(), new ArrayList<>()),
                controls.apply(new Box(view.x(), 0, view.width(), ROW - GAP)));
    }

    private void add(Row row, List<? extends AbstractWidget> widgets) {
        for (AbstractWidget widget : widgets) {
            row.widgets.add(widget);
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
            NumberSlider slider = new NumberSlider(box.x(), (ROW - GAP - NumberSlider.HEIGHT) / 2, box.width() - 32, title,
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
        String detail = spec.getDescription().isBlank() ? spec.getConstraintText() : spec.getDescription();
        Consumer<Object> set = value -> { settings.setSetting(name, value); changed.run(); };
        row(title, detail, box -> {
            List<AbstractWidget> widgets = new ArrayList<>();
            Object current = settings.getSetting(name);
            if (spec.getType() == SettingType.BOOLEAN) {
                widgets.add(toggle(box, title, () -> Boolean.TRUE.equals(settings.getSetting(name)), set::accept));
            } else if (spec.getType() == SettingType.CHOICE) {
                return List.of(new UiChoice(box.x(), CONTROL_Y, box.width(), CONTROL, title, spec.getChoices(),
                        () -> String.valueOf(settings.getSetting(name)), set::accept));
            } else {
                boolean ranged = SettingLabels.ranged(spec);
                int fieldWidth = ranged ? Math.min(46, box.width() / 2) : box.width();
                UiField field = new UiField(font, box.right() - fieldWidth, CONTROL_Y, fieldWidth, CONTROL, title);
                field.setMaxLength(ranged ? 24 : 256);
                field.show(SettingLabels.value(current));
                field.moveCursorToStart(false);
                NumberSlider slider = !ranged ? null : new NumberSlider(box.x(), (ROW - GAP - NumberSlider.HEIGHT) / 2,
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
            }
            for (AbstractWidget widget : widgets) {
                widget.setTooltip(Tooltip.create(Component.literal(SettingLabels.explain(spec))));
                widget.setTooltipDelay(UiMotion.TOOLTIP_DELAY);
            }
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
            boolean shown = top + ROW - GAP > view.y() && top < view.bottom();
            for (int i = 0; i < row.widgets.size(); i++) {
                AbstractWidget widget = row.widgets.get(i);
                widget.setY(top + row.offsets.get(i));
                widget.setVisible(shown);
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
                case NOTE -> {
                    g.text(font, ClientUiTheme.truncate(font, row.title, view.width()), view.x(), top + 4, ClientUiTheme.TEXT, false);
                    g.text(font, ClientUiTheme.truncate(font, row.detail, view.width()), view.x(), top + 15, ClientUiTheme.MUTED, false);
                }
                case HEADING -> {
                    g.text(font, row.title, view.x() + 1, top + 12, ClientUiTheme.ACCENT, false);
                    g.fill(view.x() + font.width(row.title) + 8, top + 16, view.right(), top + 17, ClientUiTheme.BORDER);
                }
                case CONTROL_ROW -> { if (!row.title.isEmpty()) drawLabel(g, row, top); }
            }
            for (AbstractWidget widget : row.widgets) widget.extractRenderState(g);
        }
        g.disableScissor();
        drawBar(g);
    }

    private void drawLabel(GuiGraphicsExtractor g, Row row, int top) {
        ClientUiTheme.surface(g, view.x(), top, view.width(), ROW - GAP, ClientUiTheme.PANEL, ClientUiTheme.BORDER);
        int room = row.widgets.stream().mapToInt(AbstractWidget::getX).min().orElse(view.right()) - view.x() - 14;
        boolean two = !row.detail.isBlank();
        g.text(font, ClientUiTheme.truncate(font, row.title, room), view.x() + 8,
                two ? top + 4 : ClientUiTheme.textY(top, ROW - GAP), ClientUiTheme.TEXT, false);
        if (two) g.text(font, ClientUiTheme.truncate(font, row.detail, room), view.x() + 8, top + 14, ClientUiTheme.MUTED, false);
    }

    private Box bar() { return new Box(view.right() + 4, view.y(), 5, view.height()); }

    private void drawBar(GuiGraphicsExtractor g) {
        Box bar = bar();
        int[] thumb = scroll.thumb(bar.height(), 14, UiMotion.now());
        if (thumb == null) return;
        g.fill(bar.x() + 2, bar.y(), bar.x() + 3, bar.bottom(), ClientUiTheme.BORDER);
        boolean hot = draggingBar || bar.contains(g.mouseX(), g.mouseY());
        g.fill(bar.x() + 1, bar.y() + thumb[0], bar.x() + 4, bar.y() + thumb[0] + thumb[1], hot ? ClientUiTheme.ACCENT : ClientUiTheme.MUTED);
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

    public boolean pressBar(MouseButtonEvent event) {
        if (!event.isLeftMouse() || !scroll.scrollable() || !bar().contains(event.x(), event.y())) return false;
        draggingBar = true;
        return dragBar(event);
    }

    public boolean dragBar(MouseButtonEvent event) {
        if (draggingBar) scroll.scrollTo(scroll.rowAt(event.y() - bar().y(), bar().height(), 14), UiMotion.now(), 0);
        return draggingBar;
    }

    public void releaseBar() { draggingBar = false; }
}
