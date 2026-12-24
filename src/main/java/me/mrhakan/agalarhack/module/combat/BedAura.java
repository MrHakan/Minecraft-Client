package me.mrhakan.agalarhack.module.combat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.RotationService;
import me.mrhakan.agalarhack.services.WorldActions;
import me.mrhakan.agalarhack.services.combat.BlastMath;
import me.mrhakan.agalarhack.services.combat.Detonator;
import me.mrhakan.agalarhack.services.combat.Fighter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Places beds next to a target and lies down in them, which in the Nether and the End is an explosion.
 *
 * <p>A bed points the way the player looks, so unlike the others this one always turns the view.
 */
public final class BedAura extends Module {
    private static final String OWNER = "bedaura";
    private static final int PRIORITY = 66;

    private final Fighter fighter = new Fighter(this, OWNER, PRIORITY);
    private final Detonator detonator = new Detonator(this, BlastMath.BED);
    private final Map<BlockPos, Integer> waiting = new HashMap<>();
    private int tick, again;

    public BedAura() { super("BedAura", Category.COMBAT, "Places beds next to a target and blows them up, in the Nether and the End"); }

    @Override public void selfSettings() {
        fighter.settings(7, true);
        addNumberSetting("range", 4.5, 1, 6, "How far to reach, in blocks");
        addNumberSetting("delay", 4, 0, 20, "Ticks between two clicks");
        detonator.settings();
        addBooleanSetting("pauseOnUse", true, "Wait while eating or drinking");
    }

    @Override public void onDisable() { waiting.clear(); idle(); }
    @Override public void onDisconnect() { onDisable(); }

    private void idle() {
        setDisplayName(null);
        fighter.release();
        service(InventoryService.class).release(OWNER);
    }

    /** Where to put the foot of a bed and which way it has to point. */
    private record Spot(BlockPos foot, Direction way) { }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null || mc.level.dimension() == Level.OVERWORLD) { idle(); return; }
        tick++;
        waiting.values().removeIf(when -> tick - when > 8);
        if (again > 0) again--;
        List<LivingEntity> targets = fighter.targets(3);
        if (targets.isEmpty() || getBooleanSetting("pauseOnUse", true) && mc.player.isUsingItem()) { idle(); return; }
        AgalarHackClient.TARGET_TRACKER.set(targets.getFirst());
        setDisplayName("BedAura [" + targets.getFirst().getName().getString() + "]");
        if (again > 0) return;

        BlockPos bed = null;
        Spot spot = null;
        double bedScore = Double.NEGATIVE_INFINITY, spotScore = Double.NEGATIVE_INFINITY;
        for (BlockPos pos : WorldActions.nearest(mc.player.getEyePosition(), getNumberSetting("range", 4.5))) {
            BlockState state = mc.level.getBlockState(pos);
            if (state.getBlock() instanceof BedBlock) {
                Direction way = state.getValue(BedBlock.FACING);
                BlockPos head = state.getValue(BedBlock.PART) == BedPart.HEAD ? pos : pos.relative(way);
                if (waiting.containsKey(head)) continue;
                double score = detonator.score(targets, Vec3.atCenterOf(head), Set.of(head, head.relative(way.getOpposite())));
                if (score > bedScore) { bedScore = score; bed = pos; }
                continue;
            }
            if (bed != null || !open(pos) || WorldActions.against(mc.level, pos) == null) continue;
            for (Direction way : Direction.Plane.HORIZONTAL) {
                BlockPos head = pos.relative(way);
                if (!open(head)) continue;
                double score = detonator.score(targets, Vec3.atCenterOf(head), Set.of(pos, head));
                if (score > spotScore) { spotScore = score; spot = new Spot(pos, way); }
            }
        }
        if (bed != null) setOff(bed); else if (spot != null) place(spot);
    }

    private boolean open(BlockPos pos) {
        return mc.level.getBlockState(pos).canBeReplaced() && mc.level.getEntities(null, new AABB(pos)).stream().noneMatch(entity -> entity.blocksBuilding);
    }

    private void place(Spot spot) {
        InventoryService inventory = service(InventoryService.class);
        int slot = inventory.findHotbar(stack -> stack.getItem() instanceof BlockItem item && item.getBlock() instanceof BedBlock);
        BlockHitResult against = WorldActions.against(mc.level, spot.foot());
        double up = against.getLocation().y - mc.player.getEyeY(), across = Math.max(0.5, Math.hypot(against.getLocation().x - mc.player.getX(), against.getLocation().z - mc.player.getZ()));
        float pitch = (float) -Math.toDegrees(Math.atan2(up, across));
        if (slot < 0 || !fighter.turned(spot.way().toYRot(), pitch, RotationService.Mode.CLIENT) || !inventory.select(OWNER, PRIORITY, slot, false, true)) return;
        if (WorldActions.use(mc, against)) again = (int) Math.round(getNumberSetting("delay", 4));
    }

    private void setOff(BlockPos pos) {
        Direction face = WorldActions.faceTowards(pos, mc.player.getEyePosition());
        BlockState state = mc.level.getBlockState(pos);
        WorldActions.use(mc, new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
        waiting.put(state.getValue(BedBlock.PART) == BedPart.HEAD ? pos.immutable() : pos.relative(state.getValue(BedBlock.FACING)), tick);
        again = (int) Math.round(getNumberSetting("delay", 4));
    }
}
