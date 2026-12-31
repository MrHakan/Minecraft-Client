package me.mrhakan.agalarhack.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.mrhakan.agalarhack.services.BlockDigging;
import me.mrhakan.agalarhack.services.Company;
import me.mrhakan.agalarhack.services.OpenScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets what works by itself go on: a dig without a held button, see {@link BlockDigging}, and all of it while another window is in front. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow private long lastActiveTime;
    @Shadow public LocalPlayer player;

    /** The pause menu that comes up over a window that lost the focus would stop a world of one's own, and AutoGrind with it. */
    @Inject(method = "pauseIfInactive", at = @At("HEAD"), cancellable = true)
    private void agalarhack$workOn(CallbackInfo info) {
        if (!OpenScreens.working()) return;
        lastActiveTime = Util.getMillis();
        info.cancel();
    }

    /** What is under the crosshair of whoever is being walked, while the camera is somewhere else. What is done with the hands goes by it. */
    @ModifyExpressionValue(method = "pick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity agalarhack$pickFromBody(Entity camera) { return Company.walksWithoutCamera() ? player : camera; }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void agalarhack$keepDigging(boolean down, CallbackInfo info) {
        if (BlockDigging.takeHold()) info.cancel();
    }
}
