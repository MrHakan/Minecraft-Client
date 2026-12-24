package me.mrhakan.agalarhack.module.player;

import me.mrhakan.agalarhack.mixin.MultiPlayerGameModeAccessor;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;

/** Vanilla waits five ticks after each block. The time a block takes to break is unchanged; the server decides that. */
public final class FastBreak extends Module {
    public FastBreak() { super("FastBreak", Category.PLAYER, "Removes the pause between breaking one block and starting the next"); }

    @Override public void selfSettings() {
        addNumberSetting("delay", 0, 0, 4, "Ticks to wait between blocks; vanilla waits 5");
    }

    @Override public void onUpdate() {
        if (mc.gameMode == null) return;
        var controls = (MultiPlayerGameModeAccessor) mc.gameMode;
        int delay = (int) getNumberSetting("delay", 0);
        if (controls.agalarhack$getDestroyDelay() > delay) controls.agalarhack$setDestroyDelay(delay);
    }
}
