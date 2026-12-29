package me.mrhakan.agalarhack.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.mrhakan.agalarhack.module.movement.FastClimb;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Nobody goes down a ladder faster than the game holds them, whatever speed they are given. FastClimb asks for more here. */
@Mixin(LivingEntity.class)
public abstract class ClimbMixin {
    @ModifyExpressionValue(method = "handleOnClimbable", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(DD)D"))
    private double agalarhack$slide(double held, Vec3 delta) {
        Minecraft client = Minecraft.getInstance();
        return client != null && (Object) this == client.player ? FastClimb.down(held, delta.y) : held;
    }
}
