package me.mrhakan.agalarhack.ui;

import java.util.List;
import me.mrhakan.agalarhack.services.ContrastRules;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/**
 * The REDACTED style: everything is a strip of tape torn off by hand, a sheet of card under another
 * one, or a stamp on a label, and nothing lies quite straight.
 *
 * <p>The pieces are pale pictures that take whatever colour they are given, so the style works with
 * any palette. They are drawn by {@code tools/redacted}.
 */
public final class RedactedStyle {
    private static final Identifier[] TAPES = { piece("tape_0"), piece("tape_1"), piece("tape_2") };
    private static final Identifier[] SCRATCHES = { piece("scratches_0"), piece("scratches_1"), piece("scratches_2") };
    private static final Identifier CARD = piece("card"), PAPER = piece("paper"), LABEL = piece("label"), BARCODE = piece("barcode"), SLOT = piece("slot");
    public static final int INK = 0xFF0A0A0B;
    /** Above this a shape is a sheet and no longer a strip. */
    private static final int TALLEST_STRIP = 40;
    public static final int LABEL_HEIGHT = 24;

    /** The pictures behind the menus of the game, each as wide as sixteen is to nine. */
    public enum Backdrop {
        TITLE("title"), WORLDS("worlds"), SETTINGS("settings"), PAUSED("paused");

        private final Identifier texture;
        Backdrop(String name) { texture = Identifier.fromNamespaceAndPath("agalarhack", "textures/redacted/" + name + ".png"); }
    }

    /** The signs of the HUD, white with a black edge, to be given a colour. */
    public enum Sign {
        CROSS("sign_cross"), VEST("sign_vest"), FOOD("sign_food"), BUBBLE("sign_bubble"), HOOF("sign_hoof");

        private final Identifier sprite;
        Sign(String name) { sprite = piece(name); }
    }

    private RedactedStyle() { }

    private static Identifier piece(String name) { return Identifier.fromNamespaceAndPath("agalarhack", "redacted/" + name); }

    // -------------------------------------------------------------------------------------- pieces

    /** A strip of tape, or a sheet if it is tall. {@code under} is what looks out from below it, or 0. */
    static void strip(GuiGraphicsExtractor g, int x, int y, int width, int height, int fill, int under) {
        boolean sheet = height > TALLEST_STRIP;
        // By where it is across and never by how far down: a list that is scrolled must not flicker.
        int cut = Math.floorMod(x * 7 + width * 31, TAPES.length);
        Identifier shape = !sheet ? TAPES[cut] : dark(fill) ? CARD : PAPER;
        if (under >>> 24 != 0) g.blitSprite(GuiPipeline.TEXTURED, shape, x - 1, y - 1, width + 3, height + 3, under);
        if (fill >>> 24 == 0) return;
        g.blitSprite(GuiPipeline.TEXTURED, shape, x, y, width, height, fill);
        if (!sheet && dark(fill)) g.blitSprite(GuiPipeline.TEXTURED, SCRATCHES[cut], x, y, width, height, ClientUiTheme.withAlpha(0xFFFFFF, fill >>> 24));
    }

    public static void tape(GuiGraphicsExtractor g, int x, int y, int width, int height, int colour) { strip(g, x, y, width, height, colour, 0); }

    /** A small card with nothing under it, for a slot. */
    public static void card(GuiGraphicsExtractor g, int x, int y, int width, int height, int colour) {
        g.blitSprite(GuiPipeline.TEXTURED, SLOT, x, y, width, height, colour);
    }

    public static void sign(GuiGraphicsExtractor g, Sign sign, int x, int y, int size, int colour) {
        g.blitSprite(GuiPipeline.TEXTURED, sign.sprite, x, y, size, size, colour);
    }

    /** A window: a sheet of paper on two of black card, neither of them put down straight. */
    static void stack(GuiGraphicsExtractor g, Box box, int paper) {
        sheet(g, box, 5, -0.8, INK);
        sheet(g, box, 4, 0.7, ClientUiTheme.mix(INK, 0xFFFFFFFF, 0.13));
        g.blitSprite(GuiPipeline.TEXTURED, dark(paper) ? CARD : PAPER, box.x() - 2, box.y() - 2, box.width() + 4, box.height() + 4, paper);
    }

    private static void sheet(GuiGraphicsExtractor g, Box box, int larger, double degrees, int colour) {
        float middleX = box.x() + box.width() / 2f, middleY = box.y() + box.height() / 2f;
        g.pose().pushMatrix();
        g.pose().rotateAbout(steady(degrees, Math.max(box.width(), box.height())), middleX, middleY);
        g.blitSprite(GuiPipeline.TEXTURED, CARD, box.x() - larger, box.y() - larger, box.width() + larger * 2, box.height() + larger * 2, colour);
        g.pose().popMatrix();
    }

    /** Turned by so many degrees, or less where that would move the ends of it by more than three pixels. */
    private static float steady(double degrees, int length) {
        double most = Math.atan(3.0 / Math.max(1, length / 2.0));
        return (float) Math.clamp(Math.toRadians(degrees), -most, most);
    }

    /** What the star is elsewhere: a short stroke of a marker. */
    static void stroke(GuiGraphicsExtractor g, int cx, int cy, int size, int colour) {
        int half = Math.max(1, Math.round(size * 0.7f));
        for (int row = -size; row <= size; row++) {
            int lean = Math.round(-row * 0.35f);
            g.fill(cx - half + lean, cy + row, cx + half + lean + 1, cy + row + 1, colour);
        }
    }

    /** What a screen is called, on a label with a barcode, where there is room for it at the bottom right. */
    public static void label(GuiGraphicsExtractor g, Font font, int screenWidth, int screenHeight, String name, List<Box> taken) {
        String words = ClientUiTheme.truncate(font, name.strip(), 92);
        if (words.isEmpty()) return;
        int width = Math.max(58, font.width(words) + 12);
        Box box = new Box(screenWidth - width - 5, screenHeight - LABEL_HEIGHT - 5, width, LABEL_HEIGHT);
        if (taken.stream().anyMatch(other -> other.x() < box.right() && other.right() > box.x() && other.y() < box.bottom() && other.bottom() > box.y())) return;
        g.pose().pushMatrix();
        g.pose().rotateAbout((float) Math.toRadians(-1.5), box.x() + width / 2f, box.y() + LABEL_HEIGHT / 2f);
        g.blitSprite(GuiPipeline.TEXTURED, LABEL, box.x(), box.y(), width, LABEL_HEIGHT);
        g.text(font, words, box.x() + 6, box.y() + 4, INK, false);
        g.blitSprite(GuiPipeline.TEXTURED, BARCODE, box.x() + 6, box.y() + 14, 46, 6);
        g.pose().popMatrix();
    }

    /** Fills the screen with a picture and cuts off what is too much, a little of it following the mouse. */
    public static void backdrop(GuiGraphicsExtractor g, Backdrop picture, int width, int height, boolean still) {
        double wide = 16 / 9.0, shape = width / (double) Math.max(1, height);
        // The middle of the picture that has the shape of the screen, a little closer than it would have to be.
        double across = 0.97 * Math.min(1, shape / wide), down = 0.97 * Math.min(1, wide / shape);
        double leanX = still ? 0 : Math.clamp(g.mouseX() / (double) Math.max(1, width) - 0.5, -0.5, 0.5) * 0.02;
        double leanY = still ? 0 : Math.clamp(g.mouseY() / (double) Math.max(1, height) - 0.5, -0.5, 0.5) * 0.02;
        double left = 0.5 - across / 2 + leanX, top = 0.5 - down / 2 + leanY;
        g.blit(picture.texture, 0, 0, width, height, (float) left, (float) (left + across), (float) top, (float) (top + down));
    }

    // --------------------------------------------------------------------------------------- tilt

    /**
     * How far a control is turned, in radians. The same for one label every time, so a menu looks the
     * same whenever it is opened, and never so much that its ends are somewhere else than the mouse
     * finds them.
     */
    public static float tilt(String label, int width, int height, double pixels) {
        int end = label.indexOf(':');
        int seed = (end < 0 ? label : label.substring(0, end)).hashCode() * 31 + width;
        seed = (seed ^ seed >>> 15) * 0x2C1B3C6D;
        double share = ((seed >>> 8 & 0xFFFF) / 65535.0) * 2 - 1;
        // Nothing lies straight: a share close to none is pushed away from it.
        share = Math.copySign(0.35 + 0.65 * Math.abs(share), share);
        double most = Math.min(Math.toRadians(2.2), Math.atan(pixels / Math.max(8, Math.max(width, height) / 2.0)));
        return (float) (share * most);
    }

    private static boolean dark(int colour) { return ContrastRules.relativeLuminance(colour) < 0.18; }
}
