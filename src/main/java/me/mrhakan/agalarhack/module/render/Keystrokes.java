package me.mrhakan.agalarhack.module.render;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import me.mrhakan.agalarhack.events.ClientEvents;
import me.mrhakan.agalarhack.events.EventBus;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;

/** Movement keys, jump and both mouse buttons with clicks per second. Drawn by the Keystrokes HUD widget. */
public final class Keystrokes extends Module {
    public Keystrokes() { super("Keystrokes", Category.RENDER, "Shows the keys and clicks you are pressing"); }

    private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private EventBus.Subscription clicks;
    @Override public boolean showsItself() { return true; }

    @Override public void selfSettings() {
        addBooleanSetting("mouse", true, "Show the mouse buttons and clicks per second");
        addBooleanSetting("space", true, "Show the jump key");
    }

    @Override public void onEnable() {
        onDisable();
        clicks = service(EventBus.class).subscribe(ClientEvents.MouseInput.class, "keystrokes", 0, event -> {
            if (!event.pressed() || event.inScreen()) return;
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) left.add(System.nanoTime());
            else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) right.add(System.nanoTime());
        });
    }

    @Override public void onDisable() {
        if (clicks != null) clicks.close();
        clicks = null;
        left.clear();
        right.clear();
    }

    public int clicksPerSecond(boolean leftButton) {
        ArrayDeque<Long> times = leftButton ? left : right;
        while (!times.isEmpty() && System.nanoTime() - times.peek() > 1_000_000_000L) times.poll();
        return times.size();
    }
}
