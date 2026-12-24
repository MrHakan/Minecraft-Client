package me.mrhakan.agalarhack.module.world;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.MeleeSwing;
import me.mrhakan.agalarhack.services.WorldActions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Works the crops within reach, one action at a time, while you walk along them. */
public final class AutoFarm extends Module {
    public AutoFarm() { super("AutoFarm", Category.WORLD, "Harvests ripe crops around you and plants them again"); }

    private static final String OWNER = "autofarm";
    private int wait;

    @Override public void selfSettings() {
        addNumberSetting("range", 4, 1, 5, "How far to reach, in blocks");
        addNumberSetting("delay", 2, 0, 20, "Ticks between actions");
        addBooleanSetting("harvest", true, "Break crops that are fully grown");
        addBooleanSetting("replant", true, "Plant seeds from your hotbar on bare farmland");
    }

    @Override public void onEnable() { wait = 0; }
    @Override public void onDisable() { service(InventoryService.class).release(OWNER); }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gameMode == null || mc.gui.screen() != null || wait-- > 0) return;
        double range = Math.min(getNumberSetting("range", 4), mc.player.blockInteractionRange());
        for (BlockPos pos : WorldActions.nearest(mc.player.getEyePosition(), range)) {
            BlockState state = mc.level.getBlockState(pos);
            if (getBooleanSetting("harvest", true) && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
                mc.gameMode.startDestroyBlock(pos, Direction.UP);
                MeleeSwing.swing(mc);
                wait = (int) getNumberSetting("delay", 2);
                return;
            }
            if (getBooleanSetting("replant", true) && state.is(Blocks.FARMLAND) && mc.level.getBlockState(pos.above()).isAir() && plant(pos)) {
                wait = (int) getNumberSetting("delay", 2);
                return;
            }
        }
        service(InventoryService.class).release(OWNER);
    }

    private boolean plant(BlockPos farmland) {
        InventoryService inventory = service(InventoryService.class);
        int slot = inventory.findHotbar(stack -> stack.getItem() instanceof BlockItem item && item.getBlock() instanceof CropBlock);
        if (slot < 0 || !inventory.select(OWNER, 15, slot, false, true)) return false;
        return WorldActions.use(mc, new BlockHitResult(Vec3.atCenterOf(farmland).add(0, 0.4375, 0), Direction.UP, farmland, false));
    }
}
