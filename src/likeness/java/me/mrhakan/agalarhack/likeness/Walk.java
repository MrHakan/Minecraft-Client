package me.mrhakan.agalarhack.likeness;

import java.util.ArrayList;
import java.util.List;

/** Somebody walking about, tick by tick. Recordings of people and of the navigator are brought into this form and then measured by the same code. */
public final class Walk {
    /**
     * @param free    whether nothing but walking was going on: no screen open, neither mouse button held, and dry
     * @param forward whether the key for forward was held
     */
    public record Tick(double x, double y, double z, double yaw, double pitch, boolean free, boolean forward, boolean jump) { }

    /** Shorter stretches are steps between two things to do, and no journey. In ticks. */
    static final int SHORTEST = 60;

    private Walk() { }

    /** The stretches of a recording in which somebody does nothing but get on: forward all the time, and standing still for at most a tenth of it. */
    public static List<List<Tick>> stretches(List<Tick> ticks) {
        List<List<Tick>> found = new ArrayList<>();
        int from = 0, slow = 0;
        for (int i = 1; i <= ticks.size(); i++) {
            double far = i == ticks.size() ? 0 : Math.hypot(ticks.get(i).x - ticks.get(i - 1).x, ticks.get(i).z - ticks.get(i - 1).z);
            // Further than anybody runs in a tick is somebody being put somewhere else.
            if (i < ticks.size() && ticks.get(i).free && ticks.get(i).forward && far < 1.2) { if (far < 0.05) slow++; continue; }
            int long_ = i - 1 - from;
            if (long_ >= SHORTEST && slow < long_ * 0.1) found.add(List.copyOf(ticks.subList(from, i)));
            from = i;
            slow = 0;
        }
        return found;
    }
}
