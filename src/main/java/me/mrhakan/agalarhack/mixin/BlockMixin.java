package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.module.render.Xray;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What Xray leaves standing has all its sides. This is the rule vanilla's renderer goes by and Fabric's does too. */
@Mixin(Block.class)
public abstract class BlockMixin {
    @Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true)
    private static void agalarhack$everySide(BlockState state, BlockState neighbour, Direction direction, CallbackInfoReturnable<Boolean> info) {
        if (Xray.active() && !Xray.shows(neighbour.getBlock())) info.setReturnValue(true);
    }
}
