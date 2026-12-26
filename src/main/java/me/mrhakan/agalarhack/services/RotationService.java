package me.mrhakan.agalarhack.services;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** One winner per tick. Requests expire unless renewed; no fabricated server rotations.
 * Client and Smooth use vanilla player rotation, and so does Natural, which turns the view the way
 * {@link Gaze} says a hand does. Silent mode is deliberately not exposed until a verified
 * movement-packet integration can preserve camera and interaction ordering.
 */
public final class RotationService {
    public enum Mode { NONE, CLIENT, SMOOTH, NATURAL }
    /** @param slack with {@link Mode#NATURAL}, how far off is near enough to leave the view where it is */
    public record Request(String owner, int priority, Mode mode, float yaw, float pitch,
                          float speed, float maxYawStep, float maxPitchStep, boolean returnRotation, float slack, Gaze.Pace pace) {
        public Request(String owner, int priority, Mode mode, float yaw, float pitch, float speed, float maxYawStep, float maxPitchStep, boolean returnRotation) {
            this(owner, priority, mode, yaw, pitch, speed, maxYawStep, maxPitchStep, returnRotation, 0, Gaze.Pace.CALM);
        }
        /** Look there the way a person would, and leave it at that: a view never springs back by itself. */
        public static Request natural(String owner, int priority, float yaw, float pitch, float slack, Gaze.Pace pace) {
            return new Request(owner, priority, Mode.NATURAL, yaw, pitch, 360, 180, 180, false, slack, pace);
        }
        public Request {
            if (owner == null || owner.isBlank() || mode == null || !Float.isFinite(yaw) || !Float.isFinite(pitch)
                    || !Float.isFinite(speed) || speed <= 0 || !Float.isFinite(maxYawStep) || maxYawStep <= 0
                    || !Float.isFinite(maxPitchStep) || maxPitchStep <= 0 || !Float.isFinite(slack) || slack < 0 || pace == null) throw new IllegalArgumentException("Invalid rotation request");
        }
    }
    private final Minecraft mc;
    private Request pending, active;
    private LocalPlayer captured;
    private float originalYaw, originalPitch, appliedYaw, appliedPitch;
    /** One hand for all of them. Whoever asks next goes on from the movement the last one was in. */
    private final Gaze gaze = new Gaze(System.nanoTime());
    private java.util.function.BooleanSupplier natural = () -> true;
    public RotationService(Minecraft mc) { this.mc = mc; }
    /** Whether what works by itself is to turn the view the way a person does. Asked again every time. */
    public void natural(java.util.function.BooleanSupplier natural) { this.natural = natural; }
    /**
     * For what works by itself: look there, as naturally as the player wants it. Asked for every tick until the view
     * is there, which takes a moment. Whoever clicks has to look whether it is.
     */
    public void turnTo(String owner, int priority, float yaw, float pitch, float slack, Gaze.Pace pace) { turnTo(owner, priority, yaw, pitch, slack, pace, false); }

    /** @param giveBack whether a view that was turned at once goes back at once as well. A person's stays where the work left it */
    public void turnTo(String owner, int priority, float yaw, float pitch, float slack, Gaze.Pace pace, boolean giveBack) {
        if (natural.getAsBoolean()) { request(Request.natural(owner, priority, yaw, pitch, slack, pace)); return; }
        float step = switch (pace) { case CALM -> 30; case BRISK -> 70; case URGENT -> 180; };
        request(new Request(owner, priority, Mode.CLIENT, yaw, pitch, 360, step, step, giveBack));
    }
    public void request(Request request) {
        // Whoever has to wait for an open screen must not keep the one who does not from being heard.
        if (!OpenScreens.lets(mc, request.owner())) return;
        if (request.mode() == Mode.NONE) { release(request.owner()); return; }
        if (pending == null || request.priority() > pending.priority() || pending.owner().equals(request.owner())) pending = request;
    }
    public void resolve() {
        Request next = pending; pending = null;
        if (next == null || mc.player == null || mc.level == null || !mc.player.isAlive() || !OpenScreens.lets(mc, next.owner())) { reset(); return; }
        if (captured != mc.player || active == null || !active.owner().equals(next.owner())) {
            reset(); captured = mc.player;
            originalYaw = captured.getYRot(); originalPitch = captured.getXRot();
        }
        active = next;
        if (next.mode() == Mode.NATURAL) {
            Gaze.View view = gaze.step(captured.getYRot(), captured.getXRot(), want(next));
            appliedYaw = view.yaw(); appliedPitch = view.pitch();
        } else {
            float speed = next.mode() == Mode.SMOOTH ? next.speed() / 20f : 360f;
            appliedYaw = RotationMath.stepYaw(captured.getYRot(), next.yaw(), Math.min(speed, next.maxYawStep()));
            appliedPitch = RotationMath.stepPitch(captured.getXRot(), next.pitch(), Math.min(speed, next.maxPitchStep()));
        }
        captured.setYRot(appliedYaw); captured.setXRot(appliedPitch);
    }
    private static Gaze.Want want(Request request) { return new Gaze.Want(request.yaw(), request.pitch(), request.slack(), request.pace()); }

    /**
     * Which way the player is going to face when the keys asked for now are used, if this owner gets the view it
     * has asked for this tick. That is a tick from now, and keys chosen for the way they face now would lead astray.
     */
    public float facing(String owner) {
        if (mc.player == null) return 0;
        float yaw = mc.player.getYRot();
        if (pending == null || !pending.owner().equals(owner)) return yaw;
        if (pending.mode() == Mode.NATURAL) return gaze.peek(yaw, mc.player.getXRot(), want(pending)).yaw();
        return RotationMath.stepYaw(yaw, pending.yaw(), Math.min(pending.mode() == Mode.SMOOTH ? pending.speed() / 20f : 360f, pending.maxYawStep()));
    }
    /** Whether the hand has come to rest, rather than being in the middle of a turn. */
    public boolean resting() { return gaze.resting(); }
    public void release(String owner) {
        if (pending != null && pending.owner().equals(owner)) pending = null;
        if (active != null && active.owner().equals(owner)) reset();
    }
    public void reset() {
        if (captured != null && active != null && active.returnRotation()
                && Math.abs(TargetSelection.wrapDegrees(captured.getYRot() - appliedYaw)) < 0.001
                && Math.abs(captured.getXRot() - appliedPitch) < 0.001) {
            captured.setYRot(originalYaw); captured.setXRot(originalPitch);
        }
        captured = null; active = null;
    }
    public void clear() { pending = null; reset(); }
}
