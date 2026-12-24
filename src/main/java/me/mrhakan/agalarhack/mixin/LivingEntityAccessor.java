package me.mrhakan.agalarhack.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The wait before a held jump key jumps again, which NoJumpDelay removes. */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("noJumpDelay") void agalarhack$setNoJumpDelay(int ticks);
}
