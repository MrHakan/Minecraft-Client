package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.module.render.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets Zoom narrow the field of view past the 30 degrees the option stops at.
 *
 * <p>Vanilla's own answer is changed after it is worked out, so sprinting, spyglasses and fluids keep
 * their effect and the player's setting is never touched.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void agalarhack$zoom(float partialTicks, CallbackInfoReturnable<Float> info) {
        float fov = info.getReturnValue(), zoomed = Zoom.apply(fov);
        if (zoomed != fov) info.setReturnValue(zoomed);
    }
}
