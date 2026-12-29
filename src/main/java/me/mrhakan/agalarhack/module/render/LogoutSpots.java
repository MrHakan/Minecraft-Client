package me.mrhakan.agalarhack.module.render;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.NotificationService;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Remembers where a player was standing when they left the game in view.
 *
 * <p>A player who walks out of range disappears from the world but stays in the player list. One who
 * logs out leaves both, which is what tells the two apart.
 */
public final class LogoutSpots extends Module {
    public LogoutSpots() { super("LogoutSpots", Category.RENDER, "Marks where players logged out near you"); }

    public record Spot(UUID id, String name, Vec3 position, AABB box, float health, String dimension) { }

    private static final int MAXIMUM = 64;
    private final Map<UUID, Spot> lastSeen = new HashMap<>(), spots = new LinkedHashMap<>();
    private ClientLevel seenIn;
    private ClientPacketListener server;

    @Override public void selfSettings() {
        addNumberSetting("range", 256, 16, 512, "Draw spots up to this far away");
        addBooleanSetting("notify", true, "Say so when somebody logs out");
        addBooleanSetting("throughWalls", true, "Draw the boxes through walls as well, and not only what is in sight");
        addBooleanSetting("label", true, "Show their name, health and distance");
        addNumberSetting("red", 242, 0, 255, "Marker red");
        addNumberSetting("green", 112, 0, 255, "Marker green");
        addNumberSetting("blue", 91, 0, 255, "Marker blue");
        addNumberSetting("alpha", 220, 0, 255, "Marker alpha");
    }

    @Override public void onEnable() { onDisable(); }
    @Override public void onDisable() { lastSeen.clear(); spots.clear(); seenIn = null; server = null; }
    /** The spots stay where they are through a death and a visit to another dimension. */
    @Override public void onWorldChanged(boolean ready) { }

    /**
     * Those who were in sight are forgotten with the world they were in: whether they left the server or this player
     * did, nobody can say. A network of servers hands players on without a disconnect, and there the spots are elsewhere.
     */
    private void follow() {
        if (mc.level != seenIn) lastSeen.clear();
        if (mc.getConnection() != server) spots.clear();
        seenIn = mc.level;
        server = mc.getConnection();
    }

    @Override public void onUpdate() {
        if (mc.level == null || mc.getConnection() == null) return;
        follow();
        String dimension = mc.level.dimension().identifier().toString();
        lastSeen.values().removeIf(seen -> {
            if (mc.getConnection().getPlayerInfo(seen.id()) != null) return false;
            while (spots.size() >= MAXIMUM) spots.remove(spots.keySet().iterator().next());
            spots.put(seen.id(), seen);
            if (getBooleanSetting("notify", true)) service(NotificationService.class).publish(NotificationService.Type.INFO, seen.name() + " logged out here");
            return true;
        });
        for (var player : mc.level.players()) {
            if (player == mc.player || mc.getConnection().getPlayerInfo(player.getUUID()) == null) continue;
            spots.remove(player.getUUID());
            lastSeen.put(player.getUUID(), new Spot(player.getUUID(), player.getName().getString(), player.position(), player.getBoundingBox(),
                    player.getHealth() + player.getAbsorptionAmount(), dimension));
        }
        // Somebody who only walked away and is still online is no longer where they were last seen.
        lastSeen.values().removeIf(seen -> mc.level.getPlayerByUUID(seen.id()) == null && mc.getConnection().getPlayerInfo(seen.id()) != null);
    }

    /** The spots in this dimension, for the overlay. */
    public List<Spot> spots() {
        if (mc.level == null) return List.of();
        String dimension = mc.level.dimension().identifier().toString();
        return spots.values().stream().filter(spot -> spot.dimension().equals(dimension)).toList();
    }
}
