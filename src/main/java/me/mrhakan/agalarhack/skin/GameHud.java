package me.mrhakan.agalarhack.skin;

import java.util.function.BiConsumer;
import me.mrhakan.agalarhack.skin.Skin.HudParts;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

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
        HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, theirs -> new Part(theirs, (hud, g) -> moved(theirs, g, hud.bossesDown())));
        HudElementRegistry.attachElementBefore(VanillaHudElements.BOSS_BAR, Identifier.fromNamespaceAndPath("agalarhack", "skin"), g -> {
            if (GameSkin.skin() != null) GameSkin.skin().hud().more(g);
        });
    }

    /** What the HUD that is worn takes in the lower left corner, where the client writes its own lines. */
    public static int lowerLeft() { return GameSkin.skin() == null ? 0 : GameSkin.skin().hud().lowerLeft(); }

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
