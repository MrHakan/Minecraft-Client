package me.mrhakan.agalarhack.module.world;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import me.mrhakan.agalarhack.events.ClientEvents;
import me.mrhakan.agalarhack.events.EventBus;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Tells chunks that have just been made from those somebody has been to before.
 *
 * <p>Water and lava give it away. A spring in fresh country has not run yet, so the first thing the
 * server sends after the chunk is the liquid starting to flow. Where somebody has been it had time
 * to, and the chunk arrives with it flowing already. A chunk with no spring in it says nothing.
 */
public final class NewChunks extends Module {
    public enum Kind { NEW, OLD }

    private static final int MOST = 30_000;

    private final Map<Long, Kind> chunks = new LinkedHashMap<>(256, 0.75f, false) {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, Kind> eldest) { return size() > MOST; }
    };
    private EventBus.Subscription loaded, updated;
    private ClientLevel of;

    public NewChunks() { super("NewChunks", Category.WORLD, "Marks chunks nobody has been to, and those somebody has, by whether water and lava had started to flow"); }

    @Override public void selfSettings() {
        addBooleanSetting("new", true, "Mark chunks that were just made, in red");
        addBooleanSetting("old", true, "Mark chunks somebody has been to, in green");
        addNumberSetting("range", 12, 2, 32, "How far to draw them, in chunks");
        addNumberSetting("height", 0, -64, 320, "Height to draw them at; 0 follows your feet");
    }

    @Override public void onEnable() {
        close();
        EventBus events = service(EventBus.class);
        loaded = events.subscribe(ClientEvents.ChunkLoaded.class, "new-chunks", 0, event -> {
            if (here(event.level()) && flowing(event.chunk())) chunks.put(event.chunk().getPos().pack(), Kind.OLD);
        });
        updated = events.subscribe(ClientEvents.BlockUpdated.class, "new-chunks", 0, event -> {
            if (!flows(event.state()) || !here(event.level())) return;
            chunks.putIfAbsent(ChunkPos.pack(event.pos().getX() >> 4, event.pos().getZ() >> 4), Kind.NEW);
        });
    }

    @Override public void onDisable() { close(); chunks.clear(); of = null; }
    @Override public void onDisconnect() { chunks.clear(); of = null; }
    /** The first chunks come before the world is called ready, and are worth no less for that. */
    @Override public void onWorldChanged(boolean ready) { }

    /** Whether this is the world one is in. What was known of another one is forgotten. */
    private boolean here(ClientLevel level) {
        if (level == null || level != mc.level) return false;
        if (level != of) { chunks.clear(); of = level; }
        return true;
    }

    private void close() {
        if (loaded != null) loaded.close();
        if (updated != null) updated.close();
        loaded = updated = null;
    }

    @Override public void onUpdate() {
        setDisplayName(chunks.isEmpty() ? null : "NewChunks [" + chunks.values().stream().filter(kind -> kind == Kind.NEW).count() + "]");
    }

    /** What is known of a chunk, or null. */
    public Kind kind(int x, int z) { return chunks.get(ChunkPos.pack(x, z)); }

    public List<Map.Entry<Long, Kind>> known() { return List.copyOf(chunks.entrySet()); }

    private static boolean flows(BlockState state) { return !state.getFluidState().isEmpty() && !state.getFluidState().isSource(); }

    private static boolean flowing(LevelChunk chunk) {
        for (LevelChunkSection section : chunk.getSections()) {
            // The palette says at once whether there can be any, and mostly there cannot.
            if (section.hasOnlyAir() || !section.maybeHas(NewChunks::flows)) continue;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) if (flows(section.getBlockState(x, y, z))) return true;
        }
        return false;
    }
}
