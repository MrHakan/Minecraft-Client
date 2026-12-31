package me.mrhakan.agalarhack.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** When a key, a button or the mouse was last touched, which the game keeps to draw less often for nobody. AntiAfk asks. */
@Mixin(FramerateLimitTracker.class)
public interface FramerateLimitTrackerAccessor {
    @Accessor("latestInputTime") long agalarhack$getLatestInputTime();
}
