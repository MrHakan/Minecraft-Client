package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.skin.WorldTint;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets a skin have its say about grass, leaves and water where a biome brings a colour of its own. Everywhere else the
 * colour comes out of a picture, and that one is repainted with all the others.
 */
@Mixin(Biome.class)
public abstract class BiomeMixin {
    @Shadow @Final private BiomeSpecialEffects specialEffects;

    @Inject(method = "getBaseGrassColor", at = @At("RETURN"), cancellable = true)
    private void agalarhack$grass(CallbackInfoReturnable<Integer> info) { if (WorldTint.on() && specialEffects.grassColorOverride().isPresent()) info.setReturnValue(WorldTint.grass(info.getReturnValueI())); }

    /** The grass of a swamp has two greens of its own, whatever the biome says. */
    @Inject(method = "getGrassColor", at = @At("RETURN"), cancellable = true)
    private void agalarhack$swamp(double x, double z, CallbackInfoReturnable<Integer> info) {
        if (WorldTint.on() && specialEffects.grassColorModifier() == BiomeSpecialEffects.GrassColorModifier.SWAMP) info.setReturnValue(WorldTint.grass(info.getReturnValueI()));
    }

    @Inject(method = "getFoliageColor", at = @At("RETURN"), cancellable = true)
    private void agalarhack$leaves(CallbackInfoReturnable<Integer> info) { if (WorldTint.on() && specialEffects.foliageColorOverride().isPresent()) info.setReturnValue(WorldTint.leaves(info.getReturnValueI())); }

    @Inject(method = "getWaterColor", at = @At("RETURN"), cancellable = true)
    private void agalarhack$water(CallbackInfoReturnable<Integer> info) { if (WorldTint.on()) info.setReturnValue(WorldTint.water(info.getReturnValueI())); }
}
