package me.mrhakan.agalarhack.module.render;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;

/** Clears the sky on this client only. The weather the server last reported comes back when it is switched off. */
public final class NoWeather extends Module {
    public NoWeather() { super("NoWeather", Category.RENDER, "Hides rain, snow and thunder"); }

    private float rain, thunder;

    @Override public void onEnable() { rain = thunder = 0; }

    @Override public void onUpdate() {
        if (mc.level == null) return;
        // The server only reports changes, so what it last said has to be remembered to be put back.
        if (mc.level.getRainLevel(1) > 0) rain = mc.level.getRainLevel(1);
        if (mc.level.getThunderLevel(1) > 0) thunder = mc.level.getThunderLevel(1);
        mc.level.setRainLevel(0);
        mc.level.setThunderLevel(0);
    }

    @Override public void onDisable() {
        if (mc.level != null && rain > 0) {
            mc.level.setRainLevel(rain);
            mc.level.setThunderLevel(thunder);
        }
        rain = thunder = 0;
    }
}
