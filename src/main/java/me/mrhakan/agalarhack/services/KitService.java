package me.mrhakan.agalarhack.services;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import me.mrhakan.agalarhack.config.BoundedJsonFile;
import me.mrhakan.agalarhack.config.KitCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Named lists of what to carry. A file that cannot be read is kept as it is, and not saved over. */
public final class KitService {
    private static final Logger LOGGER = LoggerFactory.getLogger(KitService.class);
    private final Map<String, Map<String, Integer>> kits = new LinkedHashMap<>();
    private final BoundedJsonFile<Map<String, Map<String, Integer>>> file;
    private boolean loaded;

    public KitService(Path path) { file = new BoundedJsonFile<>(path, KitCodec.MAX_BYTES, KitCodec::decode, KitCodec::encode); }

    public void load() {
        try {
            file.load().ifPresent(kits::putAll);
            loaded = true;
        } catch (IOException failure) { LOGGER.warn("Kits preserved; saving disabled until the file can be read", failure); }
    }

    public Map<String, Map<String, Integer>> all() { return java.util.Collections.unmodifiableMap(kits); }
    public Map<String, Integer> find(String name) { return kits.get(KitCodec.name(name)); }

    /** False when it could not be kept. */
    public boolean put(String raw, Map<String, Integer> items) {
        String name = KitCodec.name(raw);
        if (name == null || items.isEmpty() || !kits.containsKey(name) && kits.size() >= KitCodec.MAX_KITS) return false;
        kits.put(name, new LinkedHashMap<>(items));
        return save();
    }

    public boolean remove(String raw) { return kits.remove(KitCodec.name(raw)) != null && save(); }

    private boolean save() {
        if (!loaded) return false;
        try { file.save(kits); return true; }
        catch (IOException failure) { LOGGER.warn("Kits could not be saved", failure); return false; }
    }
}
