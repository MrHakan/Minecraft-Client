package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.services.OpenScreens;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the player's screen in front while AutoGrind uses a table or a furnace behind it; see {@link OpenScreens}. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void agalarhack$keepScreen(Screen next, CallbackInfo info) {
        if (OpenScreens.keeps(((Gui) (Object) this).screen(), next)) info.cancel();
    }
}
