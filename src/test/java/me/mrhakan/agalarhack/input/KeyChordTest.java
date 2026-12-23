package me.mrhakan.agalarhack.input;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.blaze3d.platform.InputConstants;
import org.junit.jupiter.api.Test;

class KeyChordTest {
    @Test void numbersFromBeforeSdlKeepTheirKey() {
        assertEquals(InputConstants.KEY_R, KeyChord.parse("82", 0).key());
        assertEquals(InputConstants.KEY_R, KeyChord.parse("82.0", 0).key());
        assertEquals(InputConstants.KEY_R, KeyChord.parse(82.0, 0).key());
        assertEquals(InputConstants.KEY_RSHIFT, KeyChord.parse("344", 0).key());
        // Stored as -100 minus the button: -101 was right click and must not become left click.
        assertEquals(KeyChord.mouse(InputConstants.MOUSE_BUTTON_RIGHT, 2), KeyChord.parse("-101", 2));
        assertEquals(KeyChord.mouse(InputConstants.MOUSE_BUTTON_LEFT, 0), KeyChord.parse("-100", 0));
        assertEquals(KeyChord.mouse(8, 0), KeyChord.parse("-107", 0));
    }

    @Test void anythingElseIsUnbound() {
        for (Object raw : new Object[]{null, "", "none", "-1", "0", "NaN", "Infinity", "82.5", "99999999999", "null",
                "-108", "314", "key.keyboard.nonsense", "key.mouse.nonsense", "key.keyboard.unknown", "r"}) {
            assertSame(true, KeyChord.parse(raw, 2).unbound(), String.valueOf(raw));
        }
        assertEquals(0, new KeyChord(-1, 15).modifiers());
    }

    @Test void theUnassignedKeysNeverDisplaceTheNumberRow() {
        for (int key = 0; key < KeyChord.FIRST_KEY; key++) {
            assertTrue(new KeyChord(key, 0).unbound());
            assertEquals("Unbound", KeyChord.nameOf(key, false));
        }
        assertEquals(InputConstants.KEY_1, KeyChord.keyFromName("1"));
        assertEquals(InputConstants.KEY_2, KeyChord.keyFromName("2"));
        assertEquals(InputConstants.KEY_3, KeyChord.keyFromName("3"));
    }

    @Test void theStoredFormReadsBackToTheSameBinding() {
        for (int key = KeyChord.FIRST_KEY; key < KeyChord.KEY_LIMIT; key++) {
            var chord = new KeyChord(key, 5);
            assertEquals(chord, KeyChord.parse(chord.storage(), 5));
        }
        for (int button = 1; button <= KeyChord.MOUSE_BUTTONS; button++) {
            var chord = KeyChord.mouse(button, 0);
            assertEquals(chord, KeyChord.parse(chord.storage(), 0));
        }
        assertEquals("key.keyboard.right.shift", KeyChord.canonical("344"));
        assertEquals("key.mouse.right", KeyChord.canonical("-101"));
        assertEquals(KeyChord.UNBOUND, KeyChord.canonical("-1"));
        // Converting twice must not read the new form as an old number.
        assertEquals("key.keyboard.right.shift", KeyChord.canonical(KeyChord.canonical("344")));
    }

    @Test void mouseAndModifierBindingsStayDistinct() {
        var chord = KeyChord.mouse(2, 2);
        assertTrue(chord.mouse());
        assertEquals(2, chord.mouseButton());
        assertTrue(chord.matchesModifiers(2));
        assertFalse(chord.matchesModifiers(3));
        assertNotEquals(new KeyChord(21, 0), new KeyChord(21, 2));
        assertTrue(KeyChord.mouse(0, 0).unbound());
        assertTrue(KeyChord.mouse(9, 0).unbound());
    }

    @Test void modifierKeysCarryTheirOwnBit() {
        assertEquals(KeyChord.SHIFT, KeyChord.modifierBit(InputConstants.KEY_RSHIFT));
        assertEquals(KeyChord.CONTROL, KeyChord.modifierBit(InputConstants.KEY_LCONTROL));
        assertEquals(KeyChord.ALT, KeyChord.modifierBit(InputConstants.KEY_RALT));
        assertEquals(KeyChord.SUPER, KeyChord.modifierBit(InputConstants.KEY_LGUI));
        assertEquals(0, KeyChord.modifierBit(InputConstants.KEY_R));
    }

    @Test void typedNamesResolveToKeysOnly() {
        assertEquals(InputConstants.KEY_G, KeyChord.keyFromName("G"));
        assertEquals(InputConstants.KEY_F7, KeyChord.keyFromName("key.keyboard.f7"));
        assertEquals(InputConstants.KEY_LSHIFT, KeyChord.keyFromName("LEFT_SHIFT"));
        assertEquals(InputConstants.KEY_NUMPAD1, KeyChord.keyFromName("NUMPAD_1"));
        for (String bad : new String[]{null, " ", "nope", "unknown", "key.mouse.left"}) {
            assertEquals(KeyChord.NONE, KeyChord.keyFromName(bad), String.valueOf(bad));
        }
    }
}
