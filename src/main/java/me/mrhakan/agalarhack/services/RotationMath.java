package me.mrhakan.agalarhack.services;

public final class RotationMath {
    private RotationMath() { }
    /**
     * How far apart two views are, in degrees. Not the difference of their yaws: looking down at one's feet, ten
     * degrees of yaw are hardly a movement at all.
     */
    public static double apart(double yaw, double pitch, double otherYaw, double otherPitch) {
        double a = Math.toRadians(pitch), b = Math.toRadians(otherPitch), turn = Math.toRadians(otherYaw - yaw);
        return Math.toDegrees(Math.acos(Math.clamp(Math.sin(a) * Math.sin(b) + Math.cos(a) * Math.cos(b) * Math.cos(turn), -1, 1)));
    }
    public static float stepYaw(float current, float target, float maximum) {
        if (!Float.isFinite(current) || !Float.isFinite(target) || !Float.isFinite(maximum)) return current;
        double delta = TargetSelection.wrapDegrees(target - current);
        return current + (float) Math.max(-Math.max(0, maximum), Math.min(Math.max(0, maximum), delta));
    }
    public static float stepPitch(float current, float target, float maximum) {
        if (!Float.isFinite(current) || !Float.isFinite(target) || !Float.isFinite(maximum)) return current;
        target = Math.max(-90, Math.min(90, target));
        return Math.max(-90, Math.min(90, current + Math.max(-Math.max(0, maximum), Math.min(Math.max(0, maximum), target - current))));
    }
}
