package me.mrhakan.agalarhack.module.render;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.InputStateService;

/** Narrows the field of view. Bind it to a key, and with hold switched on it lasts as long as the key is down. */
public final class Zoom extends Module {
    public Zoom() { super("Zoom", Category.RENDER, "Brings distant things closer while it is on"); }

    private double shown = 1;
    private long lastFrame;

    @Override public void selfSettings() {
        addNumberSetting("factor", 4, 1.5, 12, "How many times closer");
        addBooleanSetting("hold", true, "Switch off again when the key is let go");
        addNumberSetting("smoothness", 0.12, 0, 0.6, "Seconds to glide in; 0 is instant");
    }

    @Override public void onEnable() { shown = 1; lastFrame = System.nanoTime(); }

    @Override public void onUpdate() {
        var chord = getChord();
        if (!getBooleanSetting("hold", true) || chord.unbound()) return;
        var input = service(InputStateService.class);
        if (!(chord.mouse() ? input.mouseDown(chord.mouseButton()) : input.keyDown(chord.key()))) setToggled(false, false);
    }

    /** The field of view to draw with. Asked once a frame by the camera mixin. */
    public static float apply(float fov) {
        if (AgalarHackClient.moduleManager == null || !(AgalarHackClient.moduleManager.getModule("Zoom") instanceof Zoom zoom) || !zoom.isToggled()) return fov;
        long now = System.nanoTime();
        double elapsed = (now - zoom.lastFrame) / 1.0e9, glide = zoom.getNumberSetting("smoothness", 0.12);
        zoom.lastFrame = now;
        double wanted = zoom.getNumberSetting("factor", 4);
        zoom.shown = glide <= 0 ? wanted : zoom.shown + (wanted - zoom.shown) * (1 - Math.exp(-elapsed / glide * 3));
        return (float) (fov / Math.max(1, zoom.shown));
    }
}
