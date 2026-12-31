package me.mrhakan.agalarhack.services;

import java.util.Locale;
import me.mrhakan.agalarhack.AgalarHackClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What AutoGrind does about dying: gets up again, goes back for what it dropped, and carries on from
 * there with a fresh plan.
 *
 * <p>Dropped things last five minutes once their chunk is loaded, so it goes straight back. It gives up on
 * them when they are in another dimension or further than it could get in that time, and on the whole
 * run when it keeps dying.
 */
final class GrindRevival {
    private static final int MOST_DEATHS = 4;
    private static final double TOO_FAR = 900, DROPPED = 12;
    /** Ticks on the death screen, ticks without a drop in sight before leaving, and the most to spend on it all. */
    private static final int LIE_DOWN = 20, NOTHING_LEFT = 40, GIVE_UP = 20 * 60 * 5;

    private enum Stage { NONE, DEAD, CROSSING, FETCHING }

    private final GrindExecutor g;
    private Stage stage = Stage.NONE;
    private BlockPos where;
    private net.minecraft.resources.ResourceKey<Level> dimension;
    private int deaths, waited, empty;
    /** Through the portal, back to where it happened. */
    private TaskRunner.Task crossing;
    /** Whether anything has been picked up again since. */
    private boolean carrying;

    GrindRevival(GrindExecutor g) { this.g = g; }

    boolean active() { return stage != Stage.NONE; }
    int deaths() { return deaths; }
    String doing() { return stage == Stage.DEAD ? "getting up again" : stage == Stage.CROSSING ? "going back through the portal for what was dropped" : "fetching what was dropped at " + GrindExecutor.coordinates(where); }

    void reset() { stage = Stage.NONE; deaths = 0; }

    /** Takes over if the player has just died in the middle of a run. */
    boolean begin() {
        var player = g.client.player;
        if (active() || player == null || g.client.level == null || player.isAlive() || g.client.level != g.ownerLevel() || !g.runnerActive() || g.held()) return false;
        return again();
    }

    /** Once more, wherever that was. On the way back it may have been in another dimension than the run was last in. */
    private boolean again() {
        var player = g.client.player;
        if (deaths >= MOST_DEATHS) {
            say("Died " + (deaths + 1) + " times. That is enough; AutoGrind has stopped.");
            return false;
        }
        deaths++;
        // Killed on the way there with nothing on, there is nothing here. It still lies where it did.
        if (stage == Stage.NONE || carrying) {
            where = player.blockPosition().immutable();
            dimension = g.client.level.dimension();
        }
        carrying = false;
        stage = Stage.DEAD;
        waited = 0;
        g.guard.reset();
        g.travel.cancelAutomation();
        g.rotations.release(GrindExecutor.OWNER);
        g.inventory.release(GrindExecutor.OWNER);
        return true;
    }

    /** @return true while there is still something to do before the run goes on */
    boolean tick() {
        if (!active()) return false;
        var player = g.client.player;
        if (player == null || g.client.level == null) return true;
        if (stage == Stage.DEAD) {
            if (!player.isAlive()) {
                // AutoRespawn may be on as well. One request is enough, and a lost one is made again.
                if (++waited % (LIE_DOWN * 5) == LIE_DOWN) player.respawn();
                return true;
            }
            if (OpenScreens.paused(g.client)) return true;
            stage = Stage.FETCHING;
            waited = empty = 0;
            boolean carried = !player.getInventory().isEmpty();
            // What is dropped keeps for as long as nobody is near, so there is time to go through the portal.
            crossing = carried || !g.autoTravel || g.client.level.dimension() == dimension ? null : g.wayInto(dimension, where, TOO_FAR);
            if (crossing != null) {
                say("Died. Going back through the portal for what was dropped.");
                stage = Stage.CROSSING;
                return true;
            }
            double far = Math.sqrt(player.blockPosition().distSqr(where));
            if (carried || g.client.level.dimension() != dimension || far > TOO_FAR || !g.autoTravel) {
                say(carried ? "Died, and kept everything. Carrying on." : "Died. What was dropped is out of reach; starting over with what there is.");
                return finish();
            }
            say(String.format(Locale.ROOT, "Died. Going back %.0f blocks for what was dropped.", far));
        }
        if (!player.isAlive()) {
            if (crossing != null) { crossing.cancel(); crossing = null; }
            if (again()) return true;
            g.stop();
            return false;
        }
        carrying |= !player.getInventory().isEmpty();
        if (stage == Stage.CROSSING) {
            if (crossing.satisfied()) { stage = Stage.FETCHING; waited = empty = 0; crossing = null; return true; }
            if (g.guard.tick()) return true;
            crossing.tick();
            if (crossing.blockedReason() != null || ++waited > GIVE_UP) { crossing.cancel(); return finish(); }
            return true;
        }
        // Whatever it is spent on. What lies there does not wait for a fight to end either.
        if (++waited > GIVE_UP) return finish();
        if (g.guard.tick()) return true;
        BlockPos next = nearestDrop();
        if (next != null) empty = 0;
        else if (player.blockPosition().closerThan(where, 3)) { if (++empty > NOTHING_LEFT) return finish(); return true; }
        if (!g.travel.moveBeside(next == null ? where : next, 1)) return finish();
        return true;
    }

    private BlockPos nearestDrop() {
        BlockPos best = null;
        double nearest = Double.MAX_VALUE;
        for (var entity : g.client.level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity item) || !item.isAlive() || item.position().distanceTo(Vec3.atCenterOf(where)) > DROPPED) continue;
            double far = item.distanceToSqr(g.client.player);
            if (far < nearest) { nearest = far; best = item.blockPosition(); }
        }
        return best;
    }

    private boolean finish() {
        stage = Stage.NONE;
        g.travel.cancelMovement();
        g.planAgain();
        return false;
    }

    private static void say(String what) {
        AgalarHackClient.LOGGER.info("AutoGrind: {}", what);
        ClientServices.registry().find(NotificationService.class).ifPresent(notes -> notes.publish(NotificationService.Type.INFO, what));
    }
}
