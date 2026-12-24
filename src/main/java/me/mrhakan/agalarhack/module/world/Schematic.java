package me.mrhakan.agalarhack.module.world;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.builder.Builder;
import me.mrhakan.agalarhack.services.builder.Site;
import net.minecraft.core.BlockPos;

/**
 * Shows what is still missing of the build loaded with {@code .build}, and sets how it is built.
 *
 * <p>The settings count whether this is on or not.
 */
public final class Schematic extends Module {
    private List<BlockPos> missing = List.of(), wrong = List.of();
    private int wait;

    public Schematic() { super("Schematic", Category.WORLD, "Shows what is missing of the build loaded with .build, and sets how .build start builds it"); }

    @Override public void selfSettings() {
        addNumberSetting("range", 12, 4, 32, "How far around you to show blocks that are missing or wrong");
        addNumberSetting("shown", 400, 50, 2000, "Most blocks to show at once");
        addBooleanSetting("clear", true, "Dig out what is in the way of the build. Never chests and the like");
        addBooleanSetting("chests", true, "Take what is missing from chests, barrels and shulker boxes near the site");
        addBooleanSetting("gather", true, "Dig up what is missing when it can be dug up: dirt, sand, stone, logs");
        addNumberSetting("delay", 2, 0, 10, "Ticks between two blocks");
    }

    public Builder.Preferences preferences() {
        return new Builder.Preferences(getBooleanSetting("clear", true), getBooleanSetting("chests", true), getBooleanSetting("gather", true), (int) getNumberSetting("delay", 2));
    }

    @Override public void onEnable() { wait = 0; }
    @Override public void onDisable() { missing = wrong = List.of(); }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || --wait > 0) return;
        wait = 10;
        Site site = service(Builder.class).site();
        if (site == null) { missing = wrong = List.of(); return; }
        List<BlockPos> absent = new ArrayList<>(), other = new ArrayList<>();
        int range = (int) getNumberSetting("range", 12), most = (int) getNumberSetting("shown", 400);
        BlockPos at = mc.player.blockPosition();
        // From the inside out, so that the nearest are shown when there are too many.
        for (int ring = 0; ring <= range && absent.size() + other.size() < most; ring++) {
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-ring, -ring, -ring), at.offset(ring, ring, ring))) {
                if (Math.max(Math.abs(pos.getX() - at.getX()), Math.max(Math.abs(pos.getY() - at.getY()), Math.abs(pos.getZ() - at.getZ()))) != ring || !site.contains(pos)) continue;
                switch (site.compare(mc.level, pos)) {
                    case MISSING -> absent.add(pos.immutable());
                    case WRONG, KEPT -> other.add(pos.immutable());
                    default -> { }
                }
                if (absent.size() + other.size() >= most) break;
            }
        }
        missing = absent;
        wrong = other;
    }

    public List<BlockPos> missing() { return missing; }
    public List<BlockPos> wrong() { return wrong; }
    public Site site() { return service(Builder.class).site(); }
}
