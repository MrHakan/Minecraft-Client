package me.mrhakan.agalarhack.module.combat;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.world.item.BowItem;

/** Releases a drawn bow at a chosen power. The use button stays held, so vanilla starts the next draw itself. */
public final class BowRelease extends Module {
    public BowRelease() { super("BowRelease", Category.COMBAT, "Lets go of the bow as soon as it is drawn far enough, so holding the button keeps firing"); }

    @Override public void selfSettings() {
        addNumberSetting("power", 1, 0.2, 1, "Draw to reach before letting go; 1 is a full draw");
        addNumberSetting("extraTicks", 0, 0, 20, "Hold this much longer after reaching it");
    }

    @Override public void onUpdate() {
        if (mc.player == null || mc.gameMode == null || !mc.player.isUsingItem()
                || !(mc.player.getUseItem().getItem() instanceof BowItem)) return;
        int held = mc.player.getTicksUsingItem() - (int) getNumberSetting("extraTicks", 0);
        if (held > 0 && BowItem.getPowerForTime(held) >= getNumberSetting("power", 1)) mc.gameMode.releaseUsingItem(mc.player);
    }
}
