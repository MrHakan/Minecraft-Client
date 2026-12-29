package me.mrhakan.agalarhack.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.mrhakan.agalarhack.module.movement.Sprint;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets a sprint that Sprint has begun sideways go on. Hunger, walls and water still end it. */
@Mixin(LocalPlayer.class)
public abstract class SprintMixin {
    @ModifyExpressionValue(method = "shouldStopRunSprinting", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/ClientInput;hasForwardImpulse()Z"))
    private boolean agalarhack$sideways(boolean forward) { return forward || Sprint.keepsSideways(); }
}
