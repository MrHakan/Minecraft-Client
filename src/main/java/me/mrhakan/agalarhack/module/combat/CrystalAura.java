package me.mrhakan.agalarhack.module.combat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.MeleeSwing;
import me.mrhakan.agalarhack.services.WorldActions;
import me.mrhakan.agalarhack.services.combat.BlastMath;
import me.mrhakan.agalarhack.services.combat.Detonator;
import me.mrhakan.agalarhack.services.combat.Fighter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Puts end crystals where they hurt the target most and the player least, and hits them.
 *
 * <p>What each would do is worked out beforehand with vanilla's own sums, armour, enchantments and
 * walls included, so a crystal that would cost more than the settings allow is never touched.
 */
public final class CrystalAura extends Module {
    private static final String OWNER = "crystalaura";
    private static final int PRIORITY = 70;

    private final Fighter fighter = new Fighter(this, OWNER, PRIORITY);
    private final Detonator detonator = new Detonator(this, BlastMath.CRYSTAL);
    /** Crystals hit lately and the tick it was done: gone as far as the server is concerned, if not yet here. */
    private final Map<Integer, Integer> hit = new HashMap<>();
    private int tick, placeAgain, breakAgain;

    public CrystalAura() { super("CrystalAura", Category.COMBAT, "Places and breaks end crystals near a target, by how much each would hurt"); }

    @Override public void selfSettings() {
        fighter.settings(8, true);
        addBooleanSetting("place", true, "Place crystals");
        addBooleanSetting("break", true, "Break crystals, including those of others");
        addNumberSetting("placeRange", 4.5, 1, 6, "How far to place, in blocks");
        addNumberSetting("breakRange", 4.5, 1, 6, "How far to hit, in blocks");
        addNumberSetting("wallsRange", 3, 0, 6, "How far to hit a crystal that cannot be seen");
        addNumberSetting("placeDelay", 1, 0, 20, "Ticks between two crystals");
        addNumberSetting("breakDelay", 1, 0, 20, "Ticks between two hits");
        detonator.settings();
        addBooleanSetting("pauseOnUse", true, "Wait while eating or drinking");
        fighter.rotationSetting();
    }

    @Override public void onDisable() { hit.clear(); idle(); }
    @Override public void onDisconnect() { onDisable(); }

    private void idle() {
        setDisplayName(null);
        fighter.release();
        service(InventoryService.class).release(OWNER);
    }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) { idle(); return; }
        tick++;
        hit.values().removeIf(when -> tick - when > 20);
        if (placeAgain > 0) placeAgain--;
        if (breakAgain > 0) breakAgain--;
        List<LivingEntity> targets = fighter.targets(3);
        if (targets.isEmpty() || getBooleanSetting("pauseOnUse", true) && mc.player.isUsingItem()) { idle(); return; }
        AgalarHackClient.TARGET_TRACKER.set(targets.getFirst());
        setDisplayName("CrystalAura [" + targets.getFirst().getName().getString() + "]");
        // The view is one thing and can only be turned to one place: asked for the next crystal's as well, it would never get to this one.
        if (getBooleanSetting("break", true) && breakAgain <= 0 && !breakBest(targets)) return;
        if (getBooleanSetting("place", true) && placeAgain <= 0) placeBest(targets);
    }

    // ---------------------------------------------------------------- breaking

    /** Hits the crystal that does most. False while the view is still on its way there. */
    private boolean breakBest(List<LivingEntity> targets) {
        double range = getNumberSetting("breakRange", 4.5), walls = getNumberSetting("wallsRange", 3);
        Vec3 eye = mc.player.getEyePosition();
        EndCrystal best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (EndCrystal crystal : mc.level.getEntitiesOfClass(EndCrystal.class, mc.player.getBoundingBox().inflate(range + 2))) {
            if (hit.containsKey(crystal.getId()) && tick - hit.get(crystal.getId()) < 5) continue;
            double far = Math.sqrt(crystal.getBoundingBox().distanceToSqr(eye));
            if (far > range || far > walls && !mc.player.hasLineOfSight(crystal)) continue;
            double score = detonator.score(targets, crystal.position(), Set.of());
            if (score > bestScore) { bestScore = score; best = crystal; }
        }
        if (best == null) return true;
        if (!fighter.facing(best.getBoundingBox().getCenter())) return false;
        MeleeSwing.attack(mc, best);
        hit.put(best.getId(), tick);
        breakAgain = (int) Math.round(getNumberSetting("breakDelay", 1));
        return true;
    }

    // ---------------------------------------------------------------- placing

    private void placeBest(List<LivingEntity> targets) {
        InventoryService inventory = service(InventoryService.class);
        boolean offhand = mc.player.getOffhandItem().is(Items.END_CRYSTAL);
        int slot = offhand ? -1 : inventory.findHotbar(stack -> stack.is(Items.END_CRYSTAL));
        if (!offhand && slot < 0) return;
        double range = getNumberSetting("placeRange", 4.5);
        BlockPos best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (BlockPos base : WorldActions.nearest(mc.player.getEyePosition(), range)) {
            if (!holds(base)) continue;
            double score = detonator.score(targets, Vec3.atBottomCenterOf(base.above()), Set.of());
            if (score > bestScore) { bestScore = score; best = base; }
        }
        if (best == null) return;
        Vec3 top = Vec3.atBottomCenterOf(best.above());
        if (!fighter.facing(top)) return;
        if (!offhand && !inventory.select(OWNER, PRIORITY, slot, false, true)) return;
        // From below the top cannot be seen, and any side will do.
        Direction face = mc.player.getEyeY() > best.getY() + 1 ? Direction.UP : WorldActions.faceTowards(best, mc.player.getEyePosition());
        WorldActions.use(mc, new BlockHitResult(face == Direction.UP ? top : Vec3.atCenterOf(best).relative(face, 0.5), face, best, false),
                offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        placeAgain = (int) Math.round(getNumberSetting("placeDelay", 1));
    }

    /** Whether vanilla would let a crystal stand here. One that has been hit already is as good as gone. */
    private boolean holds(BlockPos base) {
        BlockState state = mc.level.getBlockState(base);
        if (!state.is(Blocks.OBSIDIAN) && !state.is(Blocks.BEDROCK) || !mc.level.isEmptyBlock(base.above())) return false;
        BlockPos above = base.above();
        for (Entity entity : mc.level.getEntities(null, new AABB(above.getX(), above.getY(), above.getZ(), above.getX() + 1, above.getY() + 2, above.getZ() + 1))) {
            if (!(entity instanceof EndCrystal) || !hit.containsKey(entity.getId())) return false;
        }
        return true;
    }
}
