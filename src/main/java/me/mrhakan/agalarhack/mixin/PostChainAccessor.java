package me.mrhakan.agalarhack.mixin;

import java.util.List;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The passes of a screen effect, for telling them about the scene. */
@Mixin(PostChain.class)
public interface PostChainAccessor {
    @Accessor("passes") List<PostPass> agalarhack$passes();
}
