package me.mrhakan.agalarhack.module.player;

import me.mrhakan.agalarhack.mixin.MinecraftAccessor;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.world.item.BlockItem;

/** Shortens the four ticks vanilla waits between uses of a held button. */
public final class FastPlace extends Module {
    public FastPlace() { super("FastPlace", Category.PLAYER, "Places blocks faster while you hold the use button"); }

    @Override public void selfSettings() {
        addNumberSetting("delay", 1, 0, 3, "Ticks between uses; vanilla waits 4");
        addBooleanSetting("blocksOnly", true, "Leave other items at their normal speed");
    }

    @Override public void onUpdate() {
        if (mc.player == null) return;
        if (getBooleanSetting("blocksOnly", true) && !(mc.player.getMainHandItem().getItem() instanceof BlockItem)
                && !(mc.player.getOffhandItem().getItem() instanceof BlockItem)) return;
        var client = (MinecraftAccessor) mc;
        int delay = (int) getNumberSetting("delay", 1);
        if (client.agalarhack$getRightClickDelay() > delay) client.agalarhack$setRightClickDelay(delay);
    }
}
