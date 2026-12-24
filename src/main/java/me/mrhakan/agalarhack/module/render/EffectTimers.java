package me.mrhakan.agalarhack.module.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.hud.HudInfoProvider;
import me.mrhakan.agalarhack.ui.hud.HudLine;

/** Remaining potion time without opening the inventory. */
public final class EffectTimers extends Module implements HudInfoProvider {
    public EffectTimers() { super("EffectTimers", Category.RENDER, "Lists your active effects and how long they last"); }

    private final List<HudLine> lines = new ArrayList<>();
    private int tick = Integer.MIN_VALUE;

    @Override public void selfSettings() {
        addNumberSetting("warning", 10, 0, 60, "Highlight an effect with fewer seconds left than this");
    }

    @Override public void onDisable() { lines.clear(); tick = Integer.MIN_VALUE; }

    @Override public List<HudLine> getHudLines() {
        if (mc.player == null) return List.of();
        if (tick == mc.player.tickCount) return lines;
        tick = mc.player.tickCount;
        lines.clear();
        mc.player.getActiveEffects().stream().sorted(Comparator.comparingInt(effect -> effect.isInfiniteDuration() ? Integer.MAX_VALUE : effect.getDuration())).forEach(effect -> {
            int seconds = effect.getDuration() / 20;
            String level = effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "";
            boolean ending = !effect.isInfiniteDuration() && seconds < getNumberSetting("warning", 10);
            lines.add(new HudLine(effect.getEffect().value().getDisplayName().getString() + level + " "
                    + (effect.isInfiniteDuration() ? "always" : format(seconds)), ending ? ClientUiTheme.WARNING : ClientUiTheme.TEXT));
        });
        return lines;
    }

    public static String format(int seconds) { return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60); }
}
