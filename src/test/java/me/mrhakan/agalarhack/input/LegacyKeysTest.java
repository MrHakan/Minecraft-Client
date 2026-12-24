package me.mrhakan.agalarhack.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Checks the GLFW conversion against Minecraft itself rather than against a copy of the table: the
 * names below are the ones 26.2 gave each GLFW number, and 26.4 has to resolve the same name to the
 * key the conversion picked.
 */
class LegacyKeysTest {
    private static Map<Integer, String> namesIn262() {
        Map<Integer, String> names = new LinkedHashMap<>();
        for (int i = 0; i < 26; i++) names.put(65 + i, String.valueOf((char) ('a' + i)));
        for (int i = 0; i < 10; i++) names.put(48 + i, String.valueOf(i));
        for (int i = 0; i < 24; i++) names.put(290 + i, "f" + (i + 1));
        for (int i = 0; i < 10; i++) names.put(320 + i, "keypad." + i);
        Object[][] rest = {
                {32, "space"}, {39, "apostrophe"}, {44, "comma"}, {45, "minus"}, {46, "period"}, {47, "slash"},
                {59, "semicolon"}, {61, "equal"}, {91, "left.bracket"}, {92, "backslash"}, {93, "right.bracket"},
                {96, "grave.accent"}, {161, "world.1"}, {162, "world.2"}, {256, "escape"}, {257, "enter"},
                {258, "tab"}, {259, "backspace"}, {260, "insert"}, {261, "delete"}, {262, "right"}, {263, "left"},
                {264, "down"}, {265, "up"}, {266, "page.up"}, {267, "page.down"}, {268, "home"}, {269, "end"},
                {280, "caps.lock"}, {281, "scroll.lock"}, {282, "num.lock"}, {283, "print.screen"}, {284, "pause"},
                {330, "keypad.period"}, {331, "keypad.divide"}, {332, "keypad.multiply"}, {333, "keypad.subtract"},
                {334, "keypad.add"}, {335, "keypad.enter"}, {336, "keypad.equal"}, {340, "left.shift"},
                {341, "left.control"}, {342, "left.alt"}, {343, "left.win"}, {344, "right.shift"},
                {345, "right.control"}, {346, "right.alt"}, {347, "right.win"},
                // 26.2 called this key "menu". SDL has a different key by that name; the one between
                // Right Alt and Right Control is "application".
                {348, "application"}};
        for (Object[] row : rest) names.put((Integer) row[0], (String) row[1]);
        return names;
    }

    @Test void everyKeyKeepsItsName() {
        var converted = new HashSet<Integer>();
        namesIn262().forEach((glfw, name) -> {
            int key = LegacyKeys.keyboard(glfw);
            assertEquals(InputConstants.getKey("key.keyboard." + name).getValue(), key, name);
            assertTrue(converted.add(key), name + " collides with another key");
        });
    }

    @Test void numbersThatWereNeverKeysConvertToNothing() {
        var known = namesIn262();
        for (int glfw = -200; glfw <= 400; glfw++) {
            if (!known.containsKey(glfw)) assertEquals(-1, LegacyKeys.keyboard(glfw), "GLFW " + glfw);
        }
    }

    @Test void mouseButtonsFollowTheirMeaning() {
        assertEquals(InputConstants.MOUSE_BUTTON_LEFT, LegacyKeys.mouse(0));
        assertEquals(InputConstants.MOUSE_BUTTON_RIGHT, LegacyKeys.mouse(1));
        assertEquals(InputConstants.MOUSE_BUTTON_MIDDLE, LegacyKeys.mouse(2));
        for (int i = 3; i < 8; i++) assertEquals(i + 1, LegacyKeys.mouse(i));
        assertEquals(-1, LegacyKeys.mouse(8));
        assertEquals(-1, LegacyKeys.mouse(-1));
    }
}
