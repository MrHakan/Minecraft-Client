package me.mrhakan.agalarhack.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.mrhakan.agalarhack.module.render.Xray;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** With Xray on, a block that is not on its list is air to whoever builds the mesh, and hides nothing behind it. */
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    @ModifyExpressionValue(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState agalarhack$onlyWhatIsWanted(BlockState state) {
        return Xray.shows(state.getBlock()) ? state : Blocks.AIR.defaultBlockState();
    }
}
