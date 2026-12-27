package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.services.Company;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the body be walked while Freecam has the camera.
 *
 * <p>Vanilla stops moving the player, and telling the server where they are, as soon as the camera is another entity. That is right for a spectator and for
 * somebody who only looks around, and it leaves AutoGrind standing where it was.
 */
@Mixin(LocalPlayer.class)
public abstract class DetachedCameraMixin {
    @Inject(method = "isControlledCamera", at = @At("HEAD"), cancellable = true)
    private void agalarhack$walksWithoutCamera(CallbackInfoReturnable<Boolean> info) {
        if (Company.walksWithoutCamera()) info.setReturnValue(true);
    }
}
