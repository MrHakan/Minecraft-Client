package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.skin.GameDress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets a theme put a button down a little crooked and write its label the theme's way. */
@Mixin(AbstractWidget.class)
public abstract class AbstractWidgetMixin {
    @Unique private boolean agalarhack$turned;

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void agalarhack$turn(GuiGraphicsExtractor graphics, CallbackInfo info) {
        agalarhack$turned = GameDress.turn(graphics, (AbstractWidget) (Object) this);
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void agalarhack$turnBack(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (agalarhack$turned) graphics.pose().popMatrix();
        agalarhack$turned = false;
    }

    @ModifyVariable(method = "extractScrollingStringOverContents", at = @At("HEAD"), argsOnly = true)
    private Component agalarhack$label(Component message) { return GameDress.label((AbstractWidget) (Object) this, message); }
}
