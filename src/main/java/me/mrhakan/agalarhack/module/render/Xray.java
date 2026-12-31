package me.mrhakan.agalarhack.module.render;

import java.util.Set;
import java.util.stream.Collectors;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ItemIdList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * Draws only the blocks on a list, fully lit, and leaves out the rest of the world.
 *
 * <p>It shows what the server sent. One that hides its ores until they are dug free shows nothing here.
 */
public final class Xray extends Module {
    /** What to draw, or null while everything is. Read by the threads that build the world's meshes. */
    private static volatile Set<Block> visible;

    private String built = "";

    public Xray() { super("Xray", Category.RENDER, "Draws only ores and other blocks on a list, and nothing in front of them. Does nothing with Sodium installed"); }

    @Override public void selfSettings() {
        addBooleanSetting("ores", true, "Every ore, ancient debris and raw metal blocks");
        addBooleanSetting("storage", true, "Chests, barrels, shulker boxes and spawners");
        addBooleanSetting("lava", true, "Lava, so that you see what you dig towards");
        settings.addStringSetting("blocks", "", "More blocks to draw, by their ids and separated by commas");
    }

    /** Sodium builds the world's meshes itself and asks nobody. Without a word, this looks like a server that hides its ores. */
    @Override public void onEnable() {
        if (mc.player != null && net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium"))
            me.mrhakan.agalarhack.managers.MessageManager.sendMessagePrefix(net.minecraft.ChatFormatting.YELLOW + "Xray does nothing while Sodium is installed, which draws the world its own way.");
    }

    @Override public void onDisable() { show(null); built = ""; }
    @Override public void onDisconnect() { visible = null; built = ""; }

    @Override public void onUpdate() {
        String wanted = getBooleanSetting("ores", true) + "|" + getBooleanSetting("storage", true) + "|" + getBooleanSetting("lava", true) + "|" + getStringSetting("blocks", "");
        if (wanted.equals(built)) return;
        built = wanted;
        Set<Block> chosen = BuiltInRegistries.BLOCK.stream().filter(this::chosen).collect(Collectors.toSet());
        for (String id : ItemIdList.parse(getStringSetting("blocks", ""))) BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).ifPresent(chosen::add);
        show(Set.copyOf(chosen));
    }

    private boolean chosen(Block block) {
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (getBooleanSetting("ores", true) && (name.endsWith("_ore") || name.equals("ancient_debris") || name.startsWith("raw_") && name.endsWith("_block"))) return true;
        if (getBooleanSetting("storage", true) && (name.endsWith("chest") || name.equals("barrel") || name.endsWith("shulker_box") || name.endsWith("spawner"))) return true;
        return getBooleanSetting("lava", true) && name.equals("lava");
    }

    private void show(Set<Block> blocks) {
        visible = blocks;
        if (mc.level != null && mc.levelExtractor != null) mc.levelExtractor.allChanged();
    }

    public static boolean active() { return visible != null; }
    public static boolean shows(Block block) { Set<Block> now = visible; return now == null || now.contains(block); }
}
