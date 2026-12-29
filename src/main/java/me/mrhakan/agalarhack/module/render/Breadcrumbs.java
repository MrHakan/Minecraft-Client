package me.mrhakan.agalarhack.module.render;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.BreadcrumbTrail;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** Draws the path the player has walked, in every dimension one of its own, until they leave the server. */
public class Breadcrumbs extends Module {
    /** The same numbers are another place in another dimension, so each has a trail that is there again on coming back. */
    private final Map<String, BreadcrumbTrail> trails = new LinkedHashMap<>();
    /** More dimensions than this at once only a server with worlds of its own has. */
    private static final int MOST_DIMENSIONS = 8;
    /** A network of servers hands players on without a disconnect. That is another world, whatever its name is. */
    private ClientPacketListener server;

    public Breadcrumbs() {
        super("Breadcrumbs", Category.RENDER, "Records and draws the path you have walked");
    }

    @Override
    public void selfSettings() {
        addNumberSetting("maxPoints", 1024, 16, BreadcrumbTrail.MAX_POINTS, "Maximum recorded path points");
        addNumberSetting("minDistance", 1.0, 0.25, 8.0, "Minimum distance between recorded points");
        addNumberSetting("duration", 0, 0, 3600, "Seconds a point is kept; 0 keeps them until the cap");
        addNumberSetting("red", 120.0, 0.0, 255.0, "Trail red channel");
        addNumberSetting("green", 220.0, 0.0, 255.0, "Trail green channel");
        addNumberSetting("blue", 255.0, 0.0, 255.0, "Trail blue channel");
        me.mrhakan.agalarhack.services.RainbowColors.registerSettings(this);
        addNumberSetting("alpha", 200.0, 32.0, 255.0, "Trail alpha channel");
        addBooleanSetting("fade", true, "Fade older points");
    }

    public List<BreadcrumbTrail.Point> points() {
        var trail = mc.level == null || server != mc.getConnection() ? null : trails.get(mc.level.dimension().identifier().toString());
        return trail == null ? List.of() : trail.snapshot();
    }

    @Override public void onEnable() { onDisable(); }
    @Override public void onDisable() { trails.clear(); server = null; }
    @Override public void onDisconnect() { onDisable(); }

    /** After a death and in another dimension it goes on, from another place. */
    @Override public void onWorldChanged(boolean ready) { trails.values().forEach(BreadcrumbTrail::interrupt); }

    @Override
    public void onUpdate() {
        if (mc.player == null || mc.level == null) return;
        if (server != mc.getConnection()) { trails.clear(); server = mc.getConnection(); }
        var trail = trail(mc.level.dimension().identifier().toString());
        trail.configure((int) getNumberSetting("maxPoints", 1024), getNumberSetting("minDistance", 1.0));
        long now = System.currentTimeMillis();
        trail.sample(mc.player.getX(), mc.player.getY(), mc.player.getZ(), now);
        long duration = (long) (getNumberSetting("duration", 0) * 1000);
        trail.expire(now, duration);
    }

    private BreadcrumbTrail trail(String dimension) {
        if (!trails.containsKey(dimension) && trails.size() >= MOST_DIMENSIONS) trails.remove(trails.keySet().iterator().next());
        return trails.computeIfAbsent(dimension, name -> new BreadcrumbTrail(1024, 1.0));
    }
}
