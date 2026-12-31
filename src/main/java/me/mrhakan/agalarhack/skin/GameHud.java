package me.mrhakan.agalarhack.skin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import me.mrhakan.agalarhack.mixin.BossAccessor;
import me.mrhakan.agalarhack.mixin.ChatAccessor;
import me.mrhakan.agalarhack.skin.Skin.HudParts;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.hud.HudGeometry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Puts the HUD of a skin in the place of the game's.
 *
 * <p>Each part stands in for one part of the game's and asks {@link GameSkin} every frame which of the
 * two to draw, so whatever another mod puts before or after one of them stays where it was, and the
 * game still decides when a part is there at all: no health in creative, no hotbar for a spectator.
 */
public final class GameHud {
    private GameHud() { }

    public static void register() {
        replace(VanillaHudElements.HOTBAR, HudParts::hotbar);
        replace(VanillaHudElements.HEALTH_BAR, HudParts::health);
        replace(VanillaHudElements.ARMOR_BAR, HudParts::armor);
        replace(VanillaHudElements.FOOD_BAR, HudParts::food);
        replace(VanillaHudElements.MOUNT_HEALTH, HudParts::mount);
        replace(VanillaHudElements.EXPERIENCE_LEVEL, HudParts::level);
        replace(VanillaHudElements.HELD_ITEM_TOOLTIP, HudParts::heldItem);
        HudElementRegistry.replaceElement(VanillaHudElements.AIR_BAR, theirs -> new Part(theirs, (hud, g) -> {
            // The game makes the sound of a bubble while it draws it, so it goes on drawing them where nobody looks.
            moved(theirs, g, 100_000);
            hud.air(g);
        }));
        HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("agalarhack", "begin"), g -> HudDrawing.begin());
        HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, theirs -> new Part(theirs, (hud, g) -> moved(theirs, g, bossesDown(g.guiWidth(), g.guiHeight()))));
        HudElementRegistry.replaceElement(VanillaHudElements.CHAT, theirs -> new Part(theirs, (hud, g) -> moved(theirs, g, -hud.chatUp(g.guiWidth()))));
        HudElementRegistry.attachElementBefore(VanillaHudElements.BOSS_BAR, Identifier.fromNamespaceAndPath("agalarhack", "skin"), g -> {
            if (GameSkin.skin() != null) GameSkin.skin().hud().more(g);
        });
    }

    // ------------------------------------------------------------------------- what is in the way

    private static final int HALF = 91, OFFHAND = 29, INDICATOR = 24, UNDER_NAME = 3, BOSS = 19;

    /** What there is on the screen that the client's widgets must not cover, in pixels of the screen. */
    public static List<Box> taken(int width, int height) {
        Minecraft client = Minecraft.getInstance();
        List<Box> taken = new ArrayList<>(HudDrawing.occupied());
        chat(taken, client, width, height);
        effects(taken, client, width);
        Box bosses = bosses(client, width, height);
        if (bosses != null) taken.add(GameSkin.skin() == null ? bosses : down(bosses, bossesDown(width, height)));
        if (client.gameMode != null && !client.gameMode.isSpectator()) {
            // As high as the name of what is in hand, which stands over hearts and armour.
            int high = client.gameMode.canHurtPlayer() ? 62 : 48;
            taken.add(new Box(width / 2 - HALF, height - high, 2 * HALF, high));
            for (boolean left : new boolean[] { true, false }) {
                int reach = hotbarReach(left);
                if (reach > HALF) taken.add(new Box(left ? width / 2 - reach : width / 2 + HALF, height - 24, reach - HALF, 24));
            }
        }
        // And nothing where one looks.
        int middle = middle(width);
        taken.add(new Box(width / 2 - middle, height / 2 - middle, 2 * middle, 2 * middle));
        return taken;
    }

    /** How far from the crosshair nothing may be. */
    public static int middle(int width) { return Math.min(40, width / 16); }

    /** How far the hotbar reaches from the middle of the screen, with what is beside it. */
    public static int hotbarReach(boolean left) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return HALF;
        if ((client.player.getMainArm().getOpposite() == HumanoidArm.LEFT) != left) return HALF + (client.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR ? INDICATOR : 0);
        return HALF + (client.player.getOffhandItem().isEmpty() ? 0 : OFFHAND);
    }

    /** What is being said, or all of it and the line one types in while the chat is open. */
    private static void chat(List<Box> taken, Minecraft client, int width, int height) {
        var chat = client.gui.hud.getChat();
        var lines = ((ChatAccessor) chat).agalarhack$trimmedMessages();
        int from = ((ChatAccessor) chat).agalarhack$chatScrollbarPos(), shown = 0;
        for (int i = Math.min(lines.size() - from, chat.getLinesPerPage()); i > 0 && shown == 0; i--)
            if (chat.isChatFocused() || client.gui.hud.getGuiTicks() - lines.get(from + i - 1).addedTime() < 200) shown = i;
        double scale = client.options.chatScale().get();
        if (chat.isChatFocused()) taken.add(new Box(0, height - 14, width, 14));
        if (shown == 0 || scale <= 0) return;
        int high = Mth.ceil(shown * (int) (client.font.lineHeight * (client.options.chatLineSpacing().get() + 1)) * scale);
        int bottom = height - 40 - (chat.isChatFocused() || GameSkin.skin() == null ? 0 : GameSkin.skin().hud().chatUp(width));
        taken.add(new Box(0, bottom - high, ChatComponent.getWidth(client.options.chatWidth().get()) + Mth.ceil(12 * scale), high));
    }

    /** The signs of the effects: the good ones on top, the others under them. */
    private static void effects(List<Box> taken, Minecraft client, int width) {
        int good = 0, bad = 0;
        if (client.player != null) for (var effect : client.player.getActiveEffects()) {
            if (!effect.showIcon()) continue;
            if (effect.getEffect().value().isBeneficial()) good++;
            else bad++;
        }
        if (good > 0) taken.add(new Box(width - 25 * good, 1, 25 * good, 24));
        if (bad > 0) taken.add(new Box(width - 25 * bad, 27, 25 * bad, 24));
    }

    /** The bars of all bosses with their names, where the game has them. Null without any. */
    private static Box bosses(Minecraft client, int width, int height) {
        int wide = 0, rows = 0;
        for (var boss : ((BossAccessor) client.gui.hud.getBossOverlay()).agalarhack$events().values()) {
            // The game stops at a third of the screen.
            if (rows > 0 && 12 + rows * BOSS >= height / 3) break;
            wide = Math.max(wide, Math.max(2 * HALF, client.font.width(boss.getName())));
            rows++;
        }
        return rows == 0 ? null : new Box((width - wide) / 2, 3, wide, rows * BOSS - 5);
    }

    /** How much lower they are, so that they keep clear of the client's name and of what the skin has along the upper edge. */
    private static int bossesDown(int width, int height) {
        Box bosses = bosses(Minecraft.getInstance(), width, height);
        if (bosses == null) return 0;
        List<Box> above = new ArrayList<>(HudDrawing.occupied());
        Box name = HudDrawing.name(width, height);
        if (name != null) above.add(name);
        above.sort(Comparator.comparingInt(Box::y));
        int down = 0;
        for (Box other : above) {
            Box at = down(bosses, down);
            if (HudGeometry.overlaps(at.x() - 4, at.y() - UNDER_NAME, at.width() + 8, at.height() + UNDER_NAME, other.x(), other.y(), other.width(), other.height())) down = other.bottom() + 2 - bosses.y();
        }
        return down;
    }

    private static Box down(Box box, int down) { return new Box(box.x(), box.y() + down, box.width(), box.height()); }

    // ------------------------------------------------------------------------------------- the parts

    private static void moved(HudElement theirs, GuiGraphicsExtractor g, int down) {
        g.pose().pushMatrix();
        g.pose().translate(0, down);
        theirs.extractRenderState(g);
        g.pose().popMatrix();
    }

    private static void replace(Identifier part, BiConsumer<HudParts, GuiGraphicsExtractor> ours) {
        HudElementRegistry.replaceElement(part, theirs -> new Part(theirs, ours));
    }

    private record Part(HudElement theirs, BiConsumer<HudParts, GuiGraphicsExtractor> ours) implements HudElement {
        @Override public void update(DeltaTracker time) { theirs.update(time); }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g) {
            Skin skin = GameSkin.skin();
            if (skin != null) ours.accept(skin.hud(), g);
            else theirs.extractRenderState(g);
        }
    }
}
