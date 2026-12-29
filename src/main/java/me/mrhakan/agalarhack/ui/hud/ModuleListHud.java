package me.mrhakan.agalarhack.ui.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.HudLayoutManager;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.Hud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Uses exactly the same measured rectangle for drawing and HUD editor anchors. */
public final class ModuleListHud {
    private int width = 120, height = 12;
    private final RowAnimations animations = new RowAnimations();

    /*
     * Formatting/sorting/font measurement used to run once per rendered frame. Those values can
     * only change on a client tick, a setting change, or a screen-height change that changes the row
     * ceiling, so retain the settled model between frames and leave only animation/render work in
     * the render-rate path.
     */
    private final ArrayList<ModuleListModel.Entry> entryBuffer = new ArrayList<>(64);
    private final ArrayList<String> animationIds = new ArrayList<>(64);
    private final HashMap<String, RowAnimations.Row> motionById = new HashMap<>(64);
    private List<ModuleListModel.Row> rows = List.of();
    /** What the rows that are still to be seen say, and all that is drawn: the rows, and behind them those on their way out. */
    private final java.util.LinkedHashMap<String, ModuleListModel.Row> known = new java.util.LinkedHashMap<>();
    private final ArrayList<ModuleListModel.Row> drawn = new ArrayList<>(64);
    private int cachedTick = Integer.MIN_VALUE;
    private int cachedMaximum = Integer.MIN_VALUE;
    private int cachedFontIdentity = Integer.MIN_VALUE;
    private long cachedModelKey = Long.MIN_VALUE;
    private int cachedTotalEntries;
    private int cachedContentWidth;
    /** Of all there are, and not only of those there is room for: how many fit must not depend on how many fitted before. */
    private int widest;
    private int cachedCountWidth;
    private String cachedCountText = "";
    private boolean active;

    public int width() { return width; }
    public int height() { return height; }

    public void render(GuiGraphicsExtractor g, Minecraft mc) {
        var manager = AgalarHackClient.moduleManager;
        var options = manager.getModule("ModuleList");
        width = 120; height = mc.font.lineHeight;
        if (options == null || !options.isToggled()) {
            if (active) reset();
            active = false;
            return;
        }
        active = true;

        boolean background = options.getBooleanSetting("background", false);
        boolean sideBar = options.getBooleanSetting("sideBar", false);
        boolean showCount = options.getBooleanSetting("showCount", false);
        int padding = background || sideBar ? 4 : 0;
        int rowGap = (int) Math.round(options.getNumberSetting("rowGap", 0));
        int rowHeight = mc.font.lineHeight + (background ? 4 : 0) + rowGap;
        int headerHeight = showCount ? mc.font.lineHeight + 2 : 0;
        var layout = AgalarHackClient.HUD_LAYOUT;
        int maximum = Math.min((int) options.getNumberSetting("maximumRows", 32),
                Math.max(0, (layout.logicalHeight(g.guiHeight()) - 8 - headerHeight) / Math.max(1, rowHeight)));
        // Between the effects above and the chat or whatever a theme has below, there may be room for fewer.
        int head = headerHeight - rowGap, wanted = Math.min(maximum, cachedTotalEntries);
        if (wanted > 0) {
            var free = layout.placeList("modules", g.guiWidth(), g.guiHeight(), Math.max(widest, showCount ? cachedCountWidth : 0) + padding * 2, head, rowHeight, wanted);
            int fitting = free == null ? 0 : (free.height() - head) / rowHeight;
            if (fitting < wanted) maximum = fitting;
        }

        // Something else is in the place of what no longer fits, so those rows go at once and do not slide.
        boolean squeezed = cachedMaximum != Integer.MIN_VALUE && cachedMaximum != maximum;
        refreshModel(manager.getModuleList(), options, maximum, mc);
        if (rows.isEmpty() && animations.tracked() == 0) return;

        int contentWidth = showCount ? Math.max(cachedContentWidth, cachedCountWidth) : cachedContentWidth;
        width = Math.max(1, Math.min(Math.max(1, layout.logicalWidth(g.guiWidth()) - 8), contentWidth + padding * 2));
        height = Math.max(1, head + rows.size() * rowHeight);
        var at = layout.placeList("modules", g.guiWidth(), g.guiHeight(), width, head, rowHeight, Math.max(1, rows.size()));
        if (at == null) return;
        int x = at.x(), y = at.y();
        String alignment = options.getStringSetting("alignment", "Right");
        var anchor = layout.get("modules").anchor;
        boolean right = alignment.equals("Right") || alignment.equals("Anchor") &&
                (anchor == HudLayoutManager.Anchor.TOP_RIGHT || anchor == HudLayoutManager.Anchor.BOTTOM_RIGHT);
        boolean shadow = options.getBooleanSetting("textShadow", true);
        var theme = ClientServices.require(ThemeService.class).current();
        boolean animate = options.getBooleanSetting("rowAnimations", true) && theme.motionEnabled();
        double slide = (right ? 1 : -1) * options.getNumberSetting("slideDistance", 14);

        /*
         * Animation identity is the stable module id, not its display text. Dynamic suffixes such as
         * speed/mode readouts may change every tick; treating that text as identity made an unchanged
         * module fade out and back in whenever only its label changed.
         */
        var placed = animations.update(animationIds, rowHeight, slide,
                options.getNumberSetting("animationSpeed", 0.25), animate && !squeezed);
        motionById.clear();
        for (var motion : placed) motionById.put(motion.id(), motion);
        // The row of a module that was switched off is not in the model any more, and is still to be seen for a moment.
        known.keySet().retainAll(motionById.keySet());
        for (var row : rows) known.put(row.id(), row);
        drawn.clear();
        drawn.addAll(rows);
        if (known.size() > rows.size()) for (var row : known.values()) if (!animationIds.contains(row.id())) drawn.add(row);

        if (showCount) {
            int countX = right ? x + width - padding - cachedCountWidth : x + padding;
            g.text(mc.font, cachedCountText, countX, y, ClientUiTheme.MUTED, shadow);
        }

        int listY = y + headerHeight;
        for (int index = 0; index < drawn.size(); index++) {
            var row = drawn.get(index);
            var motion = motionById.get(row.id());
            boolean overflow = ModuleListModel.isOverflow(row);
            int order = index < rows.size() || motion == null ? index : (int) Math.round(motion.y() / rowHeight);
            int color;
            if (overflow) color = ClientUiTheme.MUTED;
            else if (theme.highContrast) color = ClientUiTheme.ACCENT;
            else color = switch (options.getStringSetting("colorMode", "Category")) {
                case "Accent" -> ClientUiTheme.ACCENT;
                case "Rainbow" -> Hud.rainbow((order + 1) * 300, theme);
                default -> ClientUiTheme.category(row.category());
            };

            // The box is as wide as what stays, and one that leaves may have been wider.
            int wide = index < rows.size() ? width : Math.max(width, row.width() + padding * 2);
            int rowX = x + (right ? width - wide : 0) + (motion == null ? 0 : (int) Math.round(motion.offsetX()));
            int rowY = listY + (motion == null ? 0 : (int) Math.round(motion.y()));
            int alpha = motion == null ? 255 : (int) Math.round(Math.max(0, Math.min(1, motion.alpha())) * 255);
            if (alpha <= 0) continue;
            String text = HudText.fitWithEllipsis(row.text(), Math.max(0, wide - padding * 2), value -> mc.font.width(value),
                    (value, availableWidth) -> mc.font.plainSubstrByWidth(value, availableWidth));
            int visualHeight = rowHeight - rowGap;
            if (ClientUiTheme.look() != null) {
                int line = mc.font.width(text) + 10;
                ClientUiTheme.look().line(g, right ? rowX + wide - padding - line + 5 : rowX + padding - 5, rowY - (background ? 0 : 1), line, visualHeight + (background ? 0 : 1), alpha);
            } else if (background) g.fill(rowX, rowY, rowX + wide, rowY + visualHeight, fade(ClientUiTheme.PANEL, alpha));
            else {
                // Enough of a ground to be read against a bright sky, and no box.
                int line = mc.font.width(text) + 6;
                ClientUiTheme.shade(g, right ? rowX + wide - padding - line + 3 : rowX + padding - 3, rowY, line, visualHeight, alpha);
            }
            if (sideBar) {
                int edge = right ? rowX + wide - 2 : rowX;
                g.fill(edge, rowY, edge + 2, rowY + visualHeight, fade(color, alpha));
            }
            int textX = right ? rowX + wide - padding - mc.font.width(text) : rowX + padding;
            g.text(mc.font, text, textX, rowY + (background ? 2 : 0), fade(color, alpha), shadow);
        }
    }

    private void refreshModel(List<Module> modules, Module options, int maximum, Minecraft mc) {
        int tick = mc.player == null ? Integer.MIN_VALUE : mc.player.tickCount;
        long modelKey = modelKey(options, maximum);
        int fontIdentity = System.identityHashCode(mc.font);
        if (tick == cachedTick && maximum == cachedMaximum && modelKey == cachedModelKey
                && fontIdentity == cachedFontIdentity) return;

        boolean widgets = options.getBooleanSetting("widgets", false);
        entryBuffer.clear();
        for (Module module : modules) {
            if (module.isToggled() && module.getBooleanSetting("showInHud", true) && (widgets || !module.showsItself())) {
                entryBuffer.add(new ModuleListModel.Entry(
                        module.getName(), module.getDisplayName() + (module.waits() ? " (waits)" : ""), module.getCategory().name));
            }
        }

        if (maximum > 0) widest = 0;
        rows = ModuleListModel.rows(entryBuffer,
                options.getStringSetting("displayMode", "Display"),
                options.getStringSetting("letterCase", "Normal"),
                options.getStringSetting("sorting", "Width"),
                maximum, this::measured, options.getBooleanSetting("overflowIndicator", true));

        animationIds.clear();
        int visibleModules = 0;
        int contentWidth = 0;
        for (var row : rows) {
            animationIds.add(row.id());
            contentWidth = Math.max(contentWidth, row.width());
            if (!ModuleListModel.isOverflow(row)) visibleModules++;
        }

        cachedTotalEntries = entryBuffer.size();
        cachedCountText = visibleModules == cachedTotalEntries
                ? cachedTotalEntries + " enabled"
                : visibleModules + "/" + cachedTotalEntries + " shown";
        cachedCountWidth = mc.font.width(cachedCountText);
        cachedContentWidth = contentWidth;
        cachedTick = tick;
        cachedMaximum = maximum;
        cachedModelKey = modelKey;
        cachedFontIdentity = fontIdentity;
    }

    private int measured(String text) {
        int width = Minecraft.getInstance().font.width(text);
        widest = Math.max(widest, width);
        return width;
    }

    private static long modelKey(Module options, int maximum) {
        long hash = 0xcbf29ce484222325L;
        hash = mix(hash, options.getStringSetting("displayMode", "Display").hashCode());
        hash = mix(hash, options.getStringSetting("letterCase", "Normal").hashCode());
        hash = mix(hash, options.getStringSetting("sorting", "Width").hashCode());
        hash = mix(hash, options.getBooleanSetting("overflowIndicator", true) ? 1 : 0);
        hash = mix(hash, options.getBooleanSetting("widgets", false) ? 1 : 0);
        return mix(hash, maximum);
    }

    private static long mix(long hash, int value) {
        return (hash ^ value) * 0x100000001b3L;
    }

    private void reset() {
        animations.clear();
        motionById.clear();
        known.clear();
        entryBuffer.clear();
        animationIds.clear();
        rows = List.of();
        cachedTick = Integer.MIN_VALUE;
        cachedMaximum = Integer.MIN_VALUE;
        cachedFontIdentity = Integer.MIN_VALUE;
        cachedModelKey = Long.MIN_VALUE;
        cachedTotalEntries = 0;
        cachedContentWidth = 0;
        widest = 0;
        cachedCountWidth = 0;
        cachedCountText = "";
    }

    private static int fade(int argb, int alpha) {
        int existing = (argb >>> 24) == 0 ? 255 : argb >>> 24;
        return ((existing * Math.max(0, Math.min(255, alpha)) / 255) << 24) | (argb & 0x00FFFFFF);
    }
}
