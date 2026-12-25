package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.skin.GameDress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Lets a skin with dark panels change the dark grey that every container writes its title in.
 *
 * <p>All the ways to write a text end in this one, so no container has to be known by name.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsMixin {
    @ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int agalarhack$ink(int colour) { return GameDress.ink(colour); }
}
