package me.mrhakan.agalarhack.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SettingLabelsTest {
    @Test void readsLikeWords() {
        assertEquals("Max yaw step", SettingLabels.humanize("maxYawStep"));
        assertEquals("Range", SettingLabels.humanize("range"));
        assertEquals("FOV", SettingLabels.humanize("fov"));
        assertEquals("Show in HUD", SettingLabels.humanize("showInHud"));
        assertEquals("Extra blocks", SettingLabels.humanize("extra_blocks"));
        assertEquals("Use FOV limit", SettingLabels.humanize("useFOVLimit"));
        assertEquals("", SettingLabels.humanize(""));
        assertEquals("", SettingLabels.humanize(null));
    }

    @Test void numbersAreShownAsTheyWouldBeTyped() {
        assertEquals("3", SettingLabels.value(3.0));
        assertEquals("4.2", SettingLabels.value(4.2));
        assertEquals("0.0001", SettingLabels.value(0.0001));
        assertEquals("-12", SettingLabels.value(-12.0));
        assertEquals("closest", SettingLabels.value("closest"));
        assertEquals("true", SettingLabels.value(true));
    }
}
