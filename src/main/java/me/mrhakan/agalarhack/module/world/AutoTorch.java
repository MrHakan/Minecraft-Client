package me.mrhakan.agalarhack.module.world;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.WorldActions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Lights the way: a torch at your feet whenever the block light there is too low. */
public final class AutoTorch extends Module {
    public AutoTorch() { super("AutoTorch", Category.WORLD, "Puts a torch down where it is dark enough for monsters"); }

    private static final String OWNER = "autotorch";
    private int wait;

    @Override public void selfSettings() {
        addNumberSetting("light", 3, 0, 13, "Place one at or below this block light; monsters need 0");
        addNumberSetting("cooldown", 20, 5, 200, "Ticks to wait after placing one");
        addBooleanSetting("undergroundOnly", true, "Not where the sky lights the ground");
    }

    @Override public void onEnable() { wait = 0; }
    @Override public void onDisable() { service(InventoryService.class).release(OWNER); }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null || !mc.player.onGround() || wait-- > 0) return;
        BlockPos feet = mc.player.blockPosition();
        if (mc.level.getBrightness(LightLayer.BLOCK, feet) > getNumberSetting("light", 3)
                || getBooleanSetting("undergroundOnly", true) && mc.level.getBrightness(LightLayer.SKY, feet) > 0
                || !mc.level.getBlockState(feet).isAir() || !mc.level.getBlockState(feet.below()).isFaceSturdy(mc.level, feet.below(), Direction.UP)) {
            wait = 0;
            return;
        }
        InventoryService inventory = service(InventoryService.class);
        int slot = inventory.findHotbar(stack -> stack.is(Items.TORCH) || stack.is(Items.SOUL_TORCH) || stack.is(Items.COPPER_TORCH));
        if (slot < 0 || !inventory.select(OWNER, 12, slot, false, true)) return;
        WorldActions.use(mc, new BlockHitResult(Vec3.atBottomCenterOf(feet), Direction.UP, feet.below(), false));
        inventory.release(OWNER);
        wait = (int) getNumberSetting("cooldown", 20);
    }
}
