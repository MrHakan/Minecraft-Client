package me.mrhakan.agalarhack.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The pause after breaking a block, which FastBreak shortens. */
@Mixin(MultiPlayerGameMode.class)
public interface MultiPlayerGameModeAccessor {
    @Accessor("destroyDelay") int agalarhack$getDestroyDelay();
    @Accessor("destroyDelay") void agalarhack$setDestroyDelay(int ticks);
}
