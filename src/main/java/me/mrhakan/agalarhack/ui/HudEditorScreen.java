package me.mrhakan.agalarhack.ui;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.HudLayoutManager.WidgetState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import me.mrhakan.agalarhack.ui.components.Explained;
import me.mrhakan.agalarhack.ui.components.HelpLine;
import me.mrhakan.agalarhack.ui.components.UiButton;
import me.mrhakan.agalarhack.ui.components.UiChip;
import me.mrhakan.agalarhack.ui.components.UiChoice;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag-and-drop HUD editor with grid snapping and overlap diagnostics. */
public class HudEditorScreen extends Screen implements me.mrhakan.agalarhack.ui.ClientScreen {
    @Override public Screen parentScreen() { return parent; }
    private List<String> widgetOrder=List.of();
    private List<String> widgets(){return widgetOrder;}
    private int gridSize(){return AgalarHackClient.HUD_LAYOUT.editorOptions().gridSize;}
    private int snapThreshold(){return AgalarHackClient.HUD_LAYOUT.editorOptions().snapStrength;}
    private int safeMargin(){return AgalarHackClient.HUD_LAYOUT.editorOptions().safeMargin;}
    /** The panel: its tabs, the line with the name of a widget by which it is dragged, and the lines of controls under it. */
    private static final int WIDTH = 312, NAME = 20, LINE = 19, PAD = 8;
    private static final List<String> GRIDS = List.of("off", "5", "10", "15", "20"), PULLS = List.of("0", "2", "4", "6", "8", "10", "12"), MARGINS = List.of("0", "4", "8", "12", "16");
    private static final String SHORTCUTS = "Drag widgets, Shift-click for several. Ctrl with an arrow nudges them, Ctrl+D lines them up, Ctrl+Z undoes";
    /* Where the panel was left, and whether its lower part is open, for as long as the game runs. */
    private static int panelDx, panelDy;
    private static boolean helpers;
    private Box panel = new Box(0, 0, 1, 1);
    private final HelpLine help = new HelpLine();
    private boolean draggingPanel;
    private double panelGrabX, panelGrabY;
    private final Set<String> selection=new LinkedHashSet<>();

    private final Screen parent;
    private String selected;
    private String dragging;
    private double grabX;
    private double grabY;

    private final Map<String, Bounds> bounds = new LinkedHashMap<>();
    /**
     * Whole-layout snapshots. Arranging a HUD is an experiment, and reset is not an undo: it throws
     * away the entire layout rather than the last thing you did.
     */
    private final me.mrhakan.agalarhack.ui.state.LayoutHistory<WidgetState> history =
            new me.mrhakan.agalarhack.ui.state.LayoutHistory<>(WidgetState::copy);

    public HudEditorScreen(Screen parent) {
        this(parent, "branding");
    }

    private HudEditorScreen(Screen parent, String selected) {
        super(Component.literal("HUD Editor"));
        this.parent = parent;
        this.selected = widgets().contains(selected) ? selected : "branding";
        selection.add(this.selected);
    }

    @Override
    public void init() {
        super.init();
        widgetOrder=me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.ui.hud.HudRegistry.class).ids();
        layoutPanel();
    }

    /**
     * The tools float in the middle of the screen, where no HUD widget lives, so that the edges - where
     * they all live - are free down to the last pixel. The panel moves out of the way by its title.
     */
    private void layoutPanel() {
        var layout = AgalarHackClient.HUD_LAYOUT;
        var options = layout.editorOptions();
        var state = layout.get(selected);
        int panelWidth = Math.min(WIDTH, width - 8), room = panelWidth - PAD * 2;
        int foot = HelpLine.heightOf(Math.clamp(Explained.lines(font, List.of(SHORTCUTS), room), 2, 4));
        int panelHeight = MenuTools.TABS + NAME + LINE * (helpers ? 3 : 2) + LINE + foot + 6;
        panel = new Box(Math.clamp((width - panelWidth) / 2 + panelDx, 0, Math.max(0, width - panelWidth)),
                Math.clamp((height - panelHeight) / 2 + panelDy, 0, Math.max(0, height - panelHeight)), panelWidth, panelHeight);
        MenuTools.tabs(panel.x() + 4, panel.y() + 3, panel.width() - 8, MenuTools.Place.HUD, parent, this::addRenderableWidget);
        help.place(new Box(panel.x() + PAD, panel.bottom() - foot - 2, room, foot));

        int left = panel.x() + PAD, right = panel.right() - PAD, y = panel.y() + MenuTools.TABS + 3;
        UiButton choose = UiButton.quiet("Choose\u2026", () -> minecraft.gui.setScreen(new me.mrhakan.agalarhack.ui.components.ChoiceScreen(this, "HUD widget", widgets(),
                id -> title(id) + (layout.get(id).visible ? "" : " (hidden)"), this::select))).tooltip("Picks a widget by its name, hidden ones included");
        addRenderableWidget(choose.bounds(right - choose.getWidth(), y, choose.getWidth(), 17));

        y += NAME;
        int x = left;
        x = put(new UiChip(x, y, 17, "Shown", "Whether it is on the screen at all", () -> layout.get(selected).visible, on -> { layout.toggleVisible(selected); rebuildWidgets(); }));
        x = put(new UiChip(x, y, 17, "Locked", "A locked widget cannot be dragged", () -> layout.get(selected).locked, on -> { layout.get(selected).locked = on; layout.save(); }));
        List<String> corners = java.util.Arrays.stream(me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.values()).map(HudEditorScreen::corner).toList();
        addRenderableWidget(new UiChoice(right - 88, y, 88, 17, "Held by the", corners, () -> corner(layout.get(selected).anchor), chosen -> {
            // The corner it keeps its distance from when the window changes size.
            for (int turn = 0; turn < corners.size() && !corner(layout.get(selected).anchor).equals(chosen); turn++) layout.cycleAnchor(selected);
        }));

        y += LINE;
        x = left;
        x = put(quiet(x, y, "To front", "Draws it over the others", () -> {
            int index = 0;
            for (String id : widgets()) layout.get(id).zOrder = index++;
            layout.get(selected).zOrder = index;
            layout.save();
        }));
        x = put(quiet(x, y, "Reset", "Back to where it was before anything was moved", () -> {
            history.record(layout.snapshot());
            layout.reset(selected);
        }));
        if (registry().failed(selected)) put(quiet(x, y, "Retry", "This widget failed and was switched off", () -> registry().retry(selected)));

        y += LINE;
        addRenderableWidget(new me.mrhakan.agalarhack.ui.components.FoldRow(left, y, room, 17, "Grid and snapping", "What a widget lines up with while it is dragged",
                () -> (options.gridVisible ? "grid " + options.gridSize : "no grid") + (options.snapping ? ", snapping" : ""), helpers, () -> { helpers = !helpers; rebuildWidgets(); }));
        if (!helpers) return;
        y += LINE;
        int each = (room - 6) / 4;
        x = left;
        addRenderableWidget(new UiChoice(x, y, each, 17, "Grid", GRIDS, () -> options.gridVisible ? Integer.toString(options.gridSize) : "off", chosen -> {
            options.gridVisible = !chosen.equals("off");
            if (options.gridVisible) options.gridSize = Integer.parseInt(chosen);
            layout.saveEditorOptions();
        }).labelled());
        addRenderableWidget(new UiChoice(x += each + 2, y, each, 17, "Snap", List.of("off", "on"), () -> options.snapping ? "on" : "off", chosen -> {
            options.snapping = chosen.equals("on");
            layout.saveEditorOptions();
        }).labelled());
        addRenderableWidget(new UiChoice(x += each + 2, y, each, 17, "Pull", PULLS, () -> Integer.toString(options.snapStrength), chosen -> {
            options.snapStrength = Integer.parseInt(chosen);
            layout.saveEditorOptions();
        }).labelled());
        addRenderableWidget(new UiChoice(x + each + 2, y, each, 17, "Edge", MARGINS, () -> Integer.toString(options.safeMargin), chosen -> {
            options.safeMargin = Integer.parseInt(chosen);
            layout.saveEditorOptions();
        }).labelled());
    }

    /** @return where the next one goes */
    private int put(net.minecraft.client.gui.components.AbstractWidget widget) {
        addRenderableWidget(widget);
        return widget.getRight() + 2;
    }

    private UiButton quiet(int x, int y, String label, String tooltip, Runnable action) {
        UiButton button = UiButton.quiet(label, () -> { action.run(); rebuildWidgets(); }).tooltip(tooltip);
        return button.bounds(x, y, button.getWidth(), 17);
    }

    /** Whether a point is on the line with the name, which is what the panel is dragged by. */
    private boolean onHandle(double y) { return y >= panel.y() + MenuTools.TABS && y < panel.y() + MenuTools.TABS + NAME; }

    private void select(String id) {
        selected = id;
        selection.clear();
        selection.add(id);
    }

    /** A hidden widget is only in the way, until it is the one being worked on. */
    private boolean shown(String id) { return selection.contains(id) || AgalarHackClient.HUD_LAYOUT.get(id).visible; }

    private static String corner(me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor anchor){
        return anchor.name().toLowerCase(java.util.Locale.ROOT).replace('_',' ');
    }

    private static me.mrhakan.agalarhack.ui.hud.HudRegistry registry(){
        return me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.ui.hud.HudRegistry.class);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // Most of the world stays visible: where a widget should go depends on what is behind it.
        if (minecraft.level == null) super.extractBackground(graphics);
        graphics.fill(0, 0, width, height, ClientUiTheme.withAlpha(ClientUiTheme.look() != null ? 0xFF0A0A0B : ClientUiTheme.SIDEBAR, 0x90));
        if (!AgalarHackClient.HUD_LAYOUT.editorOptions().gridVisible) {
            return;
        }
        int limit = height;
        for (int x = 0; x < width; x += gridSize()) {
            graphics.fill(x, 0, x + 1, limit, x % (gridSize() * 5) == 0 ? ClientUiTheme.withAlpha(ClientUiTheme.TEXT, 0x24) : ClientUiTheme.withAlpha(ClientUiTheme.TEXT, 0x0E));
        }
        for (int y = 0; y < limit; y += gridSize()) {
            graphics.fill(0, y, width, y + 1, y % (gridSize() * 5) == 0 ? ClientUiTheme.withAlpha(ClientUiTheme.TEXT, 0x24) : ClientUiTheme.withAlpha(ClientUiTheme.TEXT, 0x0E));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (!event.isLeftMouse()) {
            return false;
        }
        if (panel.contains(event.x(), event.y())) {
            draggingPanel = onHandle(event.y());
            panelGrabX = event.x() - panelDx;
            panelGrabY = event.y() - panelDy;
            return true;
        }

        updateBounds();
        for (int i = widgets().size() - 1; i >= 0; i--) {
            String id = widgets().get(i);
            Bounds b = bounds.get(id);
            if (b != null && shown(id) && b.contains(toHud(event.x()), toHud(event.y()))) {
                boolean shift=event.hasShiftDown();
                boolean other=!id.equals(selected);
                selected = id;
                if(other)rebuildWidgets();
                if(shift){if(!selection.add(id))selection.remove(id);return true;}
                if(!selection.contains(id)){selection.clear();selection.add(id);}
                if(AgalarHackClient.HUD_LAYOUT.get(id).locked)return true;
                // Recorded before the first pixel moves: a snapshot taken afterwards would restore
                // the change it is meant to undo. One drag is one undo step, not one per pixel.
                history.record(AgalarHackClient.HUD_LAYOUT.snapshot());
                dragging = id;
                grabX = toHud(event.x()) - b.x;
                grabY = toHud(event.y()) - b.y;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingPanel) {
            int left = panel.x() - panelDx, top = panel.y() - panelDy;
            panelDx = Math.clamp((int) Math.round(event.x() - panelGrabX), -left, Math.max(-left, width - panel.width() - left));
            panelDy = Math.clamp((int) Math.round(event.y() - panelGrabY), -top, Math.max(-top, height - panel.height() - top));
            rebuildWidgets();
            return true;
        }
        if (dragging == null || !event.isLeftMouse()) {
            return super.mouseDragged(event, dragX, dragY);
        }
        Bounds b = boundsFor(dragging);
        Point snapped = snapPosition(dragging,
                (int) Math.round(toHud(event.x()) - grabX),
                (int) Math.round(toHud(event.y()) - grabY),
                b.width, b.height);
        moveSelection(snapped.x-b.x,snapped.y-b.y,false);
        updateBounds();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingPanel = false;
        if (dragging != null && event.isLeftMouse()) {
            Bounds b = boundsFor(dragging);
            Point snapped = snapPosition(dragging,
                    (int) Math.round(toHud(event.x()) - grabX),
                    (int) Math.round(toHud(event.y()) - grabY),
                    b.width, b.height);
            moveSelection(snapped.x-b.x,snapped.y-b.y,true);
            AgalarHackClient.HUD_LAYOUT.save();
            dragging = null;
            updateBounds();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        if (dragging != null) {
            AgalarHackClient.HUD_LAYOUT.save();
            dragging = null;
        }
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        updateBounds();
        Set<String> overlaps = overlappingWidgets();
        // Everything from here to the matching pop is drawn in the HUD's own space. An editor that
        // drew widget boxes at screen scale while the HUD drew at another would be showing a layout
        // nobody is going to see.
        graphics.pose().pushMatrix();
        graphics.pose().scale(hudScale(), hudScale());
        if(dragging!=null){
            graphics.fill(hudWidth()/2,0,hudWidth()/2+1,hudHeight(),ClientUiTheme.withAlpha(ClientUiTheme.ACCENT, 0x80));
            graphics.fill(0,hudHeight()/2,hudWidth(),hudHeight()/2+1,ClientUiTheme.withAlpha(ClientUiTheme.ACCENT, 0x80));
            Bounds moving=bounds.get(dragging);
            for(var entry:bounds.entrySet())if(!selection.contains(entry.getKey())&&shown(entry.getKey())){
                Bounds other=entry.getValue();
                if(moving.x==other.x)graphics.fill(other.x,0,other.x+1,hudHeight(),ClientUiTheme.withAlpha(ClientUiTheme.SUCCESS, 0x80));
                if(moving.y==other.y)graphics.fill(0,other.y,hudWidth(),other.y+1,ClientUiTheme.withAlpha(ClientUiTheme.SUCCESS, 0x80));
            }
        }

        for (String id : widgets()) {
            Bounds b = bounds.get(id);
            if (!shown(id)) continue;
            WidgetState state = AgalarHackClient.HUD_LAYOUT.get(id);
            boolean active = selection.contains(id);
            boolean collision = overlaps.contains(id);
            int fill = ClientUiTheme.withAlpha(active ? ClientUiTheme.mix(ClientUiTheme.PANEL, ClientUiTheme.ACCENT, 0.25) : ClientUiTheme.PANEL,
                    state.visible ? 0x98 : 0x48);
            int border = collision ? ClientUiTheme.DANGER : active ? ClientUiTheme.ACCENT : ClientUiTheme.withAlpha(ClientUiTheme.MUTED, state.visible ? 0xFF : 0x80);
            graphics.fill(b.x, b.y, b.x + b.width, b.y + b.height, fill);
            graphics.outline(b.x, b.y, b.width, b.height, border);
            int ink = state.visible ? ClientUiTheme.TEXT : ClientUiTheme.MUTED;
            if (b.height >= font.lineHeight) {
                String label = title(id) + (state.visible ? "" : " (hidden)") + (state.locked ? " (locked)" : "");
                graphics.text(font, ClientUiTheme.truncate(font, label, b.width - 6), b.x + 3, b.y + Math.min(4, Math.max(1, (b.height - 8) / 2)), ink, true);
            }
        }
        graphics.pose().popMatrix();

        drawPanel(graphics, overlaps);
        super.extractRenderState(graphics);
    }

    private void drawPanel(GuiGraphicsExtractor graphics, Set<String> overlaps) {
        ClientUiTheme.window(graphics, panel);
        Explained.rule(graphics, panel.x() + 1, panel.y() + MenuTools.TABS - 1, panel.right() - 1);
        int x = panel.x() + PAD, y = panel.y() + MenuTools.TABS + 8;
        String name = title(selected) + (selection.size() > 1 ? " and " + (selection.size() - 1) + " more" : "");
        name = ClientUiTheme.truncate(font, name, panel.width() - 90);
        graphics.text(font, name, x, y, ClientUiTheme.MARKING, false);
        WidgetState state = AgalarHackClient.HUD_LAYOUT.get(selected);
        String where = state.offsetX + " across, " + state.offsetY + (state.anchor.name().startsWith("BOTTOM") ? " up" : " down");
        if (x + font.width(name) + 8 + font.width(where) < panel.right() - 64) graphics.text(font, where, x + font.width(name) + 8, y, ClientUiTheme.ASIDE, false);
        // What overlaps is only worth a word while nothing else is being asked.
        help.draw(graphics, font, Explained.current(children()), overlaps.isEmpty() ? SHORTCUTS
                : "On top of each other: " + String.join(", ", overlaps.stream().map(this::title).toList()));
    }

    private void moveSelection(int dx,int dy,boolean anchor){
        updateBounds();
        int minDx=Integer.MIN_VALUE,maxDx=Integer.MAX_VALUE,minDy=Integer.MIN_VALUE,maxDy=Integer.MAX_VALUE;
        for(String id:selection){if(AgalarHackClient.HUD_LAYOUT.get(id).locked)continue;Bounds b=bounds.get(id);
            minDx=Math.max(minDx,safeMargin()-b.x);maxDx=Math.min(maxDx,hudWidth()-safeMargin()-b.width-b.x);
            minDy=Math.max(minDy,safeMargin()-b.y);maxDy=Math.min(maxDy,hudHeight()-safeMargin()-b.height-b.y);
        }
        if(minDx==Integer.MIN_VALUE)return;
        if(maxDx<minDx){minDx=0;maxDx=0;}
        if(maxDy<minDy){minDy=0;maxDy=0;}
        dx=me.mrhakan.agalarhack.ui.hud.HudGeometry.clamp(dx,minDx,maxDx);dy=me.mrhakan.agalarhack.ui.hud.HudGeometry.clamp(dy,minDy,maxDy);
        for(String id:selection){if(AgalarHackClient.HUD_LAYOUT.get(id).locked)continue;Bounds b=bounds.get(id);
            AgalarHackClient.HUD_LAYOUT.moveTo(id,b.x+dx,b.y+dy,width,height,b.width,b.height,anchor,false);
        }
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event){
        if(AgalarHackClient.closesMenu(event,false)){ClientScreen.closeAll();return true;}
        boolean control=event.hasControlDownWithQuirk();
        boolean shift=event.hasShiftDown();
        // The letter shortcuts follow the keyboard layout, as vanilla's copy and paste do.
        boolean z=event.shortcutKey()==InputConstants.KEYCODE_Z;
        // Ctrl+Z and Ctrl+Shift+Z / Ctrl+Y, which is what every editor uses.
        if(control && z && !shift){ return applyHistory(history.undo(AgalarHackClient.HUD_LAYOUT.snapshot()),"Undo"); }
        if(control && ((z && shift) || event.shortcutKey()==InputConstants.KEYCODE_Y)){
            return applyHistory(history.redo(AgalarHackClient.HUD_LAYOUT.snapshot()),"Redo");
        }
        if(control && event.key()==InputConstants.KEY_D){ return duplicateSelection(); }
        if(control && (event.isLeft() || event.isRight() || event.isUp() || event.isDown())){
            int step=shift?10:1;
            history.record(AgalarHackClient.HUD_LAYOUT.snapshot());
            moveSelection(event.isRight()?step:event.isLeft()?-step:0,event.isDown()?step:event.isUp()?-step:0,false);
            AgalarHackClient.HUD_LAYOUT.save();return true;
        }
        return super.keyPressed(event);
    }

    /** @return true when something was restored, so the key is only swallowed when it did something */
    private boolean applyHistory(Map<String,WidgetState> restored,String what){
        if(restored==null) return false;
        AgalarHackClient.HUD_LAYOUT.applySnapshot(restored);
        AgalarHackClient.HUD_LAYOUT.save();
        updateBounds();
        // Selection can name a widget the restored layout no longer has.
        selection.removeIf(id->AgalarHackClient.HUD_LAYOUT.get(id)==null);
        me.mrhakan.agalarhack.services.ClientServices.registry()
                .find(me.mrhakan.agalarhack.services.NotificationService.class)
                .ifPresent(notifications->notifications.publish(
                        me.mrhakan.agalarhack.services.NotificationService.Type.INFO,what+" layout change"));
        return true;
    }

    /**
     * Places the selected widgets slightly offset from where they are.
     *
     * <p>HUD widgets are a fixed registry, not user-created objects, so there is nothing to clone -
     * duplicating a widget id would produce a second widget nothing knows how to draw. What is
     * actually useful is copying one widget's placement onto the others in the selection, which is
     * the tedious part of lining a HUD up by hand.
     */
    private boolean duplicateSelection(){
        if(selected==null||selection.size()<2) return false;
        WidgetState source=AgalarHackClient.HUD_LAYOUT.get(selected);
        if(source==null) return false;
        history.record(AgalarHackClient.HUD_LAYOUT.snapshot());
        int step=Math.max(1,gridSize());
        int index=1;
        for(String id:selection){
            if(id.equals(selected)) continue;
            WidgetState target=AgalarHackClient.HUD_LAYOUT.get(id);
            if(target==null||target.locked) continue;
            target.anchor=source.anchor;
            target.offsetX=source.offsetX+step*index;
            target.offsetY=source.offsetY+step*index;
            index++;
        }
        AgalarHackClient.HUD_LAYOUT.save();
        updateBounds();
        return true;
    }

    private Point snapPosition(String id, int x, int y, int contentWidth, int contentHeight) {
        int maxX = Math.max(0, hudWidth() - contentWidth);
        int maxY = Math.max(0, hudHeight() - contentHeight);
        int snappedX = Math.max(0, Math.min(maxX, x));
        int snappedY = Math.max(0, Math.min(maxY, y));
        if (!AgalarHackClient.HUD_LAYOUT.editorOptions().snapping) {
            return new Point(snappedX, snappedY);
        }

        snappedX = Math.max(0, Math.min(maxX, Math.round(snappedX / (float) gridSize()) * gridSize()));
        snappedY = Math.max(0, Math.min(maxY, Math.round(snappedY / (float) gridSize()) * gridSize()));
        updateBounds();

        int bestX = snappedX;
        int bestXDistance = snapThreshold() + 1;
        int bestY = snappedY;
        int bestYDistance = snapThreshold() + 1;
        int[] ownX = {0, contentWidth / 2, contentWidth};
        int[] ownY = {0, contentHeight / 2, contentHeight};

        for (Map.Entry<String, Bounds> entry : bounds.entrySet()) {
            if (selection.contains(entry.getKey()) || !AgalarHackClient.HUD_LAYOUT.get(entry.getKey()).visible) {
                continue;
            }
            Bounds other = entry.getValue();
            int[] targetsX = {other.x, other.x + other.width / 2, other.x + other.width};
            int[] targetsY = {other.y, other.y + other.height / 2, other.y + other.height};
            for (int ownOffset : ownX) {
                for (int target : targetsX) {
                    int candidate = target - ownOffset;
                    int distance = Math.abs(candidate - snappedX);
                    if (distance <= snapThreshold() && distance < bestXDistance) {
                        bestXDistance = distance;
                        bestX = candidate;
                    }
                }
            }
            for (int ownOffset : ownY) {
                for (int target : targetsY) {
                    int candidate = target - ownOffset;
                    int distance = Math.abs(candidate - snappedY);
                    if (distance <= snapThreshold() && distance < bestYDistance) {
                        bestYDistance = distance;
                        bestY = candidate;
                    }
                }
            }
        }
        if(Math.abs(bestX+contentWidth/2-hudWidth()/2)<=snapThreshold())bestX=hudWidth()/2-contentWidth/2;
        if(Math.abs(bestY+contentHeight/2-hudHeight()/2)<=snapThreshold())bestY=hudHeight()/2-contentHeight/2;
        return new Point(Math.max(safeMargin(), Math.min(maxX-safeMargin(), bestX)), Math.max(safeMargin(), Math.min(maxY-safeMargin(), bestY)));
    }

    private Set<String> overlappingWidgets() {
        Set<String> overlaps = new LinkedHashSet<>();
        for (int i = 0; i < widgets().size(); i++) {
            Bounds a = bounds.get(widgets().get(i));
            for (int j = i + 1; j < widgets().size(); j++) {
                Bounds b = bounds.get(widgets().get(j));
                if (AgalarHackClient.HUD_LAYOUT.get(widgets().get(i)).visible && AgalarHackClient.HUD_LAYOUT.get(widgets().get(j)).visible && a != null && b != null && a.intersects(b)) {
                    overlaps.add(widgets().get(i));
                    overlaps.add(widgets().get(j));
                }
            }
        }
        return overlaps;
    }

    /**
     * The editor works in the same logical space the HUD draws in.
     *
     * <p>Widget boxes, guides, snapping and the mouse all go through these; the editor's own chrome
     * — title, status line, toolbar, grid — stays in screen coordinates, because it is the editor's
     * furniture rather than part of the HUD being arranged.
     */
    private int hudWidth() { return AgalarHackClient.HUD_LAYOUT.logicalWidth(width); }

    private int hudHeight() { return AgalarHackClient.HUD_LAYOUT.logicalHeight(height); }

    private float hudScale() { return (float) AgalarHackClient.HUD_LAYOUT.scale(); }


    private double toHud(double physical) {
        return me.mrhakan.agalarhack.services.HudScale.toLogical(physical, AgalarHackClient.HUD_LAYOUT.scale());
    }

    private void updateBounds() {
        widgetOrder=me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.ui.hud.HudRegistry.class).ids();
        bounds.clear();
        for (String id : widgets()) {
            bounds.put(id, boundsFor(id));
        }
    }

    private Bounds boundsFor(String id) {
        var measured=me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.ui.hud.HudRegistry.class).measure(id,hudWidth(),hudHeight());
        int w=measured.width(),h=measured.height();
        int x = AgalarHackClient.HUD_LAYOUT.resolveX(id, width, w);
        int y = AgalarHackClient.HUD_LAYOUT.resolveY(id, height, h);
        return new Bounds(x, y, w, h);
    }

    private String title(String id) {
        var component=me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.ui.hud.HudRegistry.class).get(id);
        return (component==null?id:component.title())+(registry().failed(id)?" (failed)":"");
    }

    private record Point(int x, int y) {
    }

    private record Bounds(int x, int y, int width, int height) {
        boolean contains(double px, double py) {
            return px >= x && px <= x + width && py >= y && py <= y + height;
        }

        boolean intersects(Bounds other) {
            return me.mrhakan.agalarhack.ui.hud.HudGeometry.overlaps(x,y,width,height,other.x,other.y,other.width,other.height);
        }
    }
}
