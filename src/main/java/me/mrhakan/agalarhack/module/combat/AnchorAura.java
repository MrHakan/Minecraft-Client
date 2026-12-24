package me.mrhakan.agalarhack.module.combat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.WorldActions;
import me.mrhakan.agalarhack.services.combat.BlastMath;
import me.mrhakan.agalarhack.services.combat.Detonator;
import me.mrhakan.agalarhack.services.combat.Fighter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Places respawn anchors next to a target, charges them, and sets them off. Everywhere but in the Nether, where they work. */
public final class AnchorAura extends Module {
    private static final String OWNER = "anchoraura";
    private static final int PRIORITY = 68;

    private final Fighter fighter = new Fighter(this, OWNER, PRIORITY);
    private final Detonator detonator = new Detonator(this, BlastMath.ANCHOR);
    /** Anchors just clicked, until the server has had time to answer. */
    private final Map<BlockPos, Integer> waiting = new HashMap<>();
    private int tick, again;

    public AnchorAura() { super("AnchorAura", Category.COMBAT, "Places, charges and blows up respawn anchors next to a target, outside the Nether"); }

    @Override public void selfSettings() {
        fighter.settings(7, true);
        addNumberSetting("range", 4.5, 1, 6, "How far to reach, in blocks");
        addNumberSetting("delay", 2, 0, 20, "Ticks between two clicks");
        detonator.settings();
        addBooleanSetting("pauseOnUse", true, "Wait while eating or drinking");
        fighter.rotationSetting();
    }

    @Override public void onDisable() { waiting.clear(); idle(); }
    @Override public void onDisconnect() { onDisable(); }

    private void idle() {
        setDisplayName(null);
        fighter.release();
        service(InventoryService.class).release(OWNER);
    }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null || mc.level.dimension() == Level.NETHER) { idle(); return; }
        tick++;
        waiting.values().removeIf(when -> tick - when > 8);
        if (again > 0) again--;
        List<LivingEntity> targets = fighter.targets(3);
        if (targets.isEmpty() || getBooleanSetting("pauseOnUse", true) && mc.player.isUsingItem()) { idle(); return; }
        AgalarHackClient.TARGET_TRACKER.set(targets.getFirst());
        setDisplayName("AnchorAura [" + targets.getFirst().getName().getString() + "]");
        if (again > 0) return;

        // Whatever stands already comes first, the charged ones before the empty ones.
        BlockPos anchor = null, spot = null;
        double anchorScore = Double.NEGATIVE_INFINITY, spotScore = Double.NEGATIVE_INFINITY;
        for (BlockPos pos : WorldActions.nearest(mc.player.getEyePosition(), getNumberSetting("range", 4.5))) {
            BlockState state = mc.level.getBlockState(pos);
            boolean stands = state.is(Blocks.RESPAWN_ANCHOR);
            if (waiting.containsKey(pos) || !stands && (!state.canBeReplaced() || anchor != null || !free(pos) || WorldActions.against(mc.level, pos) == null)) continue;
            double score = detonator.score(targets, Vec3.atCenterOf(pos), Set.of(pos));
            if (stands && score > Double.NEGATIVE_INFINITY && state.getValue(RespawnAnchorBlock.CHARGE) > 0) score += 100;
            if (stands && score > anchorScore) { anchorScore = score; anchor = pos; }
            else if (!stands && score > spotScore) { spotScore = score; spot = pos; }
        }
        if (anchor != null) setOff(anchor); else if (spot != null) place(spot);
    }

    private boolean free(BlockPos pos) { return mc.level.getEntities(null, new AABB(pos)).stream().noneMatch(entity -> entity.blocksBuilding); }

    private void place(BlockPos pos) {
        BlockHitResult against = WorldActions.against(mc.level, pos);
        if (hotbar(Items.GLOWSTONE) >= 0 && take(hotbar(Items.RESPAWN_ANCHOR), against.getLocation()) && WorldActions.use(mc, against)) spent();
    }

    private void setOff(BlockPos pos) {
        boolean charged = mc.level.getBlockState(pos).getValue(RespawnAnchorBlock.CHARGE) > 0;
        Direction face = WorldActions.faceTowards(pos, mc.player.getEyePosition());
        Vec3 point = Vec3.atCenterOf(pos).relative(face, 0.5);
        int slot = charged ? service(InventoryService.class).selectedSlot() : hotbar(Items.GLOWSTONE);
        // More glowstone would only charge it further, so anything else is held to set it off.
        for (int other = 0; charged && other < 9 && service(InventoryService.class).stackAt(slot).is(Items.GLOWSTONE); other++) slot = other;
        if (!take(slot, point)) return;
        if (WorldActions.use(mc, new BlockHitResult(point, face, pos, false)) && charged) waiting.put(pos.immutable(), tick);
        spent();
    }

    private int hotbar(net.minecraft.world.item.Item item) { return service(InventoryService.class).findHotbar(stack -> stack.is(item)); }

    private boolean take(int slot, Vec3 point) { return slot >= 0 && fighter.facing(point) && service(InventoryService.class).select(OWNER, PRIORITY, slot, false, true); }

    private void spent() { again = (int) Math.round(getNumberSetting("delay", 2)); }
}
