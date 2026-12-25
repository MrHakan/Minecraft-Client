package me.mrhakan.agalarhack.mixin;

import java.util.function.Consumer;
import me.mrhakan.agalarhack.skin.GameSkin;
import net.minecraft.client.resources.ClientPackSource;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the theme's skin to the packs the game finds in itself, while a theme that has one is worn. */
@Mixin(BuiltInPackSource.class)
public abstract class PackSourceMixin {
    @Inject(method = "loadPacks", at = @At("TAIL"))
    private void agalarhack$skin(Consumer<Pack> result, CallbackInfo info) {
        // The same class finds the data packs of a server, which has no interface to dress.
        if ((Object) this instanceof ClientPackSource source) GameSkin.supply(result, source.getVanillaPack().fullResources());
    }
}
