package me.mrhakan.agalarhack.services;

import java.util.List;
import java.util.function.Predicate;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.combat.Fighter;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Puts blocks from the hotbar into a list of cells, a few a tick, starting with whatever holds the rest up. */
public final class BlockPlacer {
    private final Module module;
    private final String owner;
    private final int priority;
    private final Fighter fighter;
    private final Minecraft mc = Minecraft.getInstance();

    public BlockPlacer(Module module, String owner, int priority) {
        this.module = module; this.owner = owner; this.priority = priority;
        fighter = new Fighter(module, owner, priority);
    }

    public void settings() {
        module.settings.addNumberSetting("blocksPerTick", 2, 1, 4, "How many blocks to place in one tick");
        module.settings.addBooleanSetting("breakCrystals", true, "Hit a crystal that is in the way of a block");
        fighter.rotationSetting();
    }

    /** What a crystal cannot blow away, hardest to miss last. */
    public static boolean blastProof(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && (item.getBlock() == Blocks.OBSIDIAN || item.getBlock() == Blocks.CRYING_OBSIDIAN
                || item.getBlock() == Blocks.NETHERITE_BLOCK || item.getBlock() == Blocks.REINFORCED_DEEPSLATE);
    }

    /** @return how many of the cells are still empty */
    public int fill(List<BlockPos> cells, Predicate<ItemStack> material) {
        int left = Math.clamp((int) Math.round(module.getNumberSetting("blocksPerTick", 2)), 1, 4), missing = 0;
        for (BlockPos cell : cells) {
            if (!mc.level.getBlockState(cell).canBeReplaced()) continue;
            missing++;
            if (left > 0 && put(cell, material, true)) left--;
        }
        if (missing == 0) release();
        return missing;
    }

    /** True when a click was spent, on this cell or on what it has to rest against. */
    private boolean put(BlockPos cell, Predicate<ItemStack> material, boolean support) {
        if (Vec3.atCenterOf(cell).distanceTo(mc.player.getEyePosition()) > mc.player.blockInteractionRange() + 0.5) return false;
        for (Entity entity : mc.level.getEntities(null, new AABB(cell))) {
            if (entity instanceof EndCrystal && module.getBooleanSetting("breakCrystals", true)) { MeleeSwing.attack(mc, entity); return true; }
            if (entity.blocksBuilding) return false;
        }
        BlockHitResult hit = WorldActions.against(mc.level, cell);
        if (hit == null) {
            // Hanging in the air. Something has to go beside it first, and below is out of the way.
            if (!support) return false;
            for (Direction side : new Direction[] { Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP }) {
                if (put(cell.relative(side), material, false)) return true;
            }
            return false;
        }
        InventoryService inventory = ClientServices.require(InventoryService.class);
        int slot = inventory.findHotbar(material);
        if (slot < 0 || !fighter.facing(hit.getLocation()) || !inventory.select(owner, priority, slot, false, true)) return false;
        return WorldActions.use(mc, hit);
    }

    public void release() {
        ClientServices.require(InventoryService.class).release(owner);
        fighter.release();
    }
}
