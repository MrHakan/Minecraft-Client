package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.skin.GameDress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.StringWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts a strip under a title that would otherwise be written on a picture. */
@Mixin(AbstractStringWidget.class)
public abstract class StringWidgetMixin {
    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"))
    private void agalarhack$strip(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if ((Object) this instanceof StringWidget widget) GameDress.strip(graphics, widget);
    }
}
