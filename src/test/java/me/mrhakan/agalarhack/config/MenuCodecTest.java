package me.mrhakan.agalarhack.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import me.mrhakan.agalarhack.config.MenuCodec.Layout;
import me.mrhakan.agalarhack.config.MenuCodec.Menu;
import me.mrhakan.agalarhack.config.MenuCodec.Panel;
import org.junit.jupiter.api.Test;

class MenuCodecTest {
    @Test void roundTripKeepsLayoutAndPlaces() {
        Menu menu = new Menu(Layout.PANELS, Map.of("Combat", new Panel(4, 30, true), "World", new Panel(200, 12, false)));
        assertEquals(menu, MenuCodec.decode(MenuCodec.encode(menu)));
        assertEquals(MenuCodec.defaults(), MenuCodec.decode(MenuCodec.encode(MenuCodec.defaults())));
    }

    @Test void oneBadPanelOnlyLosesItsPlace() {
        Menu menu = MenuCodec.decode("""
                {"layout":"SPLIT","panels":{
                  "Combat":{"x":1,"y":2},
                  "Misc":{"x":"left","y":2},
                  "Player":{"y":2},
                  "Render":{"x":1.5,"y":2},
                  "World":{"x":999999,"y":2},
                  "Movement":7}}""");
        assertEquals(Layout.WINDOW, menu.layout());
        assertEquals(Map.of("Combat", new Panel(1, 2, true)), menu.panels());
    }

    @Test void aLayoutThisVersionDoesNotHaveFallsBack() {
        assertEquals(Layout.WINDOW, MenuCodec.decode("{\"layout\":\"radial\"}").layout());
        assertEquals(Layout.WINDOW, MenuCodec.decode("{}").layout());
        assertNull(Layout.parse("radial"));
        assertNull(Layout.parse(null));
        assertEquals(Layout.PANELS, Layout.parse(" panels "));
        assertEquals(Layout.PANELS, Layout.parse("Columns"));
    }

    /** Three menus became two. Whoever had chosen the third opens the one that does what it did, and keeps the places of the columns. */
    @Test void aFileFromTheTimeOfSplitOpensTheWindow() {
        Menu menu = MenuCodec.decode("{\"schemaVersion\":1,\"layout\":\"split\",\"panels\":{\"World\":{\"x\":3,\"y\":4,\"open\":false}}}");
        assertEquals(new Menu(Layout.WINDOW, Map.of("World", new Panel(3, 4, false))), menu);
        assertEquals(menu, MenuCodec.decode(MenuCodec.encode(menu)));
    }

    @Test void aDamagedOrNewerFileIsRefusedSoItIsPreserved() {
        for (String raw : new String[] {"", "[]", "nonsense{", "{\"schemaVersion\":2}"}) {
            assertThrows(RuntimeException.class, () -> MenuCodec.decode(raw), raw);
        }
    }
}
