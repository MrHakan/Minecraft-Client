package me.mrhakan.agalarhack.services.nav;

import me.mrhakan.agalarhack.services.BlockDigging;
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

    private final Minecraft mc;
    private final RotationService rotations;
    private final Toolbelt tools;
    private boolean digging;
    /** True once something has asked for the view this tick. */
    private boolean looking;
    private java.util.function.Consumer<BlockPos> placed = pos -> { };

    Hands(Minecraft mc, RotationService rotations, Toolbelt tools) {
        this.mc = mc;
        this.rotations = rotations;
        this.tools = tools;
    }

    void placed(java.util.function.Consumer<BlockPos> placed) { this.placed = placed; }
    void beginTick() { looking = false; }
    boolean looking() { return looking; }

    static float yaw(double dx, double dz) { return (float) Math.toDegrees(Math.atan2(-dx, dz)); }

    void look(float yaw, float pitch, float step) {
        looking = true;
        rotations.request(new RotationService.Request(Toolbelt.OWNER, Toolbelt.PRIORITY, RotationService.Mode.CLIENT, yaw, pitch, 360, step, step, false));
    }

    void lookAt(Vec3 point) {
        Vec3 way = point.subtract(mc.player.getEyePosition());
        double flat = Math.hypot(way.x, way.z);
        // Straight down has no direction to face, so the one faced already is kept.
        float yaw = flat < 0.05 ? mc.player.getYRot() : yaw(way.x, way.z);
        look(yaw, (float) -Math.toDegrees(Math.atan2(way.y, flat)), 70);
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
        lookAt(point);
        if (!tools.readyToDig(state)) return Dig.WORKING;
        BlockHitResult hit = crosshair();
        if (hit == null || !hit.getBlockPos().equals(target)) return Dig.WORKING;
        digging = true;
        BlockDigging.dig(mc, target, hit.getDirection());
        return Dig.WORKING;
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

    /** One tick of putting a spare block in a cell. */
    Place place(BlockPos cell) {
        BlockHitResult aim = placement(cell);
        if (aim == null) return Place.CANNOT_SEE;
        lookAt(aim.getLocation());
        if (!tools.readyToBuild()) return Place.WORKING;
        BlockHitResult hit = crosshair();
        if (!puts(hit, cell)) return Place.WORKING;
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
        lookAt(point);
        BlockHitResult hit = crosshair();
        if (hit != null && hit.getBlockPos().equals(door) && !mc.player.isShiftKeyDown()) WorldActions.use(mc, hit);
    }

    /** How far the view still has to turn to face this way, in degrees. */
    float turn(float yaw) { return Mth.wrapDegrees(yaw - mc.player.getYRot()); }

    void letGo() {
        if (digging) BlockDigging.stop(mc);
        digging = false;
        rotations.release(Toolbelt.OWNER);
        tools.putAway();
    }

    void stopDigging() {
        if (digging) BlockDigging.stop(mc);
        digging = false;
    }
}
