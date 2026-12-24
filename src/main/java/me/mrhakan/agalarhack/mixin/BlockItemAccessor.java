package me.mrhakan.agalarhack.mixin;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What an item would put down, asked without putting it down. */
@Mixin(BlockItem.class)
public interface BlockItemAccessor {
    @Invoker("getPlacementState") @Nullable BlockState agalarhack$placementState(BlockPlaceContext context);
}
