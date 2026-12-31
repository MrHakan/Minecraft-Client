package me.mrhakan.agalarhack.services.nav;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.services.BlockDigging;
import me.mrhakan.agalarhack.services.Gaze;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;
import me.mrhakan.agalarhack.services.RotationService;
import me.mrhakan.agalarhack.services.WorldActions;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Looking, digging, placing and opening, each only at what the player's own eyes can see. Nothing is
 * clicked until the view has actually turned to it.
 */
final class Hands {
    enum Dig {
        WORKING,
        /** Something that must not be broken is in front of it. */
        BLOCKED
    }

    private static final double[] SPREAD = { 0, 0.35, -0.35 };
    /** How far from its middle a block is looked at, as a share of its size. Nobody hits the exact middle every time. */
    private static final double ASIDE = 0.22;
    /** Ticks it takes to get going at something new once it is in the crosshair, at the least, and how many more it can be. */
    private static final int START = 1, SLOWER = 3;

    private final Minecraft mc;
    private final RotationService rotations;
    private final Toolbelt tools;
    private boolean digging;
    /** True once something has asked for the view this tick. */
    private boolean looking;
    private java.util.function.Consumer<BlockPos> placed = pos -> { };
    private boolean natural = true;
    private final java.util.SplittableRandom chance = new java.util.SplittableRandom();
    /** What is being looked at to be dug, the point on it, how long until the first blow, and when the last one was. */
    private BlockPos eyed;
    private Vec3 spot;
    private int until, struck = -100;

    Hands(Minecraft mc, RotationService rotations, Toolbelt tools) {
        this.mc = mc;
        this.rotations = rotations;
        this.tools = tools;
    }

    void placed(java.util.function.Consumer<BlockPos> placed) { this.placed = this.placed.andThen(placed); }
    void beginTick() { looking = false; }
    /** Whether to work the way a person does, or as quickly as the game allows. */
    void natural(boolean natural) { this.natural = natural; }
    boolean natural() { return natural; }
    boolean looking() { return looking; }

    static float yaw(double dx, double dz) { return (float) Math.toDegrees(Math.atan2(-dx, dz)); }

    /** @param slack how far off, in degrees, does as well */
    void look(float yaw, float pitch, float slack, Gaze.Pace pace) {
        looking = true;
        rotations.turnTo(Toolbelt.OWNER, Toolbelt.PRIORITY, yaw, pitch, slack, pace);
    }

    /** Keeps the view where it is. */
    private void stare() { look(mc.player.getYRot(), mc.player.getXRot(), 1, Gaze.Pace.CALM); }

    /**
     * Turns to a point and leaves the view alone once the crosshair is on what it is about. Until then nothing is near
     * enough: of a block in a corner there may be no more to see than a sliver, and right beside that is beside it.
     */
    private void lookAt(Vec3 point, boolean on) {
        if (natural && on && rotations.resting()) { stare(); return; }
        float slack = natural ? 0.3F : 1;
        Vec3 way = point.subtract(mc.player.getEyePosition());
        double flat = Math.hypot(way.x, way.z);
        // Straight down has no direction to face, so the one faced already is kept.
        float yaw = flat < 0.05 ? mc.player.getYRot() : yaw(way.x, way.z);
        look(yaw, (float) -Math.toDegrees(Math.atan2(way.y, flat)), slack, pace);
    }

    double reach() { return mc.player.blockInteractionRange(); }

    private BlockHitResult ray(Vec3 to) {
        HitResult hit = mc.level.clip(new ClipContext(mc.player.getEyePosition(), to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
        return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block : null;
    }

    /** What the crosshair is on. */
    private BlockHitResult crosshair() {
        return ray(mc.player.getEyePosition().add(mc.player.getViewVector(1).scale(reach())));
    }

    /** A point on a block that can be seen from here and is in reach, or null. */
    Vec3 visible(BlockPos pos) {
        // By the shape it has, not by the cell it is in: a shut door is a thin sheet along one side of its own.
        var shape = mc.level.getBlockState(pos).getShape(mc.level, pos);
        AABB box = (shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds()).move(pos);
        Vec3 middle = box.getCenter(), size = new Vec3(box.getXsize(), box.getYsize(), box.getZsize()), eye = mc.player.getEyePosition();
        if (sees(pos, middle)) return middle;
        Vec3 best = null;
        for (Direction face : Direction.values()) {
            Vec3 out = Vec3.atLowerCornerOf(face.getUnitVec3i()), surface = middle.add(out.multiply(size).scale(0.499));
            if (eye.subtract(surface).dot(out) <= 0) continue;
            for (double a : SPREAD) for (double b : SPREAD) {
                Vec3 point = surface.add(across(face, a, b).multiply(size));
                if (sees(pos, point) && (best == null || point.distanceToSqr(middle) < best.distanceToSqr(middle))) best = point;
            }
        }
        return best;
    }

    private static Vec3 across(Direction face, double a, double b) {
        return switch (face.getAxis()) {
            case X -> new Vec3(0, a, b);
            case Y -> new Vec3(a, 0, b);
            case Z -> new Vec3(a, b, 0);
        };
    }

    private boolean sees(BlockPos pos, Vec3 point) {
        Vec3 eye = mc.player.getEyePosition();
        if (eye.distanceTo(point) > reach()) return false;
        // A little past the point, so that a hit on its surface is not lost to rounding.
        BlockHitResult hit = ray(point.add(point.subtract(eye).normalize().scale(0.05)));
        return hit != null && hit.getBlockPos().equals(pos);
    }

    boolean inReach(BlockPos pos) { return mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) <= reach() - 0.1; }

    /**
     * One tick of digging a block. When something stands in the way that may be broken, that goes
     * first.
     */
    Dig dig(BlockPos pos, LiveTerrain terrain) {
        Vec3 point = visible(pos);
        BlockPos target = pos;
        if (point == null) {
            BlockHitResult first = ray(Vec3.atCenterOf(pos));
            if (first == null || first.getBlockPos().equals(pos)) return Dig.BLOCKED;
            target = first.getBlockPos();
            if ((terrain.at(target.getX(), target.getY(), target.getZ()) & (Terrain.KEEP | Terrain.UNSAFE)) != 0) return Dig.BLOCKED;
            point = first.getLocation();
        }
        BlockState state = mc.level.getBlockState(target);
        BlockHitResult hit = crosshair();
        boolean on = hit != null && hit.getBlockPos().equals(target);
        if (!target.equals(eyed)) {
            eyed = target;
            Vec3 over = natural ? upright(target) : null;
            spot = over != null ? over : natural ? beside(target, point) : point;
            // In the middle of work the button stays down. Starting on something takes a moment.
            until = natural && Math.abs(mc.player.tickCount - struck) > 8 ? START + chance.nextInt(SLOWER + 1) : 0;
        }
        if (spot != point && !sees(target, spot)) spot = point;
        lookAt(spot, on);
        if (!tools.readyToDig(state)) return Dig.WORKING;
        if (!on || until > 0 && until-- > 0) return Dig.WORKING;
        digging = true;
        struck = mc.player.tickCount;
        BlockDigging.dig(mc, target, hit.getDirection());
        return Dig.WORKING;
    }

    /**
     * Where to look at a block straight overhead or underfoot: up or down, without turning round. Its middle may be
     * a little behind one, and nobody spins about for that. Null when it is not that kind of a block.
     */
    private Vec3 upright(BlockPos pos) {
        Vec3 eye = mc.player.getEyePosition(), way = Vec3.atCenterOf(pos).subtract(eye);
        if (Math.hypot(way.x, way.z) > 0.8 || Math.abs(way.y) < 1) return null;
        List<Vec3> hits = new ArrayList<>();
        for (int pitch = 45; pitch <= 90; pitch += 3) {
            double flat = Math.cos(Math.toRadians(pitch)), yaw = Math.toRadians(mc.player.getYRot());
            BlockHitResult hit = ray(eye.add(new Vec3(-Math.sin(yaw) * flat, Math.signum(way.y) * Math.sin(Math.toRadians(pitch)), Math.cos(yaw) * flat).scale(reach())));
            if (hit != null && hit.getBlockPos().equals(pos)) hits.add(hit.getLocation());
        }
        return hits.isEmpty() ? null : hits.get(hits.size() / 2);
    }

    /** A point on a block near the one that can be seen, but not quite it. */
    private Vec3 beside(BlockPos pos, Vec3 point) {
        for (int tries = 0; tries < 4; tries++) {
            Vec3 other = point.add((chance.nextDouble() * 2 - 1) * ASIDE, (chance.nextDouble() * 2 - 1) * ASIDE, (chance.nextDouble() * 2 - 1) * ASIDE);
            if (sees(pos, other)) return other;
        }
        return point;
    }

    /** The click that would put a block in this cell, on a side that can be seen from here. */
    private BlockHitResult placement(BlockPos cell) {
        BlockState there = mc.level.getBlockState(cell);
        if (!there.canBeReplaced()) return null;
        for (Direction side : Direction.values()) {
            BlockPos support = cell.relative(side);
            BlockState state = mc.level.getBlockState(support);
            if (state.canBeReplaced() || state.getCollisionShape(mc.level, support).isEmpty()) continue;
            Direction face = side.getOpposite();
            for (double a : SPREAD) for (double b : SPREAD) {
                Vec3 point = Vec3.atCenterOf(support).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.499)).add(across(face, a, b));
                if (puts(ray(point.add(point.subtract(mc.player.getEyePosition()).normalize().scale(0.05))), cell)) {
                    return new BlockHitResult(point, face, support, false);
                }
            }
        }
        return null;
    }

    /** Whether using a block at this hit would fill the cell. Clicking grass or snow replaces it. */
    private boolean puts(BlockHitResult hit, BlockPos cell) {
        if (hit == null || hit.getLocation().distanceTo(mc.player.getEyePosition()) > reach()) return false;
        BlockPos into = mc.level.getBlockState(hit.getBlockPos()).canBeReplaced() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
        return into.equals(cell);
    }

    enum Place { DONE, WORKING, CANNOT_SEE }

    /** For how long the hand has been at rest with the crosshair beside the only bit of a surface there is to see, and for which cell. */
    private int beside;
    private BlockPos besideWhat;
    private static final int LONG_ENOUGH = 5;

    private Gaze.Pace pace = Gaze.Pace.BRISK;

    /** The same for whoever is burning, and does not take their time to look there. */
    Place placeAtOnce(BlockPos cell) {
        pace = Gaze.Pace.URGENT;
        try { return place(cell); } finally { pace = Gaze.Pace.BRISK; }
    }

    /** One tick of putting a spare block in a cell. */
    Place place(BlockPos cell) {
        BlockHitResult aim = placement(cell);
        if (aim == null) return Place.CANNOT_SEE;
        BlockHitResult hit = crosshair();
        lookAt(aim.getLocation(), puts(hit, cell));
        if (!tools.readyToBuild()) return Place.WORKING;
        if (!cell.equals(besideWhat)) { besideWhat = cell; beside = 0; }
        if (!puts(hit, cell)) {
            // Of a side seen at a slant there may be less to see than the hand is exact. It would wait here for ever; from a little further on there is more.
            // On its way to another bit of it the hand gets the same time again.
            beside = rotations.resting() ? beside + 1 : 0;
            return beside > LONG_ENOUGH ? Place.CANNOT_SEE : Place.WORKING;
        }
        beside = 0;
        // Using a block on a furnace or a door works the furnace or the door, unless one is sneaking.
        if (!Navigator.isNatural(mc.level.getBlockState(hit.getBlockPos()))) {
            PlayerInputOverrides.hold(PlayerInputOverrides.Key.SNEAK);
            if (!mc.player.isShiftKeyDown()) return Place.WORKING;
        }
        WorldActions.use(mc, hit);
        placed.accept(cell);
        return Place.DONE;
    }

    /** One tick of opening a door or gate. */
    void open(BlockPos door) {
        Vec3 point = visible(door);
        if (point == null) return;
        BlockHitResult hit = crosshair();
        lookAt(point, hit != null && hit.getBlockPos().equals(door));
        if (hit != null && hit.getBlockPos().equals(door) && !mc.player.isShiftKeyDown()) WorldActions.use(mc, hit);
    }

    /** Which way the player will be facing when the keys held now are used. */
    float facing() { return rotations.facing(Toolbelt.OWNER); }

    /** How far the view still has to turn to face this way, in degrees. */
    float turn(float yaw) { return Mth.wrapDegrees(yaw - mc.player.getYRot()); }

    void letGo() {
        if (digging) BlockDigging.stop(mc);
        digging = false;
        eyed = null;
        rotations.release(Toolbelt.OWNER);
        tools.putAway();
    }

    void stopDigging() {
        if (digging) BlockDigging.stop(mc);
        digging = false;
    }
}
