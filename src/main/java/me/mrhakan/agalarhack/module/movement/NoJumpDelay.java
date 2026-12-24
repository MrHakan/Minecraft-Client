package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.mixin.LivingEntityAccessor;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;

/** Vanilla makes a held jump key wait ten ticks between jumps, which shows on stairs and under low ceilings. */
public final class NoJumpDelay extends Module {
    public NoJumpDelay() { super("NoJumpDelay", Category.MOVEMENT, "Removes the half-second wait between jumps when you hold jump"); }

    @Override public void onUpdate() {
        if (mc.player != null) ((LivingEntityAccessor) mc.player).agalarhack$setNoJumpDelay(0);
    }
}
