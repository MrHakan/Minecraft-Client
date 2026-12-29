package me.mrhakan.agalarhack.managers;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import me.mrhakan.agalarhack.config.BoundedJsonFile;
import me.mrhakan.agalarhack.config.SafeFile;
import me.mrhakan.agalarhack.services.FileNotices;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Local-only friend list used by combat targeting. Names are persisted separately
 * from module settings so the existing module config schema stays compatible.
 */
public class FriendManager {
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final BoundedJsonFile<List<String>> file;
    /**
     * Case-insensitive key to the name as it was added, in insertion order.
     *
     * <p>Keyed rather than scanned because {@link #isFriend} is asked per player per frame by ESP,
     * Nametags and TargetHUD, and per candidate per tick by targeting. The scan it replaced lower-cased
     * every stored name on every one of those calls.
     */
    private final Map<String, String> friends = new LinkedHashMap<>();

    public FriendManager() {
        this(FabricLoader.getInstance().getConfigDir().resolve("agalarhack-friends.json"));
    }

    /** @param path the friend-list file */
    public FriendManager(Path path) {
        file = new BoundedJsonFile<>(path, 1024 * 1024, json -> gson.fromJson(json, new TypeToken<List<String>>() { }.getType()), gson::toJson);
    }

    /** A list that makes no sense is kept under another name. The first friend added would have been the end of it. */
    public synchronized void load() {
        try {
            var loaded = file.loadOrPutAside();
            friends.clear();
            for (String name : loaded.orElse(List.of())) if (isValidName(name)) friends.putIfAbsent(key(name), name.trim());
        } catch (IOException e) {
            FileNotices.tell("Your friend list could not be read. It is left as it is, and no change to it is saved.");
            me.mrhakan.agalarhack.AgalarHackClient.LOGGER.warn("[Agalar Hack] Failed to read friend list", e);
        }
    }

    public synchronized boolean add(String name) {
        refresh();
        if (!isValidName(name) || friends.containsKey(key(name))) {
            return false;
        }
        friends.put(key(name), name.trim());
        save();
        me.mrhakan.agalarhack.services.ClientServices.registry().find(me.mrhakan.agalarhack.services.NotificationService.class)
                .ifPresent(service -> service.publish(me.mrhakan.agalarhack.services.NotificationService.Type.SUCCESS, "Friend added: " + name.trim()));
        return true;
    }

    public synchronized boolean remove(String name) {
        refresh();
        if (name == null || friends.remove(key(name)) == null) {
            return false;
        }
        save();
        return true;
    }

    public synchronized int clear() {
        int count = friends.size();
        if (count > 0) {
            friends.clear();
            save();
        }
        return count;
    }

    /** Takes up the friends that another game from the same folder has added in the meantime. */
    private void refresh() {
        try {
            if (file.stale()) load();
        } catch (IOException e) {
            me.mrhakan.agalarhack.AgalarHackClient.LOGGER.warn("[Agalar Hack] Failed to look at the friend list", e);
        }
    }

    public synchronized boolean isFriend(String name) {
        return name != null && friends.containsKey(key(name));
    }

    public synchronized List<String> getFriends() {
        return List.copyOf(friends.values());
    }

    private void save() {
        try {
            file.save(new ArrayList<>(friends.values()));
        } catch (IOException e) {
            me.mrhakan.agalarhack.AgalarHackClient.LOGGER.warn("[Agalar Hack] Failed to write friend list", e);
            FileNotices.tell("Your friend list could not be saved: " + SafeFile.why(e));
        }
    }

    /** Allocation-free for an already-trimmed lower-case name, which is what most player names are. */
    private static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isValidName(String name) {
        if (name == null) {
            return false;
        }
        String trimmed = name.trim();
        return !trimmed.isEmpty() && trimmed.length() <= 64;
    }
}
