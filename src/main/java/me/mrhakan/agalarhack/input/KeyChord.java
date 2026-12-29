package me.mrhakan.agalarhack.input;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.minecraft.client.input.InputWithModifiers;

/**
 * A module's binding: one key or mouse button, and the modifiers that must be held with it.
 *
 * <p>In memory a key is Minecraft's own {@link InputConstants} number, -1 is unbound, and mouse
 * button {@code n} is {@code -100 - n}. On disk it is Minecraft's name for the key, because those
 * numbers belong to whichever input library Minecraft currently uses and have changed once already.
 * See {@link LegacyKeys} for what happens to files from before that change.
 */
public record KeyChord(int key, int modifiers) {
    public static final int NONE = -1;
    public static final int SHIFT = 1, CONTROL = 2, ALT = 4, SUPER = 8;
    /** What an unbound module stores. */
    public static final String UNBOUND = "none";
    public static final KeyChord EMPTY = new KeyChord(NONE, 0);

    /** SDL_SCANCODE_COUNT; every key Minecraft can report is below it. */
    public static final int KEY_LIMIT = 512;
    /**
     * The first real key. SDL assigns nothing to 1-3, and asking Minecraft for one of them is worse
     * than useless: it names an unnamed key after its number, so key 1 becomes "key.keyboard.1" and
     * replaces the actual 1 key in vanilla's own name table.
     */
    public static final int FIRST_KEY = InputConstants.KEY_A;
    private static final int MOUSE_BASE = -100;
    public static final int MOUSE_BUTTONS = 8;

    public KeyChord {
        if (!valid(key)) key = NONE;
        modifiers = key == NONE ? 0 : modifiers & 15;
    }

    public static KeyChord mouse(int button, int modifiers) { return new KeyChord(MOUSE_BASE - button, modifiers); }

    public static boolean valid(int key) { return key == NONE || key >= FIRST_KEY && key < KEY_LIMIT || isMouse(key); }

    private static boolean isMouse(int key) { return key < MOUSE_BASE && key >= MOUSE_BASE - MOUSE_BUTTONS; }

    public boolean unbound() { return key == NONE; }
    public boolean mouse() { return isMouse(key); }
    public int mouseButton() { return MOUSE_BASE - key; }

    /** Reads a stored binding, in today's named form or as a number from before Minecraft 26.3. */
    public static KeyChord parse(Object raw, int modifiers) {
        String text = raw == null ? "" : raw.toString().trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty() || text.equals(UNBOUND)) return EMPTY;
        if (text.startsWith("key.")) return named(text, modifiers);
        try {
            double value = Double.parseDouble(text);
            if (value != Math.rint(value) || value < -107 || value > 348) return EMPTY;
            int old = (int) value;
            return old <= MOUSE_BASE ? mouse(LegacyKeys.mouse(MOUSE_BASE - old), modifiers)
                    : new KeyChord(LegacyKeys.keyboard(old), modifiers);
        } catch (NumberFormatException notANumber) {
            return EMPTY;
        }
    }

    private static KeyChord named(String name, int modifiers) {
        try {
            var key = InputConstants.getKey(name);
            return key.getType() == InputConstants.Type.MOUSE ? mouse(key.getValue(), modifiers)
                    : new KeyChord(key.getValue(), modifiers);
        } catch (RuntimeException unknown) {
            return EMPTY;
        }
    }

    /** The stored form, which {@link #parse} reads back to the same binding. */
    public String storage() {
        return unbound() ? UNBOUND : asKey().getName();
    }

    private InputConstants.Key asKey() {
        return mouse() ? InputConstants.Type.MOUSE.getOrCreate(mouseButton())
                : InputConstants.Type.KEYBOARD.getOrCreate(key);
    }

    /** Rewrites whatever was stored into today's form, so an old number is only ever read once. */
    public static String canonical(Object raw) { return parse(raw, 0).storage(); }

    /**
     * Whether pressing the key with these modifiers down means this binding.
     *
     * <p>Its own modifiers have to be down. Others may be: somebody who runs with Ctrl or sneaks with Shift
     * and presses R means the module on R. Unless there is one on Ctrl+R, which is the closer match then.
     * Windows key and Command are for the system, so with those only the exact binding counts.
     *
     * @param bound everything that is bound, this one included or not
     */
    public boolean answers(int down, java.util.Collection<KeyChord> bound) {
        return fits(down) && bound.stream().noneMatch(other -> other.key == key && other.fits(down)
                && other.modifiers != modifiers && (other.modifiers & modifiers) == modifiers);
    }

    private boolean fits(int down) { return (modifiers & ~down) == 0 && (modifiers & SUPER) == (down & SUPER); }

    /** The stored modifier mask for an input event, whose own bits are SDL's. */
    public static int modifiersOf(InputWithModifiers event) {
        return modifiers(event.hasShiftDown(), event.hasControlDown(), event.hasAltDown(),
                (event.modifiers() & InputConstants.MOD_SUPER) != 0);
    }

    public static int modifiers(boolean shift, boolean control, boolean alt, boolean command) {
        return (shift ? SHIFT : 0) | (control ? CONTROL : 0) | (alt ? ALT : 0) | (command ? SUPER : 0);
    }

    /** The modifier bit a key carries by itself, or 0 when it is an ordinary key. */
    public static int modifierBit(int key) {
        return switch (key) {
            case InputConstants.KEY_LSHIFT, InputConstants.KEY_RSHIFT -> SHIFT;
            case InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL -> CONTROL;
            case InputConstants.KEY_LALT, InputConstants.KEY_RALT -> ALT;
            case InputConstants.KEY_LGUI, InputConstants.KEY_RGUI -> SUPER;
            default -> 0;
        };
    }

    /**
     * Resolves a key name typed by the player.
     *
     * <p>Accepts both bare names ("g", "f7") and Minecraft's own identifiers ("key.keyboard.g"),
     * because the player sees the short form in the GUI and the long form in their options file.
     * "numpad" is accepted for "keypad", and "unknown" is not a key.
     *
     * @return the key, or -1 when the name is not a keyboard key
     */
    public static int keyFromName(String name) {
        if (name == null || name.isBlank()) return NONE;
        String trimmed = name.trim().toLowerCase(Locale.ROOT).replace('_', '.');
        if (trimmed.startsWith("numpad.")) trimmed = "keypad." + trimmed.substring("numpad.".length());
        KeyChord chord = named(trimmed.startsWith("key.") ? trimmed : "key.keyboard." + trimmed, 0);
        return chord.mouse() ? NONE : chord.key();
    }

    /** Human-readable label for a stored key, matching what the bind UI shows. */
    public static String nameOf(int key, boolean mouse) {
        return (mouse ? mouse(key, 0) : new KeyChord(key, 0)).label();
    }

    /** "Ctrl+Shift+R", "Mouse 4" or "Unbound". */
    public String label() {
        if (unbound()) return "Unbound";
        String prefix = ((modifiers & CONTROL) != 0 ? "Ctrl+" : "") + ((modifiers & SHIFT) != 0 ? "Shift+" : "")
                + ((modifiers & ALT) != 0 ? "Alt+" : "") + ((modifiers & SUPER) != 0 ? "Super+" : "");
        return prefix + (mouse() ? mouseLabel(mouseButton()) : asKey().getDisplayName().getString());
    }

    private static String mouseLabel(int button) {
        return switch (button) {
            case InputConstants.MOUSE_BUTTON_LEFT -> "Left Click";
            case InputConstants.MOUSE_BUTTON_RIGHT -> "Right Click";
            case InputConstants.MOUSE_BUTTON_MIDDLE -> "Middle Click";
            default -> "Mouse " + button;
        };
    }
}
