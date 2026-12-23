package me.mrhakan.agalarhack.module;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.mojang.blaze3d.platform.InputConstants;
import org.junit.jupiter.api.Test;

class ModuleChordTest {
    private static Module module() {
        Module module = new Module("ChordProbe", Category.MISC, "test");
        module.registerSettings();
        return module;
    }

    @Test
    void anUnchangedBindingIsTheSameChordEveryTick() {
        // The keybind loop asks for it twice per module per tick; it must not re-parse each time.
        Module module = module();
        module.settings.setSetting("keybind", "key.keyboard.g");

        assertSame(module.getChord(), module.getChord());
        assertEquals(InputConstants.KEY_G, module.getKey());
    }

    @Test
    void rebindingIsSeenImmediately() {
        Module module = module();
        module.settings.setSetting("keybind", "key.keyboard.g");
        assertEquals(InputConstants.KEY_G, module.getKey());

        module.settings.setSetting("keybind", "key.keyboard.h");
        assertEquals(InputConstants.KEY_H, module.getKey());
    }

    @Test
    void changingOnlyTheModifiersIsSeenToo() {
        Module module = module();
        module.settings.setSetting("keybind", "key.keyboard.g");
        assertEquals(0, module.getChord().modifiers());

        module.settings.setSetting("keyModifiers", 2.0);
        assertEquals(2, module.getChord().modifiers());
        assertEquals(InputConstants.KEY_G, module.getChord().key());
    }

    @Test
    void anUnboundOrInvalidBindingStaysUnbound() {
        Module module = module();
        assertEquals(-1, module.getKey());

        module.settings.setSetting("keybind", "not a key");
        assertEquals(-1, module.getKey());
    }

    @Test
    void replacingTheWholeSettingsObjectIsSeen() {
        // A profile load swaps in a new Settings instance rather than editing the old one.
        Module module = module();
        module.settings.setSetting("keybind", "key.keyboard.g");
        module.getChord();

        Module other = module();
        other.settings.setSetting("keybind", "key.keyboard.p");
        module.setSettings(other.settings);

        assertEquals(InputConstants.KEY_P, module.getKey());
    }
}
