package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.services.BlockDigging;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps vanilla from calling off a dig that a module made last tick; see {@link BlockDigging}. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void agalarhack$keepDigging(boolean down, CallbackInfo info) {
        if (BlockDigging.takeHold()) info.cancel();
    }
}
