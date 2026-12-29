package me.mrhakan.agalarhack.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.render.Freecam;
import me.mrhakan.agalarhack.services.Company;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Gives the mouse to the camera while it is out of a body that is being walked; see {@link DetachedCameraMixin}.
 *
 * <p>Wrapped and not redirected: a call can only be redirected once, and with a second mod that does it the game would not start.
 */
@Mixin(MouseHandler.class)
public abstract class DetachedMouseMixin {
    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void agalarhack$turnCamera(LocalPlayer player, double x, double y, Operation<Void> turn) {
        if (Company.walksWithoutCamera() && AgalarHackClient.moduleManager.getModule("Freecam") instanceof Freecam camera) camera.turn(x, y);
        else turn.call(player, x, y);
    }
}
