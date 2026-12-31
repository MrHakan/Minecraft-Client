package me.mrhakan.agalarhack.ui.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import me.mrhakan.agalarhack.ui.Box;
import org.junit.jupiter.api.Test;

class HudRoomTest {
    private static final int WIDTH = 480, HEIGHT = 270;

    private static HudRoom room(Box... game) {
        HudRoom room = new HudRoom();
        room.begin(List.of(game), WIDTH, HEIGHT);
        return room;
    }

    @Test
    void staysWhereItIsWithNothingInTheWay() {
        Box usual = new Box(8, 140, 58, 70);
        assertEquals(usual, room().nearest("keystrokes", usual));
        assertEquals(usual, room(new Box(200, 140, 50, 50)).nearest("keystrokes", usual));
    }

    @Test
    void goesToTheNearestFreePlace() {
        Box usual = new Box(392, 120, 80, 80);
        // Below a list that has grown into it, and beside one that leaves no room under itself.
        assertEquals(new Box(392, 153, 80, 80), room(new Box(410, 2, 68, 148)).nearest("radar", usual));
        assertEquals(new Box(410 - 3 - 80, 120, 80, 80), room(new Box(410, 2, 68, 220)).nearest("radar", usual));
    }

    /** Nobody looks for the keys on the other side of the screen. */
    @Test
    void neverChangesSides() {
        assertNull(room(new Box(0, 0, 235, HEIGHT)).nearest("keystrokes", new Box(8, 140, 58, 70)));
    }

    /** The lines beside the hotbar go over the chat while somebody talks, and stay under it if they fit there. */
    @Test
    void aListGoesOverTheChat() {
        Box chat = new Box(0, 158, 332, 72);
        assertEquals(new Box(2, 155 - 90, 140, 90), room(chat).column("info", new Box(2, 178, 140, 90), 0, 9, true));
        assertEquals(new Box(2, 241, 140, 27), room(chat).column("info", new Box(2, 241, 140, 27), 0, 9, true));
    }

    /** One long line high up is no reason to leave the place beside the hotbar. */
    @Test
    void piecesMayStandBesideWhatTheirRectangleWouldCover() {
        HudRoom room = room(new Box(120, 246, 211, 24));
        Box above = new Box(2, 200, 134, 9), below = new Box(2, 250, 100, 9);
        assertTrue(room.clear("info", List.of(above, below)));
        assertTrue(!room.clear("info", List.of(below, new Box(2, 259, 134, 9))));
    }

    @Test
    void aListIsAsLongAsThereIsRoomFor() {
        // Between the effects above and the chat below there is room for seven of twelve rows.
        Box effects = new Box(455, 1, 25, 50), chat = new Box(0, 120, WIDTH, 100);
        assertEquals(new Box(400, 54, 78, 63), room(effects, chat).column("modules", new Box(400, 2, 78, 108), 0, 9, false));
        // The head counts too.
        assertEquals(11 + 5 * 9, room(effects, chat).column("modules", new Box(400, 2, 78, 11 + 108), 11, 9, false).height());
        assertNull(room(new Box(300, 0, 180, HEIGHT)).column("modules", new Box(400, 2, 78, 108), 0, 9, false));
    }

    /** Whoever has the older right stays, and only the other one goes. */
    @Test
    void theClientsOwnKeepClearOfEachOther() {
        HudRoom room = room();
        Box list = room.column("modules", new Box(400, 2, 78, 126), 0, 9, false);
        assertEquals(new Box(400, 2, 78, 126), list);
        assertEquals(131, room.nearest("radar", new Box(392, 120, 80, 80)).y());
        // In the next frame the list is drawn after the radar, and still does not mind it.
        room.begin(List.of(), WIDTH, HEIGHT);
        assertEquals(131, room.nearest("radar", new Box(392, 120, 80, 80)).y());
        assertEquals(list, room.column("modules", new Box(400, 2, 78, 126), 0, 9, false));
        // Two frames later there is no list any more, and everything is as it was.
        room.begin(List.of(), WIDTH, HEIGHT);
        room.begin(List.of(), WIDTH, HEIGHT);
        assertEquals(120, room.nearest("radar", new Box(392, 120, 80, 80)).y());
    }

    @Test
    void whateverItAnswersIsFree() {
        Random random = new Random(7);
        int found = 0;
        for (int round = 0; round < 3000; round++) {
            List<Box> game = new ArrayList<>();
            for (int i = random.nextInt(9); i > 0; i--) game.add(new Box(random.nextInt(WIDTH), random.nextInt(HEIGHT), 10 + random.nextInt(180), 5 + random.nextInt(90)));
            Box usual = new Box(2 + random.nextInt(WIDTH - 110), 2 + random.nextInt(HEIGHT - 95), 20 + random.nextInt(86), 9 * (1 + random.nextInt(10)));
            HudRoom room = room(game.toArray(Box[]::new));
            Box[] answers = { room.nearest("target", usual), room.column("target", usual, 0, 9, round % 2 == 0) };
            for (Box at : answers) {
                if (at == null) continue;
                found++;
                assertTrue(at.x() >= 2 && at.y() >= 2 && at.right() <= WIDTH - 2 && at.bottom() <= HEIGHT - 2, usual + " went off the screen: " + at);
                for (Box other : game) assertTrue(!HudGeometry.overlaps(at.x(), at.y(), at.width(), at.height(), other.x(), other.y(), other.width(), other.height()), at + " lies on " + other);
            }
        }
        assertTrue(found > 3000, "hardly ever found a place: " + found);
    }
}
