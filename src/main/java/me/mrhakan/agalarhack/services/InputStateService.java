package me.mrhakan.agalarhack.services;

import com.mojang.blaze3d.platform.InputConstants;
import me.mrhakan.agalarhack.events.ClientEvents;
import me.mrhakan.agalarhack.events.EventBus;
import me.mrhakan.agalarhack.input.KeyChord;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLMouse;

/** Bounded tick-sampled input transitions. Does not replace Minecraft's callbacks or consume vanilla input. */
public final class InputStateService {
    /** The highest key Minecraft 26.4 names is 290; sampling the unnamed ones above it buys nothing. */
    private static final int SAMPLED_KEYS = 291;
    private final boolean[] keys = new boolean[SAMPLED_KEYS];
    private final boolean[] mouse = new boolean[KeyChord.MOUSE_BUTTONS + 1];
    private final EventBus events;
    public InputStateService(EventBus events) { this.events = events; }

    public void tick(Minecraft mc) {
        boolean inScreen = mc.gui.screen() != null;
        for (int key = KeyChord.FIRST_KEY; key < keys.length; key++) {
            boolean down = InputConstants.isKeyDown(key);
            if (keys[key] != down) {
                keys[key] = down;
                events.post(new ClientEvents.KeyInput(key, down, inScreen));
            }
        }
        int buttons = pressedMouseButtons();
        for (int button = 1; button < mouse.length; button++) {
            boolean down = isPressed(buttons, button);
            if (mouse[button] != down) {
                mouse[button] = down;
                events.post(new ClientEvents.MouseInput(button, down, inScreen));
            }
        }
    }

    /** SDL's button mask, in which button {@code n} is bit {@code n - 1}. */
    private static int pressedMouseButtons() {
        return SDLMouse.nSDL_GetMouseState(0L, 0L);
    }

    static boolean isPressed(int mask, int button) { return button >= 1 && button <= 32 && (mask >>> button - 1 & 1) != 0; }

    /** Reads one mouse button right now, for callers that cannot wait for the next tick's sample. */
    public static boolean mouseButtonDown(int button) { return isPressed(pressedMouseButtons(), button); }

    /** Whether the player is really holding a key mapping, whatever a module has set it to. */
    public static boolean physicallyDown(net.minecraft.client.KeyMapping mapping) {
        var key = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(mapping);
        return key.getType() == InputConstants.Type.MOUSE ? mouseButtonDown(key.getValue())
                : key.getValue() >= KeyChord.FIRST_KEY && InputConstants.isKeyDown(key.getValue());
    }

    public int modifiers() {
        return KeyChord.modifiers(
                keyDown(InputConstants.KEY_LSHIFT) || keyDown(InputConstants.KEY_RSHIFT),
                keyDown(InputConstants.KEY_LCONTROL) || keyDown(InputConstants.KEY_RCONTROL),
                keyDown(InputConstants.KEY_LALT) || keyDown(InputConstants.KEY_RALT),
                keyDown(InputConstants.KEY_LGUI) || keyDown(InputConstants.KEY_RGUI));
    }
    public boolean keyDown(int key) { return key >= 0 && key < keys.length && keys[key]; }
    public boolean mouseDown(int button) { return button >= 0 && button < mouse.length && mouse[button]; }
}
