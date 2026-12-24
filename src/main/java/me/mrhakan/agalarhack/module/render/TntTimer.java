package me.mrhakan.agalarhack.module.render;

import java.util.List;
import java.util.Locale;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.world.entity.item.PrimedTnt;

/** The fuse the client already knows, written above each lit TNT and coloured by how little is left. */
public final class TntTimer extends Module {
    public TntTimer() { super("TntTimer", Category.RENDER, "Counts down the seconds until lit TNT goes off"); }

    @Override public void selfSettings() {
        addNumberSetting("range", 48, 8, 96, "Show timers up to this far away");
    }

    /** Lit TNT near enough to matter, for the overlay. */
    public List<PrimedTnt> lit() {
        if (mc.player == null || mc.level == null) return List.of();
        return mc.level.getEntitiesOfClass(PrimedTnt.class, mc.player.getBoundingBox().inflate(getNumberSetting("range", 48)));
    }

    public static String label(int fuse) { return String.format(Locale.ROOT, "%.1fs", Math.max(0, fuse) / 20.0); }

    /** From calm to alarming over the last two seconds. */
    public static int color(int fuse) { return ClientUiTheme.mix(ClientUiTheme.DANGER, ClientUiTheme.SUCCESS, Math.clamp(fuse / 40.0, 0, 1)); }
}
