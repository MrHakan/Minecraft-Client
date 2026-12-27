package me.mrhakan.agalarhack.mixin;

import java.util.List;
import me.mrhakan.agalarhack.skin.WorldTint;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The leaves of birches and spruces are one fixed green everywhere. With a skin on they are the skin's. */
@Mixin(BlockColors.class)
public abstract class BlockColorsMixin {
    @Inject(method = "createDefault", at = @At("RETURN"))
    private static void agalarhack$leaves(CallbackInfoReturnable<BlockColors> info) {
        BlockColors colors = info.getReturnValue();
        colors.register(List.of(WorldTint.BIRCH), Blocks.BIRCH_LEAVES);
        colors.register(List.of(WorldTint.SPRUCE), Blocks.SPRUCE_LEAVES);
    }
}
