package me.mrhakan.agalarhack.services;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import me.mrhakan.agalarhack.services.nav.Goal;
import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * AutoGrind's travelling: one journey at a time with {@link Navigator}, the gathering it hands to
 * {@link Harvester}, and the pause message a task shows when either cannot go on.
 *
 * <p>A task asks for the same place every tick until it is there. Only a new place starts a new
 * journey, and one that ended short is not simply started again.
 */
final class GrindTravel {
    /** How far something may wander before the way to it is worked out again. */
    private static final double WANDER = 3;
    private static final int TRIES = 4;
    /** Of something not needed yet, this much is enough to stop picking it up along the way. */
    private static final int PLENTY = 16;

    private final GrindExecutor g;
    private BlockPos target;
    private boolean unseen;
    private int tries;
    private String problem;

    GrindTravel(GrindExecutor g) { this.g = g; }

    /** Onto one exact block. */
    boolean moveTo(BlockPos to) { return travel(to, 0, () -> Goal.at(to.getX(), to.getY(), to.getZ())); }

    /** To where a block can be seen and touched from, or an empty cell built into. */
    boolean moveNear(BlockPos to) {
        // Chunks far from here have nothing known about them yet. Head for the column and look again there.
        if (target != null && unseen && g.loaded(to)) cancelMovement();
        return travel(to, WANDER, () -> {
            unseen = !g.loaded(to);
            return unseen ? Goal.column(to.getX(), to.getZ()) : g.navigator.within(to, tries);
        });
    }

    /**
     * Out of a cell that something is to be put into. Near it one is already, so {@link #moveNear} does nothing for somebody who stands in the next one with a shoulder in
     * this one.
     */
    boolean stepOutOf(BlockPos cell) {
        return travel(cell, 0, () -> {
            Goal clear = g.navigator.clearOf(cell);
            return clear != null ? clear : g.navigator.within(cell, tries);
        });
    }

    /** To where a table or a chest can be used from without swimming. False as well when there is no such place. */
    boolean moveToUse(BlockPos station) {
        if (!g.loaded(station)) return moveNear(station);
        if (target != null && unseen) cancelMovement();
        return travel(station, WANDER, () -> g.navigator.ashoreWithin(station, tries));
    }

    /** Right up to something, for picking it up or hitting it: closer than a block needs to be to be touched. */
    boolean moveBeside(BlockPos to, int radius) {
        return travel(to, radius > 1 ? WANDER : 0, () ->
                // Near enough and still not there means something stands between. Closer, then.
                !g.loaded(to) ? Goal.column(to.getX(), to.getZ()) : radius > tries ? Goal.near(to.getX(), to.getY(), to.getZ(), radius - tries) : Goal.lying(to.getX(), to.getY(), to.getZ()));
    }

    /** Towards a column wherever its ground turns out to be, for looking around rather than reaching a block. */
    boolean moveToColumn(int x, int z) { return travel(new BlockPos(x, 0, z), 0, () -> Goal.column(x, z)); }

    private boolean travel(BlockPos to, double wander, Supplier<Goal> where) {
        problem = null;
        if (!g.autoTravel) return false;
        g.rotations.release(GrindExecutor.OWNER);
        g.inventory.release(GrindExecutor.OWNER);
        if (g.navigator.active() && !g.navigator.owns(GrindExecutor.OWNER)) {
            target = null;
            problem = "Another journey is under way; let it finish or .goto stop, then .grind resume.";
            return false;
        }
        boolean same = target != null && target.distSqr(to) <= wander * wander;
        if (same && g.navigator.active()) return true;
        if (same && g.navigator.owns(GrindExecutor.OWNER)) {
            if (g.navigator.state() == Navigator.State.FAILED) {
                problem = "Could not get to " + GrindExecutor.coordinates(to) + ": " + g.navigator.problem() + "; clear the way, then .grind resume.";
                cancelMovement();
                return false;
            }
            // Arrived, and the task still asks: it is not where it needs to be. Once more, and then the player's help.
            if (!to.equals(target)) tries = 0;
            if (++tries >= TRIES) {
                problem = "Got to " + GrindExecutor.coordinates(to) + " and still could not reach it; clear the way, then .grind resume.";
                cancelMovement();
                return false;
            }
        } else tries = 0;
        Goal goal = where.get();
        if (goal == null) {
            cancelMovement();
            problem = "There is nowhere dry to stand at " + GrindExecutor.coordinates(to) + "; make a place, then .grind resume.";
            return false;
        }
        target = to.immutable();
        return g.navigator.go(GrindExecutor.OWNER, goal);
    }

    String movementProblem(String fallback) { return problem == null ? fallback : problem; }

    /**
     * Stops here, because what one was going to is in reach. Not in the middle of a jump: from up there one sees what is out of sight again once the feet are down, and
     * whoever stopped for it would set off once more, jump, and stop, for ever. True once it has stopped.
     */
    boolean stopHere() {
        var player = g.client.player;
        if (g.navigator.active() && g.navigator.owns(GrindExecutor.OWNER) && !player.onGround() && !player.isInWater() && !player.onClimbable()) return false;
        cancelMovement();
        return true;
    }

    void cancelMovement() {
        if (target != null) g.navigator.cancel(GrindExecutor.OWNER);
        target = null;
        unseen = false;
        tries = 0;
    }

    /** Has the harvester bring in a resource. False when something else has the wheel. */
    boolean gather(String resource, int goal) {
        problem = null;
        if (g.harvester.owns(GrindExecutor.OWNER)) return true;
        if (g.harvester.problem() != null && resource.equals(gathering)) {
            problem = "Stopped gathering " + resource + ": " + g.harvester.problem() + "; .grind resume to go on.";
            gathering = null;
            return false;
        }
        cancelMovement();
        if (g.navigator.active() || g.harvester.active()) {
            problem = "Another journey is under way; let it finish or .goto stop, then .grind resume.";
            return false;
        }
        g.rotations.release(GrindExecutor.OWNER);
        g.inventory.release(GrindExecutor.OWNER);
        gathering = resource;
        if (!g.harvester.start(GrindExecutor.OWNER, state -> GrindExecutor.isSource(resource, state), stack -> GrindItems.countStack(stack, resource) > 0, 0)) return false;
        g.harvester.needing(() -> goal - g.items.count(resource));
        Set<String> later = g.wantedLater();
        g.harvester.alsoTake(state -> later.stream().anyMatch(item -> GrindExecutor.isSource(item, state) && g.items.count(item) < PLENTY),
                stack -> later.stream().anyMatch(item -> GrindItems.countStack(stack, item) > 0));
        return true;
    }

    /** Has these blocks removed. True once that is done or given up on. */
    boolean clear(List<BlockPos> blocks) {
        if (g.harvester.owns(GrindExecutor.OWNER)) return false;
        if (clearing) { clearing = false; return true; }
        cancelAutomation();
        clearing = g.harvester.clear(GrindExecutor.OWNER, blocks);
        return !clearing;
    }
    private boolean clearing;

    private String gathering;

    void cancelGathering() {
        gathering = null;
        clearing = false;
        g.harvester.cancel(GrindExecutor.OWNER);
    }

    void cancelAutomation() {
        cancelGathering();
        cancelMovement();
    }
}
