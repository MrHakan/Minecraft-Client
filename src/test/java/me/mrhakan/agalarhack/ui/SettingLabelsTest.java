package me.mrhakan.agalarhack.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    @Test void aSettingKnowsWhetherItIsAsItWas() {
        var settings = new me.mrhakan.agalarhack.managers.Settings();
        settings.addNumberSetting("range", 4, 1, 6, "");
        settings.addBooleanSetting("mobs", true, "");
        settings.addChoiceSetting("mode", "Fast", "", "Fast", "Slow");
        for (var spec : settings.getSpecs()) assertFalse(SettingLabels.changed(settings, spec), spec.getName());
        // Files hold numbers as they please.
        settings.setSetting("range", 4);
        assertFalse(SettingLabels.changed(settings, settings.getSpecIgnoreCase("range")));
        settings.setSetting("range", 4.5);
        settings.setSetting("mobs", false);
        settings.setSetting("mode", "Slow");
        for (var spec : settings.getSpecs()) assertTrue(SettingLabels.changed(settings, spec), spec.getName());
        assertEquals("range, 1 to 6, normally 4", SettingLabels.fine(settings.getSpecIgnoreCase("range")));
        assertEquals("mobs, normally on", SettingLabels.fine(settings.getSpecIgnoreCase("mobs")));
        assertEquals("mode, normally Fast", SettingLabels.fine(settings.getSpecIgnoreCase("mode")));
    }

    /** What many modules share is folded away, but only where there is enough of it and something else besides. */
    @Test void sharedSettingsStandUnderTheirOwnHeading() {
        var settings = new me.mrhakan.agalarhack.managers.Settings();
        for (String name : new String[] { "players", "range", "mobs", "hostile", "rotation", "passive", "delay" }) settings.addBooleanSetting(name, true, "");
        var parts = ModuleRows.parts(java.util.List.copyOf(settings.getSpecs()));
        assertEquals(2, parts.size());
        assertEquals("", parts.get(0).title());
        assertEquals(java.util.List.of("range", "rotation", "delay"), parts.get(0).specs().stream().map(spec -> spec.getName()).toList());
        assertEquals(java.util.List.of("players", "mobs", "hostile", "passive"), parts.get(1).specs().stream().map(spec -> spec.getName()).toList());
        var few = settings.getSpecs().stream().filter(spec -> !spec.getName().equals("passive")).toList();
        assertEquals(1, ModuleRows.parts(few).size());
        var only = parts.get(1).specs();
        assertEquals(java.util.List.of(new ModuleRows.Part("", "", only)), ModuleRows.parts(only));
    }
}
