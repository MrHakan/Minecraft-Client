package me.mrhakan.agalarhack.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The pause between uses of a held button, which FastPlace shortens. */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("rightClickDelay") int agalarhack$getRightClickDelay();
    @Accessor("rightClickDelay") void agalarhack$setRightClickDelay(int ticks);
}
