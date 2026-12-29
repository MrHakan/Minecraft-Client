package me.mrhakan.agalarhack.services.scanning;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * What a scanner goes on showing when the box it looks at follows the player.
 *
 * <p>The sweep that begins then looks at everything in the new box again and takes out what is no longer true, so what
 * was found before can stay until its turn comes. Thrown away with the old box, every marker went out for a moment
 * each time the player had walked a few blocks.
 */
public final class KeptResults<P> {
    /** What was found from where the player was before, the farthest first. */
    private final ArrayDeque<P> old = new ArrayDeque<>();
    private ToDoubleFunction<P> distance = place -> 0;

    /**
     * Drops what the new box does not hold.
     *
     * @return whether anything was dropped
     */
    public boolean follow(Collection<P> found, Predicate<P> inside, ToDoubleFunction<P> distance) {
        boolean dropped = found.removeIf(inside.negate());
        this.distance = distance;
        var order = new ArrayList<>(found);
        order.sort(Comparator.comparingDouble(distance).reversed());
        old.clear();
        old.addAll(order);
        return dropped;
    }

    /**
     * With as many as may be shown, what is near now takes the place of the farthest that was near before.
     *
     * @return what was dropped for it, or null when nothing kept from before is farther
     */
    public P makeRoom(Collection<P> found, P nearer) {
        double limit = distance.applyAsDouble(nearer);
        while (!old.isEmpty() && distance.applyAsDouble(old.peek()) > limit) {
            P gone = old.poll();
            if (found.remove(gone)) return gone;
        }
        return null;
    }

    public void clear() { old.clear(); }
}
