package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.module.render.Waypoints;
import me.mrhakan.agalarhack.services.nav.Flyer;
import me.mrhakan.agalarhack.services.nav.SearchPattern;
import me.mrhakan.agalarhack.services.scanning.StorageKind;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Flies a pattern over an area and notes down every place with a lot of storage in it.
 *
 * <p>Goes by the chunks the server sends anyway. It asks for nothing and opens nothing.
 */
public final class Scout {
    public static final String OWNER = "search";
    /** Finds closer together than this are one find. */
    private static final int APART = 64;

    /** @param score how much storage there is, counted by {@link #worth} */
    public record Find(int x, int y, int z, int score) { }

    private final Minecraft mc = Minecraft.getInstance();
    private final Flyer flyer;
    private final WaypointService waypoints;
    private final Map<Long, int[]> chunks = new HashMap<>();
    private final List<Find> finds = new ArrayList<>();
    private boolean searching;
    private int least, legs, done;

    public Scout(Flyer flyer, WaypointService waypoints) { this.flyer = flyer; this.waypoints = waypoints; }

    public boolean searching() { return searching; }
    public List<Find> finds() { return List.copyOf(finds); }
    /** Legs flown and legs there are. */
    public String progress() { return done + " of " + legs + " legs"; }

    /**
     * @param spacing how far apart two passes are
     * @param least   how much storage a place needs to be noted down
     * @return why it cannot start, or null
     */
    public String start(double radius, double spacing, int least) {
        String lacking = flyer.lacking();
        if (lacking != null) return lacking;
        var corners = SearchPattern.spiral(mc.player.getX(), mc.player.getZ(), radius, spacing);
        if (corners.isEmpty()) return "that is less than you can see from here";
        this.least = least;
        legs = corners.size();
        done = 0;
        chunks.clear();
        finds.clear();
        Iterator<SearchPattern.Corner> way = corners.iterator();
        SearchPattern.Corner first = way.next();
        searching = flyer.go(OWNER, first.x(), first.z(), null, () -> { done++; return way.hasNext() ? way.next() : null; });
        // What is loaded already was not sent again.
        for (int dx = -16; dx <= 16 && searching; dx++) for (int dz = -16; dz <= 16; dz++) {
            LevelChunk chunk = mc.level.getChunkSource().getChunkNow((mc.player.getBlockX() >> 4) + dx, (mc.player.getBlockZ() >> 4) + dz);
            if (chunk != null) saw(chunk);
        }
        return searching ? null : "you cannot take off right now";
    }

    public void stop() {
        if (!searching) return;
        searching = false;
        if (flyer.owns(OWNER)) flyer.stop();
    }

    public void tick() {
        if (!searching || flyer.owns(OWNER)) return;
        searching = false;
        String why = done >= legs ? null : flyer.lacking();
        MessageManager.sendMessagePrefix((done >= legs ? ChatFormatting.GREEN + "Search finished" : ChatFormatting.RED + "Search ended after " + progress() + (why == null ? "" : ": " + why))
                + ChatFormatting.GRAY + ", " + finds.size() + (finds.size() == 1 ? " place" : " places") + " noted down.");
    }

    /** How much a storage block says about somebody having been here. A shulker box never made itself. */
    private static int worth(StorageKind kind) {
        return switch (kind) { case SHULKER -> 5; case ENDER_CHEST -> 3; case CHEST, BARREL -> 1; default -> 0; };
    }

    /** Told of every chunk that arrives. */
    public void saw(LevelChunk chunk) {
        if (!searching || chunk.getLevel() != mc.level) return;
        int score = 0, height = 0, count = 0;
        for (var entry : chunk.getBlockEntities().entrySet()) {
            int worth = worth(StorageKind.of(StableIds.block(entry.getValue().getBlockState().getBlock())));
            if (worth == 0) continue;
            score += worth;
            height += entry.getKey().getY();
            count++;
        }
        int cx = chunk.getPos().x(), cz = chunk.getPos().z();
        if (count == 0) return;
        chunks.put(key(cx, cz), new int[] { score, height / count });
        // A base is rarely neat enough to stay within one chunk.
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) judge(cx + dx, cz + dz);
    }

    private void judge(int cx, int cz) {
        int[] here = chunks.get(key(cx, cz));
        if (here == null) return;
        int score = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) { int[] beside = chunks.get(key(cx + dx, cz + dz)); if (beside != null) score += beside[0]; }
        if (score < least) return;
        Find find = new Find((cx << 4) + 8, here[1], (cz << 4) + 8, score);
        for (int i = 0; i < finds.size(); i++) {
            if (Math.hypot(finds.get(i).x() - find.x(), finds.get(i).z() - find.z()) >= APART) continue;
            // Seen better now than before, but the same place.
            if (score > finds.get(i).score()) finds.set(i, new Find(finds.get(i).x(), finds.get(i).y(), finds.get(i).z(), score));
            return;
        }
        finds.add(find);
        waypoints.add(Waypoint.of("stash " + find.x() + " " + find.z(), find.x(), find.y(), find.z(), Waypoints.currentDimension(mc)));
        String what = "Storage at " + find.x() + ", " + find.y() + ", " + find.z() + " (score " + score + ")";
        ClientServices.require(NotificationService.class).publish(NotificationService.Type.SUCCESS, what);
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + what + ChatFormatting.GRAY + ", saved as a waypoint.");
    }

    private static long key(int cx, int cz) { return (long) cx << 32 ^ cz & 0xffffffffL; }
}
