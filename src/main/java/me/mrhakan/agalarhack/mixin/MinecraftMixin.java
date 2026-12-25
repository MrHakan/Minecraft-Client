package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.services.BlockDigging;
import me.mrhakan.agalarhack.services.OpenScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets what works by itself go on: a dig without a held button, see {@link BlockDigging}, and all of it while another window is in front. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow private long lastActiveTime;

    /** The pause menu that comes up over a window that lost the focus would stop a world of one's own, and AutoGrind with it. */
    @Inject(method = "pauseIfInactive", at = @At("HEAD"), cancellable = true)
    private void agalarhack$workOn(CallbackInfo info) {
        if (!OpenScreens.working()) return;
        lastActiveTime = Util.getMillis();
        info.cancel();
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void agalarhack$keepDigging(boolean down, CallbackInfo info) {
        if (BlockDigging.takeHold()) info.cancel();
    }
}
