package me.mrhakan.agalarhack.module.player;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InputStateService;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Mining without holding the button. It stops at a screen, and gives the button back when switched off. */
public final class AutoMine extends Module {
    public AutoMine() { super("AutoMine", Category.PLAYER, "Holds the attack button on the block you are looking at"); }

    private boolean holding;

    @Override public void selfSettings() {
        addBooleanSetting("protectTool", true, "Stop when the tool is about to break");
        addNumberSetting("minimumDurability", 10, 1, 100, "Uses to leave on the tool");
    }

    @Override public void onUpdate() {
        if (mc.player == null) return;
        ItemStack tool = mc.player.getMainHandItem();
        boolean spent = getBooleanSetting("protectTool", true) && tool.isDamageableItem()
                && tool.getMaxDamage() - tool.getDamageValue() <= getNumberSetting("minimumDurability", 10);
        if (mc.gui.screen() == null && !spent && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            mc.options.keyAttack.setDown(true);
            holding = true;
        } else release();
    }

    @Override public void onDisable() { release(); }

    private void release() {
        if (holding) mc.options.keyAttack.setDown(InputStateService.physicallyDown(mc.options.keyAttack));
        holding = false;
    }
}
