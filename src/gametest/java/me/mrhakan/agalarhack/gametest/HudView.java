package me.mrhakan.agalarhack.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import me.mrhakan.agalarhack.ui.Box;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.ColoredRectangleRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Everything the HUD would draw in this very frame, and whose it is: a part of the game's, what a theme has in its place, or the
 * client's own.
 *
 * <p>It is drawn for a second time into a list instead of on the screen. So whether two things lie on each other is asked of
 * what is really there, and not of what the code that puts them there believes.
 */
final class HudView extends GuiRenderState {
    static final String OURS = "agalarhack:hud";
    /** What covers the whole screen on purpose, or is laid out against something else of the game's own. */
    private static final List<Identifier> PARTS = List.of(VanillaHudElements.MISC_OVERLAYS, VanillaHudElements.CROSSHAIR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.HEALTH_BAR,
            VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR, VanillaHudElements.MOUNT_HEALTH, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL,
            VanillaHudElements.INFO_BAR_FOREGROUND, VanillaHudElements.HOTBAR, VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.MOB_EFFECTS, VanillaHudElements.BOSS_BAR,
            VanillaHudElements.CHAT, VanillaHudElements.PLAYER_LIST, VanillaHudElements.SUBTITLES, Identifier.fromNamespaceAndPath("agalarhack", "skin"), Identifier.parse(OURS));
    /** How far the ground of a line may reach beyond what is written on it. */
    private static final int HEM = 16, SEAM = 3;

    enum Kind { TEXT, ITEM, SHAPE }

    /** @param text what it says, or the name of its kind @param colour 0 where it has none of its own */
    record Drawn(String part, Kind kind, String text, int colour, Box at) {
        boolean ours() { return part.equals(OURS); }
        @Override public String toString() { return part.substring(part.indexOf(':') + 1) + " " + text + " " + at.x() + ".." + at.right() + " x " + at.y() + ".." + at.bottom(); }
    }

    private static boolean watched;
    private static String part = "";
    private static Field words, ink;

    final List<Drawn> all = new ArrayList<>();
    private final Box screen;

    private HudView(int width, int height) { screen = new Box(0, 0, width, height); }

    /** Draws the HUD once more, as it is with the screen that is open. */
    static HudView of(Minecraft client) {
        watch();
        HudView view = new HudView(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
        client.gui.hud.extractRenderState(new GuiGraphicsExtractor(client, view, -1, -1));
        client.gui.hud.extractDeferredSubtitles();
        return view;
    }

    /** The same for the screen that is open, without the HUD behind it. */
    static HudView ofScreen(Minecraft client) {
        HudView view = new HudView(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
        client.gui.screen().extractRenderState(new GuiGraphicsExtractor(client, view, -1, -1));
        return view;
    }

    private static void watch() {
        if (watched) return;
        watched = true;
        for (Identifier id : PARTS) HudElementRegistry.replaceElement(id, theirs -> new HudElement() {
            @Override public void update(DeltaTracker time) { theirs.update(time); }
            @Override public void extractRenderState(GuiGraphicsExtractor g) {
                String outer = part;
                part = id.toString();
                try { theirs.extractRenderState(g); } finally { part = outer; }
            }
        });
    }

    // ------------------------------------------------------------------------------------- noting

    private void note(Kind kind, String text, int colour, ScreenArea area) {
        ScreenRectangle at = area.bounds();
        if (at == null) return;
        int left = Math.max(0, at.left()), top = Math.max(0, at.top()), right = Math.min(screen.width(), at.right()), bottom = Math.min(screen.height(), at.bottom());
        if (right > left && bottom > top) all.add(new Drawn(part, kind, text, colour, new Box(left, top, right - left, bottom - top)));
    }

    @Override public void addText(GuiTextRenderState state) {
        super.addText(state);
        try {
            if (words == null) {
                words = GuiTextRenderState.class.getDeclaredField("text");
                words.setAccessible(true);
                ink = GuiTextRenderState.class.getDeclaredField("color");
                ink.setAccessible(true);
            }
            StringBuilder text = new StringBuilder();
            ((FormattedCharSequence) words.get(state)).accept((index, style, point) -> { text.appendCodePoint(point); return true; });
            if (!text.toString().isBlank()) note(Kind.TEXT, "\"" + text + "\"", ink.getInt(state), state);
        } catch (ReflectiveOperationException moved) {
            throw new AssertionError("Cannot read what a text on the screen says; the field moved in this version of Minecraft", moved);
        }
    }

    @Override public void addItem(GuiItemRenderState state) { super.addItem(state); note(Kind.ITEM, "item", 0, state); }

    @Override public void addGuiElement(GuiElementRenderState state) { super.addGuiElement(state); shape(state); }

    @Override public void addBlitToCurrentLayer(BlitRenderState state) { super.addBlitToCurrentLayer(state); shape(state); }

    private void shape(GuiElementRenderState state) {
        int colour = state instanceof BlitRenderState blit ? blit.color() : state instanceof ColoredRectangleRenderState fill ? fill.col1() | fill.col2() & 0xFF000000 : -1;
        if (colour >>> 24 > 8) note(Kind.SHAPE, "shape", colour, state);
    }

    // ------------------------------------------------------------------------------------- asking

    List<Drawn> ours() { return all.stream().filter(Drawn::ours).toList(); }
    boolean says(String text) { return ours().stream().anyMatch(drawn -> drawn.kind == Kind.TEXT && drawn.text.contains(text)); }

    /** What of the client's lies on something of the game's or the theme's, and what of the theme's covers something it wrote elsewhere. */
    List<String> covered(boolean dressed) {
        List<String> found = new ArrayList<>();
        List<Drawn> theirs = all.stream().filter(drawn -> !drawn.ours() && !drawn.part.equals("minecraft:misc_overlays")).toList();
        for (Drawn own : ours()) {
            // What is written, and pictures, have to be free of everything. Their ground runs out over both ends of them.
            Box at = own.kind == Kind.SHAPE ? new Box(own.at.x() + HEM, own.at.y() + SEAM, own.at.width() - 2 * HEM, own.at.height() - 2 * SEAM) : own.at;
            theirs.stream().filter(other -> over(at, other.at, 1)).findFirst().ifPresent(other -> found.add(own + " on " + other));
        }
        // The letters of some themes reach well into the line above.
        List<Drawn> texts = ours().stream().filter(drawn -> drawn.kind == Kind.TEXT).toList();
        for (int i = 0; i < texts.size(); i++) for (int j = 0; j < i; j++) if (over(texts.get(i).at, texts.get(j).at, 7)) found.add(texts.get(i) + " on " + texts.get(j));
        // The parts of the game's own HUD were made to lie as they do. A theme's have to keep clear of each other.
        if (dressed) for (int i = 0; i < theirs.size(); i++) {
            Drawn text = theirs.get(i);
            if (text.kind != Kind.TEXT) continue;
            theirs.subList(i + 1, theirs.size()).stream().filter(other -> !other.part.equals(text.part) && over(text.at, other.at, 2)).findFirst().ifPresent(other -> found.add(other + " covers " + text));
        }
        return found;
    }

    /** Whether two lie on each other by at least so many pixels in both directions. */
    private static boolean over(Box a, Box b, int least) {
        return Math.min(a.right(), b.right()) - Math.max(a.x(), b.x()) >= least && Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y()) >= least;
    }

    /** The texts of the client's HUD, or of any other part, that nobody could read on what they stand on. */
    List<String> unreadable(Predicate<Drawn> which, int ground, double ratio) {
        return all.stream().filter(drawn -> drawn.kind == Kind.TEXT && which.test(drawn)
                && me.mrhakan.agalarhack.services.ContrastRules.contrastRatio(drawn.colour, ground) < ratio).map(drawn -> drawn.text + String.format(java.util.Locale.ROOT, " in %06x", drawn.colour & 0xFFFFFF)).toList();
    }
}
