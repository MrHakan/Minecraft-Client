package me.mrhakan.agalarhack.input;

/**
 * Translates the key numbers this client stored before Minecraft 26.3.
 *
 * <p>Minecraft used GLFW up to 26.2 and uses SDL since 26.3, and the two number every key, mouse
 * button and modifier differently: Right Shift went from 344 to 229, R from 82 to 21, and right
 * click from 1 to 3. Binds were stored as the bare GLFW number, so reading an old file as it stands
 * would not fail, it would quietly bind every module to some other key. 82 is still a valid key; it
 * is now the up arrow.
 *
 * <p>Binds are therefore stored by name now (see {@link KeyChord#storage()}), and a bare number can
 * only have come from an old file, profile, macro or clipboard export. That makes the conversion safe
 * to run on any of them at any time without a version field to consult.
 *
 * <p>Both numberings name physical positions on a US layout, so this is a one-to-one table.
 */
public final class LegacyKeys {
    private LegacyKeys() { }

    /** Letters are consecutive in both, starting here. */
    private static final int GLFW_A = 65, SDL_A = 4;

    /** @return the SDL scancode for a GLFW key, or -1 when SDL has no such key or it is not one */
    public static int keyboard(int glfw) {
        if (glfw >= GLFW_A && glfw <= 90) return glfw - GLFW_A + SDL_A;
        if (glfw >= 49 && glfw <= 57) return glfw - 49 + 30;       // 1-9
        if (glfw >= 290 && glfw <= 301) return glfw - 290 + 58;    // F1-F12
        if (glfw >= 302 && glfw <= 313) return glfw - 302 + 104;   // F13-F24
        if (glfw >= 321 && glfw <= 329) return glfw - 321 + 89;    // keypad 1-9
        return switch (glfw) {
            case 48 -> 39;   // 0
            case 32 -> 44;   // space
            case 39 -> 52;   // apostrophe
            case 44 -> 54;   // comma
            case 45 -> 45;   // minus
            case 46 -> 55;   // period
            case 47 -> 56;   // slash
            case 59 -> 51;   // semicolon
            case 61 -> 46;   // equal
            case 91 -> 47;   // left bracket
            case 92 -> 49;   // backslash
            case 93 -> 48;   // right bracket
            case 96 -> 53;   // grave accent
            case 161 -> 100; // world 1
            case 162 -> 50;  // world 2
            case 256 -> 41;  // escape
            case 257 -> 40;  // enter
            case 258 -> 43;  // tab
            case 259 -> 42;  // backspace
            case 260 -> 73;  // insert
            case 261 -> 76;  // delete
            case 262 -> 79;  // right
            case 263 -> 80;  // left
            case 264 -> 81;  // down
            case 265 -> 82;  // up
            case 266 -> 75;  // page up
            case 267 -> 78;  // page down
            case 268 -> 74;  // home
            case 269 -> 77;  // end
            case 280 -> 57;  // caps lock
            case 281 -> 71;  // scroll lock
            case 282 -> 83;  // num lock
            case 283 -> 70;  // print screen
            case 284 -> 72;  // pause
            case 320 -> 98;  // keypad 0
            case 330 -> 99;  // keypad period
            case 331 -> 84;  // keypad divide
            case 332 -> 85;  // keypad multiply
            case 333 -> 86;  // keypad subtract
            case 334 -> 87;  // keypad add
            case 335 -> 88;  // keypad enter
            case 336 -> 103; // keypad equal
            case 340 -> 225; // left shift
            case 341 -> 224; // left control
            case 342 -> 226; // left alt
            case 343 -> 227; // left super
            case 344 -> 229; // right shift
            case 345 -> 228; // right control
            case 346 -> 230; // right alt
            case 347 -> 231; // right super
            case 348 -> 101; // menu, which SDL calls application
            default -> -1;   // F25 has no SDL equivalent, everything else was never a key
        };
    }

    /** GLFW counts left, right, middle from 0; SDL counts left, middle, right from 1. */
    public static int mouse(int glfw) {
        return switch (glfw) {
            case 0 -> 1;
            case 1 -> 3;
            case 2 -> 2;
            case 3, 4, 5, 6, 7 -> glfw + 1;
            default -> -1;
        };
    }
}
