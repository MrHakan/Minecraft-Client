package me.mrhakan.agalarhack.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import java.util.Map;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The numbers a pass of a screen effect is given. The game writes them once; what changes from frame to frame is put in for the frame. */
@Mixin(PostPass.class)
public interface PostPassAccessor {
    @Accessor("customUniforms") Map<String, GpuBuffer> agalarhack$uniforms();
}
