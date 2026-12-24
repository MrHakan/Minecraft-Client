package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.module.render.Xray;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter.Cache;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** With Xray on, blocks do not lie in the dark of the stone that is no longer drawn around them. */
@Mixin(Cache.class)
public abstract class BlockLightCacheMixin {
    @Inject(method = "getLightCoords", at = @At("HEAD"), cancellable = true)
    private void agalarhack$fullyLit(BlockState state, BlockAndTintGetter level, BlockPos pos, CallbackInfoReturnable<Integer> info) {
        if (Xray.active()) info.setReturnValue(LightCoordsUtil.FULL_BRIGHT);
    }

    @Inject(method = "getShadeBrightness", at = @At("HEAD"), cancellable = true)
    private void agalarhack$noCorners(BlockState state, BlockAndTintGetter level, BlockPos pos, CallbackInfoReturnable<Float> info) {
        if (Xray.active()) info.setReturnValue(1.0F);
    }
}
