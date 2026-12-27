package me.mrhakan.agalarhack.ui.components;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.ModuleBrowse.Section;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/** The modules of a menu under the headings they were sorted into, in as many columns as there is room for. */
public final class ModuleGrid {
    /** The longest names need this much, with a key beside most of them. */
    private static final int COLUMN = 150, GAP = 8;

    private record Line(String heading, int glaze, List<ModuleRow> rows) { }

    private final List<Line> lines = new ArrayList<>();
    private final List<ModuleRow> rows = new ArrayList<>();
    private final ScrollModel scroll = new ScrollModel();
    private final ScrollBar bar = new ScrollBar(scroll);
    private final Font font;
    private final Consumer<ModuleRow> adopt, drop;
    private Box view = new Box(0, 0, 1, 1);
    private int columns = 1;

    public ModuleGrid(Font font, Consumer<ModuleRow> adopt, Consumer<ModuleRow> drop) {
        this.font = font;
        this.adopt = adopt;
        this.drop = drop;
    }

    /** The view ends on a whole line. */
    public void place(Box room) {
        view = new Box(room.x(), room.y(), room.width() - ScrollBar.WIDTH, Math.max(1, room.height() / ModuleRow.HEIGHT) * ModuleRow.HEIGHT);
        columns = Math.clamp((view.width() + GAP) / (COLUMN + GAP), 1, 2);
        bar.beside(view);
    }

    public Box view() { return view; }
    public List<Module> modules() { return rows.stream().map(ModuleRow::module).toList(); }
    public boolean isEmpty() { return rows.isEmpty(); }
    public void toTop() { scroll.reset(); }

    public void fill(List<Section<Module>> sections, Function<Module, ModuleRow> make) {
        rows.forEach(drop);
        rows.clear();
        lines.clear();
        int width = (view.width() - (columns - 1) * GAP) / columns;
        for (Section<Module> section : sections) {
            if (!section.title().isEmpty()) {
                lines.add(new Line(section.title(), section.category() == null ? 0 : ClientUiTheme.category(section.category()), List.of()));
            }
            for (int i = 0; i < section.items().size(); i += columns) {
                List<ModuleRow> line = new ArrayList<>();
                for (int c = 0; c < columns && i + c < section.items().size(); c++) {
                    ModuleRow row = make.apply(section.items().get(i + c));
                    row.setRectangle(width, ModuleRow.HEIGHT, view.x() + c * (width + GAP), view.y());
                    line.add(row);
                    rows.add(row);
                    adopt.accept(row);
                }
                lines.add(new Line("", 0, line));
            }
        }
        scroll.layout(lines.size(), view.height() / ModuleRow.HEIGHT);
        arrange();
    }

    private int top(int line, double position) { return view.y() + (int) Math.round((line - position) * ModuleRow.HEIGHT); }

    private void arrange() {
        double position = scroll.position(UiMotion.now());
        for (int i = 0; i < lines.size(); i++) {
            int y = top(i, position);
            boolean shown = y + ModuleRow.HEIGHT > view.y() && y < view.bottom();
            for (ModuleRow row : lines.get(i).rows) {
                row.setY(y);
                row.setVisible(shown);
            }
        }
    }

    public void draw(GuiGraphicsExtractor g) {
        arrange();
        double position = scroll.position(UiMotion.now());
        g.enableScissor(view.x(), view.y(), view.right(), view.bottom());
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            int y = top(i, position);
            if (y + ModuleRow.HEIGHT <= view.y() || y >= view.bottom()) continue;
            if (!line.heading.isEmpty()) {
                // Only a category has a sign. On any other heading it would look like a module that is on.
                if (line.glaze != 0) ClientUiTheme.star(g, view.x() + 4, y + 10, 3, line.glaze);
                g.text(font, ClientUiTheme.label(font, line.heading, view.width() - 14), view.x() + (line.glaze != 0 ? 12 : 1), y + 6, ClientUiTheme.HEADING, false);
            }
            for (ModuleRow row : line.rows) row.extractRenderState(g);
        }
        g.disableScissor();
        bar.draw(g);
    }

    // --------------------------------------------------------------------------------------- input

    /** One that is scrolled away is still a child of the screen; it must not answer the mouse. */
    public boolean hides(GuiEventListener child, double x, double y) { return child instanceof ModuleRow && !view.contains(x, y); }

    public boolean contains(double x, double y) { return x >= view.x() && x < view.right() + ScrollBar.WIDTH && y >= view.y() && y < view.bottom(); }
    public boolean press(MouseButtonEvent event) { return bar.press(event); }
    public boolean drag(MouseButtonEvent event) { return bar.drag(event); }
    public void release() { bar.release(); }

    /** @param lines positive is further down */
    public void scrollBy(int lines) { scroll.scrollBy(lines, UiMotion.now(), UiMotion.duration()); }
    public void page(int direction) { scrollBy(direction * Math.max(1, scroll.visibleRows() - 1)); }

    public ModuleRow first() { return rows.isEmpty() ? null : rows.getFirst(); }

    public ModuleRow rowOf(Module module) {
        for (ModuleRow row : rows) if (row.module() == module) return row;
        return null;
    }

    /** Scrolls the least that brings a row into view, and its heading with it. */
    public void reveal(ModuleRow row) {
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).rows.contains(row)) continue;
            if (i > 0 && !lines.get(i - 1).heading.isEmpty()) scroll.reveal(i - 1, UiMotion.now(), UiMotion.duration());
            scroll.reveal(i, UiMotion.now(), UiMotion.duration());
            arrange();
            return;
        }
    }

    /**
     * Where an arrow key leads from a row, headings passed over.
     *
     * @return the row itself at an end of the list, or null above the first one
     */
    public ModuleRow next(ModuleRow from, KeyEvent event) {
        if (event.isLeft() || event.isRight()) {
            int index = rows.indexOf(from) + (event.isRight() ? 1 : -1);
            return index < 0 ? null : rows.get(Math.min(index, rows.size() - 1));
        }
        int step = event.isDown() ? 1 : -1;
        for (int i = 0; i < lines.size(); i++) {
            int column = lines.get(i).rows.indexOf(from);
            if (column < 0) continue;
            for (int to = i + step; to >= 0 && to < lines.size(); to += step) {
                List<ModuleRow> found = lines.get(to).rows;
                if (!found.isEmpty()) return found.get(Math.min(column, found.size() - 1));
            }
            return step < 0 ? null : from;
        }
        return from;
    }
}
