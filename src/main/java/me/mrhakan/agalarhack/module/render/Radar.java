package me.mrhakan.agalarhack.module.render;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.managers.FriendManager;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** What the Radar HUD widget draws: everything the client already has loaded, seen from above with you facing up. */
public final class Radar extends Module {
    public Radar() { super("Radar", Category.RENDER, "A small map of the players and mobs around you"); }

    /** @param x to the right of the player, -1 to 1 @param y behind the player, -1 to 1 */
    public record Dot(double x, double y, int color) { }
    @Override public boolean showsItself() { return true; }

    @Override public void selfSettings() {
        addNumberSetting("range", 48, 16, 128, "Blocks from the middle to the edge");
        addBooleanSetting("players", true, "Show players");
        addBooleanSetting("hostile", true, "Show monsters");
        addBooleanSetting("passive", false, "Show animals and villagers");
        addBooleanSetting("items", false, "Show dropped items");
    }

    /** Turns an offset in the world into a place on a map whose top is where the player looks. */
    public static double[] rotate(double dx, double dz, float yaw) {
        double angle = Math.toRadians(yaw), sin = Math.sin(angle), cos = Math.cos(angle);
        return new double[] { -dx * cos - dz * sin, dx * sin - dz * cos };
    }

    public List<Dot> dots() {
        if (mc.player == null || mc.level == null) return List.of();
        double range = getNumberSetting("range", 48);
        List<Dot> dots = new ArrayList<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || dots.size() >= 256) continue;
            double dx = entity.getX() - mc.player.getX(), dz = entity.getZ() - mc.player.getZ();
            if (dx * dx + dz * dz > range * range) continue;
            Integer color = colorOf(entity);
            if (color == null) continue;
            double[] at = rotate(dx, dz, mc.player.getYRot());
            dots.add(new Dot(at[0] / range, at[1] / range, color));
        }
        return dots;
    }

    private Integer colorOf(Entity entity) {
        if (entity instanceof Player player) {
            if (!getBooleanSetting("players", true)) return null;
            return service(FriendManager.class).isFriend(player.getName().getString()) ? ClientUiTheme.SUCCESS : ClientUiTheme.TEXT;
        }
        if (entity instanceof ItemEntity) return getBooleanSetting("items", false) ? ClientUiTheme.WARNING : null;
        if (!(entity instanceof Mob)) return null;
        if (entity instanceof Enemy) return getBooleanSetting("hostile", true) ? ClientUiTheme.DANGER : null;
        return getBooleanSetting("passive", false) ? ClientUiTheme.MUTED : null;
    }
}
