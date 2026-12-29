package me.mrhakan.agalarhack.skin;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.mixin.HudAccessor;
import me.mrhakan.agalarhack.skin.HudFigures.Condition;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.Hud;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What any HUD has to know about the player, and how the game shows an item in a slot. */
abstract class HudDrawing implements Skin.HudParts {
    /** What the parts have drawn in this frame, in the corners and along the upper edge. */
    private static final List<Box> OCCUPIED = new ArrayList<>();

    static void begin() { OCCUPIED.clear(); }
    static List<Box> occupied() { return OCCUPIED; }
    /** Says that there is something now where the game's own HUD has nothing. */
    static void occupy(int x, int y, int width, int height) { if (width > 0 && height > 0) OCCUPIED.add(new Box(x, y, width, height)); }

    /** Whether the game shows health at all, and with it everything else that is put on the glass. */
    static boolean mortal() {
        var mode = Minecraft.getInstance().gameMode;
        return mode != null && mode.canHurtPlayer() && player() != null;
    }

    /** The client's own name in pixels of the screen, or null while it is not in the upper left corner. */
    static Box name(int screenWidth, int screenHeight) {
        var layout = AgalarHackClient.HUD_LAYOUT;
        if (!layout.get("branding").visible) return null;
        Box at = layout.onScreen(layout.usual("branding", screenWidth, screenHeight, Hud.brandingWidth(), Hud.BRANDING_HEIGHT));
        return at.x() < 150 && at.y() < 30 ? at : null;
    }

    /** Where bars in the upper left corner begin: under that name. @param edge or else so far from the edge of the screen */
    static int underName(GuiGraphicsExtractor g, int edge) {
        Box name = name(g.guiWidth(), g.guiHeight());
        return name == null ? edge : name.bottom() + 5;
    }

    static int middle(GuiGraphicsExtractor g) { return g.guiWidth() / 2; }

    /** Whoever the camera is on, if that is a player. */
    static Player player() { return Minecraft.getInstance().getCameraEntity() instanceof Player player ? player : null; }

    static Condition condition(Player player) {
        return player.hasEffect(MobEffects.WITHER) ? Condition.WITHERED : player.hasEffect(MobEffects.POISON) ? Condition.POISONED
                : player.isFullyFrozen() ? Condition.FROZEN : Condition.WELL;
    }

    static long now() { return System.nanoTime() / 1_000_000; }

    /** The item in a slot with its count and its wear, and the little jump it makes when it has just been picked up. */
    static void item(GuiGraphicsExtractor g, Player player, ItemStack stack, int x, int y, int seed) {
        if (stack.isEmpty()) return;
        float pop = stack.getPopTime() - g.deltaTracker().getGameTimeDeltaPartialTick(false);
        g.pose().pushMatrix();
        if (pop > 0) {
            float squeeze = 1 + pop / 5;
            g.pose().translate(x + 8, y + 12).scale(1 / squeeze, (squeeze + 1) / 2).translate(-(x + 8), -(y + 12));
        }
        g.item(player, stack, x, y, seed);
        g.pose().popMatrix();
        g.itemDecorations(Minecraft.getInstance().font, stack, x, y);
    }

    /** How much of the name of the item in hand is still to be seen, 0 to 255: it is shown for a while after every change. */
    static int nameAlpha() { return Math.min(255, (int) (hud().agalarhack$toolHighlightTimer() * 256f / 10)); }

    static Component heldName() {
        ItemStack stack = hud().agalarhack$lastToolHighlight();
        if (stack.isEmpty()) return null;
        MutableComponent name = Component.empty().append(stack.getHoverName()).withStyle(stack.getRarity().color());
        return stack.has(DataComponents.CUSTOM_NAME) ? name.withStyle(ChatFormatting.ITALIC) : name;
    }

    private static HudAccessor hud() { return (HudAccessor) Minecraft.getInstance().gui.hud; }
}
