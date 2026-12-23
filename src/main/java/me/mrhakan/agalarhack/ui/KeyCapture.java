package me.mrhakan.agalarhack.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Consumer;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.input.KeyChord;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Binding a module to a key without leaving the screen it is shown on.
 *
 * <p>There is one keyboard, so there is one capture. Whatever shows a module's key starts it and asks
 * {@link #isFor} whether to say so; every screen of this client offers its input here first. No
 * layout has to know how the others show a key.
 */
public final class KeyCapture {
    private static Module module;
    private static Consumer<String> report = message -> { };

    private KeyCapture() { }

    /** @param report told what happened, when there is something to say: a shared key, for instance */
    public static void begin(Module target, Consumer<String> report) {
        module = target;
        KeyCapture.report = report;
    }

    public static boolean isFor(Module candidate) { return module != null && module == candidate; }
    public static boolean active() { return module != null; }
    public static void cancel() { module = null; }

    /** What to show as a module's key, including while waiting for one. */
    public static String label(Module target) {
        return isFor(target) ? "Press a key\u2026" : target.getBindLabel();
    }

    /** @return true when the key belonged to the capture, whatever it did with it */
    public static boolean key(KeyEvent event) {
        if (module == null) return false;
        if (event.isEscape()) cancel();
        else if (event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE) save(KeyChord.EMPTY);
        // A modifier may be the start of a combination, so it is only a binding once it is let go.
        else if (KeyChord.modifierBit(event.key()) == 0) save(new KeyChord(event.key(), KeyChord.modifiersOf(event)));
        return true;
    }

    public static boolean released(KeyEvent event) {
        if (module == null || KeyChord.modifierBit(event.key()) == 0) return false;
        save(new KeyChord(event.key(), 0));
        return true;
    }

    /** Any button but the left one, which means the player has moved on to something else. */
    public static boolean mouse(MouseButtonEvent event) {
        if (module == null) return false;
        if (event.isLeftMouse()) {
            cancel();
            return false;
        }
        save(KeyChord.mouse(event.button(), KeyChord.modifiersOf(event)));
        return true;
    }

    private static void save(KeyChord chord) {
        Module target = module;
        cancel();
        target.settings.setSetting("keybind", chord.storage());
        target.settings.setSetting("keyModifiers", (double) chord.modifiers());
        AgalarHackClient.SETTINGS_MANAGER.updateSettings();
        if (chord.unbound()) {
            report.accept(target.getName() + " has no key now");
            return;
        }
        var shared = AgalarHackClient.moduleManager.getModuleList().stream()
                .filter(other -> other != target && chord.equals(other.getChord())).map(Module::getName).toList();
        report.accept(AgalarHackClient.conflictsWithGuiKey(chord) ? chord.label() + " also opens this menu"
                : !shared.isEmpty() ? chord.label() + " also switches " + String.join(", ", shared)
                : chord.label() + " switches " + target.getName());
    }
}
