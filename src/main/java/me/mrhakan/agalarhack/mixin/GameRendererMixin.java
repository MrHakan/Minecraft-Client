package me.mrhakan.agalarhack.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import me.mrhakan.agalarhack.module.render.CameraTweaks;
import me.mrhakan.agalarhack.skin.SceneLight;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets CameraTweaks suppress the damage camera shake, and tells the light of a skin what the camera sees.
 *
 * <p>Vanilla has no option for the shake, and it is applied inside a private renderer method, so
 * cancelling that method is the only route. It affects the local camera transform only: nothing
 * about the player's position, rotation or packets changes.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void agalarhack$skipHurtBob(CameraRenderState state, PoseStack poseStack, CallbackInfo info) {
        if (CameraTweaks.suppressHurtCamera()) info.cancel();
    }

    @Shadow @Final private GameRenderState gameRenderState;
    @Shadow @Final private List<PostChain> appliedPostEffects;

    /** The one matrix that has the bobbing of a walk in it is made in there and handed on. */
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
    private Matrix4f agalarhack$seen(Matrix4f projection) {
        SceneLight.drawnWith(projection);
        return projection;
    }

    @Inject(method = "applyPostEffects", at = @At("HEAD"))
    private void agalarhack$tellScene(CallbackInfo info) { SceneLight.begin(appliedPostEffects, gameRenderState); }

    @Inject(method = "applyPostEffects", at = @At("RETURN"))
    private void agalarhack$forgetScene(CallbackInfo info) { SceneLight.end(); }
}
