package me.mrhakan.agalarhack.mixin;

import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which bosses have a bar on the screen, and what they are called. */
@Mixin(BossHealthOverlay.class)
public interface BossAccessor {
    @Accessor("events") Map<UUID, LerpingBossEvent> agalarhack$events();
}
