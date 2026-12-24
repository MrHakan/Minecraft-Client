package me.mrhakan.agalarhack.module.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.hud.HudInfoProvider;
import me.mrhakan.agalarhack.ui.hud.HudLine;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** The items that decide a fight, counted across the whole inventory. */
public final class ItemCounter extends Module implements HudInfoProvider {
    public ItemCounter() { super("ItemCounter", Category.RENDER, "Counts the totems, pearls and other things you carry"); }

    private final List<HudLine> lines = new ArrayList<>();
    private int tick = Integer.MIN_VALUE;

    @Override public void selfSettings() {
        settings.addStringSetting("items", "totem_of_undying,golden_apple,ender_pearl,end_crystal,arrow", "Item ids to count, separated by commas");
        addBooleanSetting("hideZero", true, "Leave out what you have none of");
        addNumberSetting("warning", 1, 0, 64, "Highlight a count at or below this");
    }

    @Override public void onDisable() { lines.clear(); tick = Integer.MIN_VALUE; }

    @Override public List<HudLine> getHudLines() {
        if (mc.player == null) return List.of();
        if (tick == mc.player.tickCount) return lines;
        tick = mc.player.tickCount;
        lines.clear();
        for (String raw : getStringSetting("items", "").split(",")) {
            Identifier id = Identifier.tryParse(raw.trim().toLowerCase(Locale.ROOT));
            if (raw.isBlank() || id == null) continue;
            var item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            if (item == null || lines.size() >= 16) continue;
            int count = mc.player.getInventory().countItem(item);
            if (count == 0 && getBooleanSetting("hideZero", true)) continue;
            lines.add(new HudLine(new ItemStack(item).getHoverName().getString() + " " + count,
                    count <= getNumberSetting("warning", 1) ? ClientUiTheme.WARNING : ClientUiTheme.TEXT));
        }
        return lines;
    }
}
