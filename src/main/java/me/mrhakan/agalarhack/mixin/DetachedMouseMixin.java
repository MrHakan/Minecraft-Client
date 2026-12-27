package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.render.Freecam;
import me.mrhakan.agalarhack.services.Company;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Gives the mouse to the camera while it is out of a body that is being walked; see {@link DetachedCameraMixin}. */
@Mixin(MouseHandler.class)
public abstract class DetachedMouseMixin {
    @Redirect(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void agalarhack$turnCamera(LocalPlayer player, double x, double y) {
        if (Company.walksWithoutCamera() && AgalarHackClient.moduleManager.getModule("Freecam") instanceof Freecam camera) camera.turn(x, y);
        else player.turn(x, y);
    }
}
