package me.mrhakan.agalarhack.services.nav;

import me.mrhakan.agalarhack.services.nav.Threats.Threat;
import me.mrhakan.agalarhack.services.projectile.ProjectilePhysics;
import me.mrhakan.agalarhack.services.projectile.ProjectileSimulator.State;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThreatsTest {
    private static final ProjectilePhysics ARROW = ProjectilePhysics.of(ProjectilePhysics.Family.BOW, 1), FIREBALL = new ProjectilePhysics(1, 0, 1, 0, false);

    @Test void whatIsComingThisWayReachesFurther() {
        Threat stands = new Threat(0, 0, 0, 0, 0, 4, 6), comes = new Threat(0, 0, 0, 3, 0, 4, 6);
        assertEquals(0, stands.cost(5, 0, 0));
        assertTrue(comes.cost(5, 0, 0) > 0);
        assertEquals(stands.cost(-2, 0, 0), comes.cost(-2, 0, 0), 1e-9, "behind it nothing changes");
        assertTrue(stands.cost(1, 0, 0) > stands.cost(3, 0, 0));
    }

    /** From fifteen blocks off and a little up, as a skeleton shoots. */
    @Test void seesAnArrowComeAndPassBy() {
        State shot = new State(15, 1.6, 0, -1.6, 0.18, 0);
        int ticks = Threats.hits(shot, ARROW, 0, 0, 0, 0, 0, 1.8, 20);
        assertTrue(ticks >= 8 && ticks <= 11, "hits in " + ticks);
        assertEquals(-1, Threats.hits(shot, ARROW, 0, 0, 2, 0, 0, 1.8, 20), "two blocks to the side");
        assertEquals(-1, Threats.hits(shot, ARROW, 0, 0, 0, 0, 0.2, 1.8, 20), "walking out of its way");
        assertEquals(-1, Threats.hits(shot, ARROW, 0, 0, 0, 0, 0, 1.8, 5), "too far off to matter yet");
        assertEquals(-1, Threats.hits(new State(15, 1.6, 0, 1.6, 0.18, 0), ARROW, 0, 0, 0, 0, 0, 1.8, 20), "going the other way");
    }

    /** Three blocks a tick, with somebody standing between two of the places it is seen at. */
    @Test void doesNotMissWhatFliesFasterThanABodyIsWide() {
        assertEquals(2, Threats.hits(new State(4.5, 1, 0, -3, 0, 0), ARROW, 0, 0, 0, 0, 0, 1.8, 20));
        assertTrue(Threats.hits(new State(18, 1, 0, -0.9, 0, 0), FIREBALL, 0, 0, 0, 0, 0, 1.8, 20) > 15);
    }
}
