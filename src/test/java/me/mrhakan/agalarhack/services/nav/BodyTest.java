package me.mrhakan.agalarhack.services.nav;

import me.mrhakan.agalarhack.services.nav.Body.Build;
import me.mrhakan.agalarhack.services.nav.Body.Keys;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The figures here are the well known ones of the game; how close it comes to the game itself is for {@code BodyGameTest}. */
class BodyTest {
    private static final float EAST = -90;
    private static final Keys WALK = new Keys(EAST, 1, 0, false, false, false), RUN = new Keys(EAST, 1, 0, false, false, true),
            CREEP = new Keys(EAST, 1, 0, false, true, false), HOP = new Keys(EAST, 1, 0, true, false, true);

    private static Sketch plain() { return Sketch.inTheAir().box(-20, 0, -20, 80, 0, 20, '#'); }
    private static Body on(Sketch world, double x, double y, double z) { return new Body(Body.of(world), Build.PLAIN, Harm.BARE).at(x, y, z).moving(0, -0.0784, 0).standing(true, false, 0); }

    private static double speed(Keys keys) {
        Body body = on(plain(), 0.5, 1, 0.5);
        for (int i = 0; i < 40; i++) body.tick(keys);
        double from = body.x;
        for (int i = 0; i < 100; i++) body.tick(keys);
        return (body.x - from) / 5;
    }

    @Test void goesAsFastAsTheGameSays() {
        assertEquals(4.317, speed(WALK), 0.01);
        assertEquals(5.612, speed(RUN), 0.01);
        assertEquals(1.295, speed(CREEP), 0.02);
        assertEquals(7.13, speed(HOP), 0.15);
    }

    @Test void jumpsAsHighAsTheGameSays() {
        Body body = on(plain(), 0.5, 1, 0.5);
        double highest = 0;
        for (int i = 0; i < 12; i++) { body.tick(new Keys(0, 0, 0, i == 0, false, false)); highest = Math.max(highest, body.y); }
        assertEquals(Harm.HOP, highest - 1, 1e-3);
        assertTrue(body.grounded);
        assertEquals(0, body.hurt);
    }

    @Test void stepsUpASlabAndStopsAtAWall() {
        Body slab = on(plain().box(3, 1, -5, 9, 1, 5, 's'), 0.5, 1, 0.5).coast(WALK, 30);
        assertEquals(1.5, slab.y, 1e-6);
        Body wall = on(plain().box(3, 1, -5, 3, 1, 5, '#'), 0.5, 1, 0.5).coast(WALK, 40);
        assertEquals(2.7, wall.x, 1e-6);
        assertTrue(wall.bumped);
    }

    @Test void walksOffAnEdgeUnlessItTreadsCarefully() {
        for (int deep = 2; deep <= 9; deep++) {
            Sketch cliff = Sketch.inTheAir().box(-5, 20, -5, 2, 20, 5, '#').box(-5, 20 - deep, -5, 20, 20 - deep, 5, '#');
            Body body = on(cliff, 0.5, 21, 0.5).coast(WALK, 60);
            assertEquals(21 - deep, body.y, 1e-6);
            assertEquals(Math.max(0, deep - 3), body.hurt, 1e-9, deep + " deep");
            Body careful = on(cliff, 0.5, 21, 0.5).coast(CREEP, 200);
            assertEquals(21, careful.y, 1e-6);
            assertTrue(careful.x < 3.3 && careful.x > 3.2, "stopped at " + careful.x);
            assertEquals(0, careful.hurt);
        }
    }

    /** With the Step module one goes up a whole block, and still does not creep down one. */
    @Test void climbsMoreThanItCreepsDown() {
        Build climber = new Build(0.1F, 0.3, 0.42F, 0.08, 1, 0.6F, 1.8F, Boost.NONE);
        Sketch hill = plain().box(3, 1, -5, 5, 1, 5, '#');
        Body body = new Body(Body.of(hill), climber, Harm.BARE).at(0.5, 1, 0.5).moving(0, -0.0784, 0).standing(true, false, 0);
        for (int i = 0; i < 25; i++) body.tick(WALK);
        assertEquals(2, body.y, 1e-6);
        body.coast(CREEP, 200);
        assertEquals(2, body.y, 1e-6);
        assertTrue(body.x > 6.2 && body.x < 6.3, "stopped at " + body.x);
    }

    /** Running off an edge one can still stop at, and one too late. */
    @Test void knowsWhenItIsTooLateToStop() {
        Sketch cliff = Sketch.inTheAir().box(-20, 20, -5, 2, 20, 5, '#').box(-20, 0, -5, 40, 0, 5, '#');
        Body body = on(cliff, -10.5, 21, 0.5);
        while (body.x < 2.6) body.tick(RUN);
        assertEquals(0, body.copy().coast(RUN.only(true), 60).hurt, "sneaking stops at the edge");
        while (body.grounded) body.tick(RUN);
        assertTrue(body.copy().coast(RUN.back(), 80).hurt > 10, "there is no coming back from the air");
    }

    @Test void feelsWhatItTouches() {
        assertEquals("lava", on(plain().set(2, 1, 0, 'L'), 0.5, 1, 0.5).coast(WALK, 20).cause);
        assertNotNull(on(plain().set(2, 1, 0, '*'), 0.5, 1, 0.5).coast(WALK, 20).cause);
        assertNotNull(on(plain().set(2, 1, 0, 'c'), 0.5, 1, 0.5).coast(WALK, 20).cause);
        Sketch magma = plain().box(2, 0, -5, 9, 0, 5, 'm');
        assertEquals("a floor that burns", on(magma, 0.5, 1, 0.5).coast(WALK, 20).cause);
        Body careful = on(magma, 0.5, 1, 0.5);
        for (int i = 0; i < 60; i++) careful.tick(CREEP);
        assertTrue(careful.x > 3);
        assertNull(careful.cause);
        Body wet = on(Sketch.inTheAir().box(-5, 40, -5, 0, 40, 5, '#').box(1, 0, -5, 9, 1, 5, '~'), 0.5, 41, 0.5).coast(WALK, 200);
        assertTrue(wet.wet);
        assertEquals(0, wet.hurt);
    }

    /** Neither where it starts nor where it ends does the step touch the thorns, and on the way it does. */
    @Test void feelsWhatItBrushesOnTheWay() {
        Body body = on(plain().set(2, 1, 1, '*'), 1.55, 1, 0.55).moving(0.28, -0.0784, 0.28);
        // Straight at the corner of it, fast enough to be past in a tick or two.
        for (int i = 0; i < 2 && body.cause == null; i++) body.tick(new Keys(-45, 1, 0, false, false, true));
        assertNotNull(body.cause, "went by at " + body.x + " " + body.z);
        Body clear = on(plain().set(2, 1, 1, '*'), 0.5, 1, 0.5).coast(RUN, 12);
        assertNull(clear.cause, "half a block away is far enough");
    }

    /** Every leap the search may choose, made by the same rules the navigator makes it by. */
    @Test void everyLeapThatIsOfferedCanBeMade() {
        for (boolean wall : new boolean[] { false, true }) for (int far = 2; far <= (wall ? 3 : 4); far++) for (int up = -2; up <= (far <= 3 && !wall ? 1 : 0); up++) for (double late : new double[] { 0, 0.1 }) {
            Sketch world = Sketch.inTheAir().box(-6, 20, -1, 0, 20, 1, '#').box(far, 20 + up, -1, far + 5, 20 + up, 1, '#');
            if (wall) world.box(-6, 21, -1, -1, 23, 1, '#');
            Body body = on(world, 0.5 - Navigator.runUp(far, up > 0, wall), 21, 0.5);
            boolean flew = false;
            for (int i = 0; i < 60 && !(flew && body.grounded); i++) {
                int push = body.grounded || body.x - 0.5 <= Navigator.CLEAR ? 1 : Navigator.push(Math.abs(far + 0.5 - body.x), body.vx * Math.signum(far + 0.5 - body.x), body.y - 21 - up, body.vy);
                boolean jump = body.grounded && body.x - 0.5 > Navigator.takeOff(far) + late;
                body.tick(new Keys(EAST, body.x < far + 0.5 ? push : -push, 0, jump, false, far > 2 || up > 0));
                flew |= !body.grounded;
            }
            String which = far - 1 + " wide and " + up + " up" + (wall ? ", a wall behind" : "") + (late > 0 ? ", jumped late" : "");
            assertEquals(21 + up, body.y, 1e-6, which);
            assertEquals(far, (int) Math.floor(body.x), 1.01, which + ", came down at " + body.x);
            assertEquals(0, body.hurt, which);
        }
    }

    @Test void aLadderBreaksAFall() {
        Sketch shaft = Sketch.inTheAir().box(-1, 0, -1, 1, 40, 1, '#').box(0, 1, 0, 0, 40, 0, '.').box(0, 1, 0, 0, 3, 0, 'H');
        Body body = new Body(Body.of(shaft), Build.PLAIN, Harm.BARE).at(0.5, 30, 0.5).coast(Keys.NONE, 200);
        assertEquals(0, body.hurt);
        assertTrue(body.grounded);
    }

    /** How fast the game says people are: 5.612 blocks a second running, 7.127 hopping along, and 4.317 walking. */
    @Test void knowsHowFastSomebodyIs() {
        assertEquals(20 / 5.612, Body.pace(Body.Build.PLAIN, true, false), 0.02);
        assertEquals(20 / 7.127, Body.pace(Body.Build.PLAIN, true, true), 0.05);
        assertEquals(20 / 4.317, Body.pace(Body.Build.PLAIN, false, false), 0.02);
        // With Speed at 1.2 what is left over from one tick to the next is a fifth more: 0.127 / (1 - 0.546 * 1.2), and it moves with the push of the tick on top.
        double kept = 0.6 * 0.91, push = 0.98 * 0.13;
        assertEquals((1 - kept * 1.2) / push, Body.pace(boosted(1.2, 0.65), true, false), 0.02);
        // Never slower for it, however low the most is set, and no faster than that lets it be: that much carried over, and the push.
        assertEquals(Body.pace(Body.Build.PLAIN, true, false), Body.pace(boosted(1.2, 0.05), true, false), 1e-9);
        assertEquals(1 / (0.65 + push), Body.pace(boosted(3, 0.65), true, false), 0.02);
        // Then there is nothing in hopping any more.
        assertTrue(Body.pace(boosted(3, 0.65), true, true) > Body.pace(boosted(3, 0.65), true, false));
    }

    private static Body.Build boosted(double times, double most) { return new Body.Build(0.1F, 0.3, 0.42F, 0.08, 0.6F, 1.8F, new Boost(times, most, false)); }
}
