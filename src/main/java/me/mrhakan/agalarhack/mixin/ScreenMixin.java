package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.skin.GameDress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The theme's pictures in place of the panorama, the blur and the shade behind a menu. */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
    private void agalarhack$backdrop(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (GameDress.backdrop(graphics, (Screen) (Object) this)) info.cancel();
    }

    /** Blurring is for a view that something is put in front of. A drawing is there to be looked at. */
    @Inject(method = "extractBlurredBackground", at = @At("HEAD"), cancellable = true)
    private void agalarhack$sharp(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (GameDress.drawn()) info.cancel();
    }

    /** Every way to shade what is behind a menu ends here, also for a screen that shades only the part under its tabs. */
    @Inject(method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V", at = @At("HEAD"), cancellable = true)
    private void agalarhack$paused(GuiGraphicsExtractor graphics, int x, int y, int width, int height, CallbackInfo info) {
        graphics.enableScissor(x, y, x + width, y + height);
        boolean veiled = GameDress.veil(graphics, (Screen) (Object) this);
        graphics.disableScissor();
        if (veiled) info.cancel();
    }

    @Inject(method = "extractTransparentBackground", at = @At("HEAD"), cancellable = true)
    private void agalarhack$veil(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (GameDress.veil(graphics, (Screen) (Object) this)) info.cancel();
    }

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void agalarhack$under(GuiGraphicsExtractor graphics, CallbackInfo info) { GameDress.under(graphics, (Screen) (Object) this); }

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements()V"))
    private void agalarhack$label(GuiGraphicsExtractor graphics, CallbackInfo info) { GameDress.stamp(graphics, (Screen) (Object) this); }
}
