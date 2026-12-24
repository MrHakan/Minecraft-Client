package me.mrhakan.agalarhack.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The name of an item is shown for a while after it is taken in hand; only the HUD knows for how much longer. */
@Mixin(Hud.class)
public interface HudAccessor {
    @Accessor("toolHighlightTimer") int agalarhack$toolHighlightTimer();
    @Accessor("lastToolHighlight") ItemStack agalarhack$lastToolHighlight();
}
