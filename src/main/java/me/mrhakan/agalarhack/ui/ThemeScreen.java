package me.mrhakan.agalarhack.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.HudScale;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.skin.GameSkin;
import me.mrhakan.agalarhack.services.ThemeService.Theme;
import me.mrhakan.agalarhack.ui.components.ColorSwatch;
import me.mrhakan.agalarhack.ui.components.ThemeTile;
import me.mrhakan.agalarhack.ui.components.RowPane;
import me.mrhakan.agalarhack.ui.components.UiButton;
import me.mrhakan.agalarhack.ui.components.UiChoice;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/** Edits the theme with the whole interface, HUD included, wearing it as you go. */
public final class ThemeScreen extends WindowScreen {
    private final ThemeService service = ClientServices.require(ThemeService.class);
    private final Theme original = service.copy();
    private Theme editing = service.copy();
    private boolean saved, changed;

    /** What there is besides the ready-made themes, folded away until somebody wants it. */
    private enum Part {
        SHAPE("Style and shape", "What the shapes are made of, how solid they are, and how much of Minecraft goes with them"),
        COLORS("Colors", "The seven colors everything else is mixed from"),
        READING("Motion and reading", "Animations, high contrast, and text that is raised until it can be read");

        final String title, help;
        Part(String title, String help) { this.title = title; this.help = help; }
    }

    private static final java.util.Set<Part> OPEN = java.util.EnumSet.noneOf(Part.class);

    @Override protected String hint() { return "A theme is only tried on until it is saved"; }

    public ThemeScreen(Screen parent) { super(parent, MenuTools.Place.THEME); }

    @Override
    protected void build() {
        int columns = rows.width() >= 300 ? 3 : 2;
        for (int start = 0; start < ThemeService.PRESETS.size(); start += columns) {
            List<String> names = ThemeService.PRESETS.subList(start, Math.min(ThemeService.PRESETS.size(), start + columns));
            rows.fullRow(box -> {
                List<AbstractWidget> tiles = new ArrayList<>();
                int width = (box.width() - (columns - 1) * 4) / columns;
                for (int i = 0; i < names.size(); i++) {
                    String name = names.get(i);
                    tiles.add(new ThemeTile(box.x() + i * (width + 4), 1, width, box.height() - 2, service.preset(name),
                            () -> name.equals(editing.name), () -> choosePreset(name)));
                }
                return tiles;
            });
        }

        for (Part part : Part.values()) {
            boolean open = OPEN.contains(part);
            rows.fold(part.title, part.help, () -> part == Part.COLORS && editing.name.equals("Custom") ? "your own" : "", open, () -> {
                if (!OPEN.remove(part)) OPEN.add(part);
                refresh();
            });
            if (open) switch (part) {
                case SHAPE -> shape();
                case COLORS -> colors();
                case READING -> reading();
            }
        }

        action(UiButton.quiet("Copy", () -> {
            minecraft.keyboardHandler.setClipboard(service.export(editing));
            say("Theme copied", true);
        }).tooltip("Copy this theme to share it"));
        action(UiButton.quiet("Paste", this::paste).tooltip("Use a copied theme"));
        // Until then it is only being tried on, and leaving takes it off again.
        action(UiButton.plain("Undo", () -> { editing = service.parse(service.export(original)); applied(); refresh(); }).activeWhen(() -> changed).tooltip("Back to what it was"));
        action(UiButton.primary("Save", this::save).activeWhen(() -> changed).tooltip("Keep this theme, and dress Minecraft in it if it has the clothes"));
    }

    private void colors() {
        color("Accent", "Marks, tracks and what is selected", () -> editing.accent, value -> editing.accent = value);
        color("Background", "The window", () -> editing.background, value -> editing.background = value);
        color("Panel", "Cards, buttons and HUD panels", () -> editing.panel, value -> editing.panel = value);
        color("Text", "", () -> editing.text, value -> editing.text = value);
        color("Quiet text", "Descriptions and labels", () -> editing.muted, value -> editing.muted = value);
        color("On", "Enabled modules", () -> editing.on, value -> editing.on = value);
        color("Off", "Disabled modules", () -> editing.off, value -> editing.off = value);
    }

    private void shape() {
        List<ThemeService.Style> styles = List.of(ThemeService.Style.values());
        rows.row("Style", "What the shapes are made of", box -> List.of(new UiChoice(box.x(), RowPane.CONTROL_Y, box.width(), RowPane.CONTROL, "Style",
                styles.stream().map(style -> style.title).toList(), () -> editing.style.title, chosen -> {
                    for (ThemeService.Style style : styles) if (style.title.equals(chosen)) editing.style = style;
                    applied();
                    refresh();
                })));
        if (editing.style != ThemeService.Style.TILE) {
            switchRow("Minecraft too", "Its menus, HUD and font, once this is saved", editing.dressGame, value -> { editing.dressGame = value; refresh(); });
            // What a style does not have yet is not offered.
            if (editing.dressGame && GameSkin.has(editing.style, GameSkin.Part.WORLD)) switchRow("World", "Blocks, items and creatures", editing.dressWorld, value -> editing.dressWorld = value);
            if (editing.dressGame && GameSkin.has(editing.style, GameSkin.Part.LIGHT)) switchRow("Light", "Mist, glow and colours. Off is faster", editing.dressLight, value -> editing.dressLight = value);
            if (editing.dressGame && GameSkin.has(editing.style, GameSkin.Part.SOUNDS)) switchRow("Sounds", "Menus, fights, digging and music", editing.dressSounds, value -> editing.dressSounds = value);
        }
        slider("Panel opacity", "How much of the world shows through", 0.2, 1, editing.panelOpacity, value -> editing.panelOpacity = value);
        slider("Corner cut", "0 is square", 0, 12, editing.cornerRadius, value -> editing.cornerRadius = (int) Math.round(value));
        slider("HUD scale", "On top of Minecraft's own GUI scale", HudScale.MINIMUM, HudScale.MAXIMUM, editing.hudScale,
                value -> editing.hudScale = value);
        switchRow("Shadows", "", editing.shadows, value -> editing.shadows = value);
    }

    private void reading() {
        switchRow("Animations", "", editing.uiAnimations, value -> editing.uiAnimations = value);
        slider("Animation speed", "", 0.25, 4, editing.animationSpeed, value -> editing.animationSpeed = value);
        switchRow("Reduced motion", "Nothing slides or fades, whatever else is set", editing.reducedMotion, value -> editing.reducedMotion = value);
        switchRow("High contrast", "Black, white and yellow only", editing.highContrast, value -> editing.highContrast = value);
        switchRow("Keep text readable", "Raise text a theme made too faint", editing.enforceContrast, value -> editing.enforceContrast = value);
    }

    private void choosePreset(String name) {
        // A preset is a palette. What somebody needs in order to read or bear the screen stays.
        Theme next = service.preset(name);
        next.reducedMotion = editing.reducedMotion;
        next.highContrast = editing.highContrast;
        next.enforceContrast = editing.enforceContrast;
        next.uiAnimations = editing.uiAnimations;
        next.hudScale = editing.hudScale;
        editing = next;
        applied();
        refresh();
    }

    private void color(String title, String detail, IntSupplier value, IntConsumer change) {
        rows.row(title, detail, box -> List.of(new ColorSwatch(box.x(), RowPane.CONTROL_Y, box.width(), RowPane.CONTROL, title, value, true,
                () -> minecraft.gui.setScreen(new ColorPickerScreen(this, value.getAsInt(), color -> {
                    change.accept(color);
                    editing.name = "Custom";
                    applied();
                })))));
    }

    private void slider(String title, String detail, double minimum, double maximum, double initial, DoubleConsumer change) {
        rows.sliderRow(title, detail, minimum, maximum, initial, value -> {
            change.accept(value);
            applied();
        });
    }

    private void switchRow(String title, String detail, boolean initial, Consumer<Boolean> change) {
        boolean[] value = { initial };
        rows.switchRow(title, detail, () -> value[0], on -> {
            value[0] = on;
            change.accept(on);
            applied();
        });
    }

    private void applied() {
        service.preview(editing);
        changed = !service.export(editing).equals(service.export(original));
    }

    private void paste() {
        try {
            editing = service.parse(minecraft.keyboardHandler.getClipboard());
            applied();
            say("Theme pasted", true);
            refresh();
        } catch (RuntimeException invalid) {
            say("The clipboard does not hold a theme", false);
        }
    }

    private void save() {
        applied();
        if (!service.save()) {
            say("The theme could not be saved", false);
            return;
        }
        saved = true;
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void onClose() {
        if (!saved) service.preview(original);
        super.onClose();
    }

    /** Leaving the whole menu without saving is a cancel too. */
    @Override
    public void abandoned() { if (!saved) service.preview(original); }
}
