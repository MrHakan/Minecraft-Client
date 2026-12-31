package me.mrhakan.agalarhack.managers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.config.BoundedJsonFile;
import me.mrhakan.agalarhack.config.ProfileBindingCodec;
import me.mrhakan.agalarhack.config.SafeFile;
import me.mrhakan.agalarhack.services.FileNotices;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Named client snapshots with optional automatic server-address binding. */
public class ProfileManager {
    /**
     * Profiles are the only store that had no version marker, which meant a profile written by a
     * later client would be loaded as if it were current and silently re-saved in today's shape.
     */
    public static final int PROFILE_SCHEMA_VERSION = 1;

    public static final class ProfileData {
        /** Absent in every profile written before this field existed, which is version 1 by definition. */
        public int schemaVersion = PROFILE_SCHEMA_VERSION;

        public Map<String, Settings> modules = new LinkedHashMap<>();
        public Settings targetPolicy;
        public Map<String, HudLayoutManager.WidgetState> hud = new LinkedHashMap<>();
        /**
         * Optional, so a profile written before descriptions existed still loads, and one written
         * now still loads in a client that does not know about them.
         */
        public me.mrhakan.agalarhack.config.ProfileMetadata meta;
    }

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Path dir = FabricLoader.getInstance().getConfigDir().resolve("agalarhack-profiles");
    private final Path bindingsPath = FabricLoader.getInstance().getConfigDir().resolve("agalarhack-server-profiles.json");
    private final Map<String, String> serverBindings = new LinkedHashMap<>();
    private final Map<String, String> dimensionBindings = new LinkedHashMap<>();
    private final Path dimensionBindingsPath =
            FabricLoader.getInstance().getConfigDir().resolve("agalarhack-dimension-profiles.json");
    /** Binding files retain their legacy JSON map shape but are bounded and write-guarded. */
    private static final int BINDING_FILE_LIMIT = 128 * 1024;
    private final BoundedJsonFile<Map<String, String>> serverBindingFile = new BoundedJsonFile<>(
            bindingsPath, BINDING_FILE_LIMIT, ProfileBindingCodec::decode, ProfileBindingCodec::encode);
    private final BoundedJsonFile<Map<String, String>> dimensionBindingFile = new BoundedJsonFile<>(
            dimensionBindingsPath, BINDING_FILE_LIMIT, ProfileBindingCodec::decode, ProfileBindingCodec::encode);
    private String activeProfile = "";
    /**
     * The profile in use here because this server or dimension is bound to it, or empty. What the player changes while it is
     * goes into it, or it would all be gone the next time they come here. And everything as it was when that began.
     */
    private String kept = "", keptFrom = "";
    private String observedServer = "";
    private String observedDimension = "";

    public void loadBindings() {
        loadBindingFile(serverBindingFile, serverBindings, true);
        loadBindingFile(dimensionBindingFile, dimensionBindings, false);
    }

    /**
     * @param normaliseKeys server addresses need normalising; dimension ids are already canonical
     *                      and lower-casing an id would be wrong for a namespaced key
     */
    private void loadBindingFile(BoundedJsonFile<Map<String, String>> file,
            Map<String, String> into, boolean normaliseKeys) {
        try {
            var loaded = file.load();
            Map<String, String> candidate = new LinkedHashMap<>();
            loaded.ifPresent(values -> values.forEach((key, profile) -> {
                String canonical = normaliseKeys ? normalizeServer(key) : key;
                if (canonical != null && !canonical.isBlank()) {
                    candidate.put(canonical, profile);
                }
            }));
            // Publish only a successfully decoded snapshot. A malformed or oversized file leaves
            // the previous in-memory map intact and BoundedJsonFile disables later writes, so a
            // bind command cannot silently overwrite the user's source of truth.
            into.clear();
            into.putAll(candidate);
            if (loaded.isEmpty()) {
                file.save(Map.of());
            }
        } catch (IOException failure) {
            AgalarHackClient.LOGGER.warn("Failed to load profile bindings", failure);
        }
    }

    /**
     * Auto-switches on a new server, and then on a new dimension.
     *
     * <p>Dimension is checked second and so wins where both apply, because it is the more specific
     * of the two: binding a profile to the nether is a statement about the nether on every server,
     * and it would be useless if the server binding reapplied over it on arrival.
     */
    public void tick(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        if (mc.getCurrentServer() != null) {
            String server = normalizeServer(mc.getCurrentServer().ip);
            if (!server.isBlank() && !server.equals(observedServer)) {
                observedServer = server;
                autoLoad(serverBindings.get(server), "server " + server);
            }
        }
        String dimension = mc.level.dimension().identifier().toString();
        if (!dimension.equals(observedDimension)) {
            observedDimension = dimension;
            autoLoad(dimensionBindings.get(dimension), "dimension " + dimension);
        }
    }

    /** Never throws at the caller: a bad binding must not break joining a world. */
    private void autoLoad(String profile, String because) {
        if (profile == null || !exists(profile)) {
            return;
        }
        try {
            keepChanges();
            load(profile);
            keep(profile, live());
            AgalarHackClient.LOGGER.info("Auto-loaded profile '{}' for {}", profile, because);
        } catch (RuntimeException failure) {
            AgalarHackClient.LOGGER.warn("Could not auto-load profile '{}' for {}", profile, because, failure);
        }
    }

    public void onDisconnect() {
        keepChanges();
        observedServer = "";
        observedDimension = "";
    }

    private void keep(String profile, String from) {
        kept = profile;
        keptFrom = from;
    }

    /** What is set now is no longer the profile that is bound here, as after a panic, and is not to be kept in it. */
    public void letGo() { keep("", ""); }

    private void keepChanges() {
        String profile = kept;
        String from = keptFrom;
        letGo();
        try {
            if (!exists(profile) || live().equals(from)) return;
            save(profile);
            AgalarHackClient.LOGGER.info("Kept what was changed in profile '{}'", profile);
        } catch (RuntimeException failure) {
            AgalarHackClient.LOGGER.warn("Could not keep what was changed in profile '{}'", profile, failure);
            FileNotices.tell("What you changed could not be kept in the profile " + profile + ": " + failure.getMessage());
        }
    }

    private ProfileData capture() {
        ProfileData data = new ProfileData();
        data.modules = AgalarHackClient.SETTINGS_MANAGER.captureSettings();
        data.targetPolicy = deepCopy(AgalarHackClient.TARGET_POLICY.getSettings(), Settings.class);
        data.hud = AgalarHackClient.HUD_LAYOUT.snapshot();
        return data;
    }

    /** Everything a profile holds, as it is now, to see whether anything has been changed. When a module was last switched is no change. */
    private String live() {
        ProfileData data = capture();
        data.modules.values().forEach(settings -> settings.settings.remove("lastUsed"));
        return gson.toJson(data);
    }

    public void save(String name) {
        validateName(name);
        ProfileData data = capture();
        ProfileData before = exists(name) ? before(name) : null;
        if (before != null) {
            // What it is for stays with it, and so do the settings of an add-on that is not here today.
            data.meta = before.meta;
            before.modules.forEach(data.modules::putIfAbsent);
        }
        writeProfile(name, data, true);
        activeProfile = name;
        if (name.equalsIgnoreCase(kept)) keep(name, live());
        else letGo();
    }

    /** The profile that is about to be written over. One that cannot be read is kept under another name. */
    private ProfileData before(String name) {
        try {
            return readProfile(name);
        } catch (IllegalArgumentException unreadable) {
            try {
                FileNotices.tell("The old profile " + name + " could not be read. It is kept as " + SafeFile.putAside(profilePath(name)).getFileName() + ".");
                return null;
            } catch (IOException e) {
                throw new IllegalStateException("The old profile " + name + " can neither be read nor moved away: " + e.getMessage(), e);
            }
        }
    }

    public void load(String name) {
        ProfileData data = readProfile(name);
        // Loaded once more, it is to be as it was saved, without what has been changed since.
        if (!name.equalsIgnoreCase(kept)) keepChanges();
        AgalarHackClient.SETTINGS_MANAGER.applySettings(data.modules);
        AgalarHackClient.TARGET_POLICY.applySnapshot(data.targetPolicy);
        AgalarHackClient.HUD_LAYOUT.applySnapshot(data.hud);
        activeProfile = name;
        if (!kept.isEmpty()) keep(name, live());
        me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.services.NotificationService.class)
                .publish(me.mrhakan.agalarhack.services.NotificationService.Type.SUCCESS, "Profile loaded: " + name);
    }

    /**
     * Applies only the parts of a profile the selection names.
     *
     * <p>Everything outside the selection is left exactly as it is, including which modules are on,
     * so this never becomes a whole-profile load with extra steps.
     *
     * <p>The active profile name is deliberately not changed: after a partial load the live config
     * matches no stored profile, and claiming otherwise would make the next {@code save} overwrite a
     * profile the player never fully loaded.
     *
     * @return a human-readable summary of what was applied
     */
    public String loadPartial(String name, me.mrhakan.agalarhack.config.ProfileSelection selection) {
        ProfileData data = readProfile(name);
        if (selection == null || selection.isEverything()) {
            load(name);
            return "everything";
        }
        List<String> parts = new java.util.ArrayList<>();
        List<String> modules = AgalarHackClient.SETTINGS_MANAGER.applyPartialSettings(data.modules, selection);
        if (!modules.isEmpty() && selection.selectsModuleSettings()) {
            parts.add(modules.size() + (modules.size() == 1 ? " module" : " modules"));
        }
        if (selection.includesKeybinds()) {
            parts.add("keybinds");
        }
        if (selection.includesTargetPolicy() && data.targetPolicy != null) {
            AgalarHackClient.TARGET_POLICY.applySnapshot(data.targetPolicy);
            parts.add("target policy");
        }
        if (selection.includesHud() && data.hud != null) {
            AgalarHackClient.HUD_LAYOUT.applySnapshot(data.hud);
            parts.add("HUD layout");
        }
        return parts.isEmpty() ? "nothing" : String.join(", ", parts);
    }

    /**
     * Compares two stored profiles, or a stored profile against the live configuration.
     *
     * @param right the profile to compare to, or null for the current live settings
     */
    public List<me.mrhakan.agalarhack.config.ProfileDiff.Change> diff(String left, String right) {
        Map<String, Map<String, Object>> from = moduleValues(readProfile(left).modules);
        Map<String, Map<String, Object>> to = right == null
                ? moduleValues(AgalarHackClient.SETTINGS_MANAGER.captureSettings())
                : moduleValues(readProfile(right).modules);
        return me.mrhakan.agalarhack.config.ProfileDiff.compare(from, to);
    }

    /** Unwraps the raw value maps the diff works on; a Settings with no values contributes an empty map. */
    private static Map<String, Map<String, Object>> moduleValues(Map<String, Settings> modules) {
        Map<String, Map<String, Object>> values = new LinkedHashMap<>();
        if (modules == null) return values;
        modules.forEach((module, settings) ->
                values.put(module, settings == null || settings.settings == null ? Map.of() : settings.settings));
        return values;
    }

    public boolean delete(String name) {
        validateName(name);
        try {
            boolean deleted = Files.deleteIfExists(profilePath(name));
            if (deleted) {
                serverBindings.entrySet().removeIf(entry -> entry.getValue().equalsIgnoreCase(name));
                saveBindings();
                // Dimension bindings are maintained here for the same reason server bindings are:
                // a binding left pointing at a deleted profile does nothing today, because an
                // auto-load checks the profile exists, and then quietly comes back to life the day
                // somebody creates a profile that happens to reuse the name.
                if (dimensionBindings.entrySet().removeIf(entry -> entry.getValue().equalsIgnoreCase(name))) {
                    saveBindingFile(dimensionBindingFile, dimensionBindings);
                }
                if (activeProfile.equalsIgnoreCase(name)) {
                    activeProfile = "";
                }
                if (kept.equalsIgnoreCase(name)) letGo();
            }
            return deleted;
        } catch (IOException e) {
            throw new IllegalStateException("Could not delete profile: " + e.getMessage(), e);
        }
    }

    /** Returns validated canonical profile JSON suitable for clipboard export. */
    public String exportJson(String name) {
        return gson.toJson(readProfile(name));
    }

    /**
     * Imports a complete snapshot from JSON under a new local profile name.
     *
     * <p>The clipboard may just as well hold a copied theme, which is JSON too. Gson takes any object for a
     * profile without modules, and loading one of those switches everything off and clears every key. So it
     * has to have modules in it, and it never takes the place of a profile that is there.
     */
    public void importJson(String name, String json) {
        validateName(name);
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Clipboard/profile JSON is empty.");
        }
        final ProfileData data;
        try {
            data = gson.fromJson(json, ProfileData.class);
        } catch (JsonSyntaxException e) {
            throw new IllegalArgumentException("Invalid profile JSON: " + e.getMessage());
        }
        if (data != null && (data.modules == null || data.modules.isEmpty())) {
            throw new IllegalArgumentException("That is not a profile: there are no modules in it.");
        }
        validateProfileData(data);
        sanitizeImportedData(data);
        writeProfile(name, data, false);
    }

    public void duplicate(String source, String target) {
        validateName(source);
        validateName(target);
        if (exists(target)) {
            throw new IllegalArgumentException("Target profile already exists: " + target);
        }
        writeProfile(target, readProfile(source), false);
    }

    public void rename(String source, String target) {
        validateName(source);
        validateName(target);
        if (!exists(source)) {
            throw new IllegalArgumentException("Profile does not exist: " + source);
        }
        if (exists(target)) {
            throw new IllegalArgumentException("Target profile already exists: " + target);
        }
        try {
            Files.createDirectories(dir);
            Files.move(profilePath(source), profilePath(target), StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
            try {
                Files.move(profilePath(source), profilePath(target));
            } catch (IOException e) {
                throw new IllegalStateException("Could not rename profile: " + e.getMessage(), e);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not rename profile: " + e.getMessage(), e);
        }

        serverBindings.replaceAll((server, profile) -> profile.equalsIgnoreCase(source) ? target : profile);
        saveBindings();
        // The same rewrite for dimension bindings. Leaving them behind was a silent failure rather
        // than a visible one: the binding still named the old profile, nothing exists under that
        // name any more, and an auto-load skips a profile that does not exist - so a renamed
        // profile's dimension binding simply stopped firing, with no error and no log line.
        dimensionBindings.replaceAll((dimension, profile) -> profile.equalsIgnoreCase(source) ? target : profile);
        saveBindingFile(dimensionBindingFile, dimensionBindings);
        if (activeProfile.equalsIgnoreCase(source)) {
            activeProfile = target;
        }
        if (kept.equalsIgnoreCase(source)) keep(target, keptFrom);
    }

    public List<String> list() {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        try (var stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".json"))
                    .map(name -> name.substring(0, name.length() - 5))
                    .sorted(Comparator.naturalOrder())
                    .forEach(names::add);
        } catch (IOException e) {
            me.mrhakan.agalarhack.AgalarHackClient.LOGGER.warn("[Agalar Hack] Could not list profiles: " + e.getMessage());
        }
        return names;
    }

    public boolean exists(String name) {
        return isValidName(name) && Files.isRegularFile(profilePath(name));
    }

    public void bindCurrentServer(Minecraft mc, String profile) {
        validateName(profile);
        if (!exists(profile)) {
            throw new IllegalArgumentException("Profile does not exist: " + profile);
        }
        String server = currentServer(mc);
        ensureBindingCapacity(serverBindings, server);
        serverBindings.put(server, profile);
        saveBindings();
        if (profile.equalsIgnoreCase(activeProfile)) keep(profile, "");
    }

    public boolean unbindCurrentServer(Minecraft mc) {
        String profile = serverBindings.remove(currentServer(mc));
        if (profile == null) return false;
        saveBindings();
        if (profile.equalsIgnoreCase(kept)) letGo();
        return true;
    }

    public String getBoundProfile(Minecraft mc) {
        if (mc == null || mc.getCurrentServer() == null) {
            return null;
        }
        return serverBindings.get(normalizeServer(mc.getCurrentServer().ip));
    }

    public void bindCurrentDimension(Minecraft mc, String profile) {
        validateName(profile);
        if (!exists(profile)) {
            throw new IllegalArgumentException("Profile does not exist: " + profile);
        }
        String dimension = currentDimension(mc);
        if (dimension == null) {
            throw new IllegalArgumentException("Join a world first.");
        }
        ensureBindingCapacity(dimensionBindings, dimension);
        dimensionBindings.put(dimension, profile);
        saveBindingFile(dimensionBindingFile, dimensionBindings);
        if (profile.equalsIgnoreCase(activeProfile)) keep(profile, "");
    }

    public boolean unbindCurrentDimension(Minecraft mc) {
        String dimension = currentDimension(mc);
        String profile = dimension == null ? null : dimensionBindings.remove(dimension);
        if (profile == null) return false;
        saveBindingFile(dimensionBindingFile, dimensionBindings);
        if (profile.equalsIgnoreCase(kept)) letGo();
        return true;
    }

    public String getDimensionProfile(Minecraft mc) {
        String dimension = currentDimension(mc);
        return dimension == null ? null : dimensionBindings.get(dimension);
    }

    public Map<String, String> getDimensionBindings() {
        return Map.copyOf(dimensionBindings);
    }

    private static String currentDimension(Minecraft mc) {
        return mc == null || mc.level == null ? null : mc.level.dimension().identifier().toString();
    }

    /** Metadata for one profile, or null when it has none; never throws for a missing profile. */
    public me.mrhakan.agalarhack.config.ProfileMetadata metadata(String name) {
        if (!exists(name)) return null;
        try {
            var meta = readProfile(name).meta;
            return meta == null ? null : meta.sanitised();
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /**
     * Sets the description and tags, leaving the settings alone.
     *
     * <p>Reads and rewrites the whole profile rather than patching the file, so a description can
     * never be written into a profile that would not have loaded.
     */
    public void describe(String name, String description, String tags) {
        ProfileData data = readProfile(name);
        long now = System.currentTimeMillis();
        var existing = data.meta;
        var updated = me.mrhakan.agalarhack.config.ProfileMetadata.of(description, tags, now);
        // Keep the original creation time; only the edit is new.
        if (existing != null && existing.createdAt > 0) updated.createdAt = existing.createdAt;
        data.meta = updated;
        writeProfile(name, data, true);
    }

    /** @return matching profile names in the same order {@link #list()} gives them */
    public List<String> search(String query) {
        List<String> matches = new ArrayList<>();
        for (String name : list()) {
            if (me.mrhakan.agalarhack.config.ProfileMetadata.matches(name, metadata(name), query)) {
                matches.add(name);
            }
        }
        return List.copyOf(matches);
    }

    public String getActiveProfile() {
        return activeProfile;
    }

    public Map<String, String> getServerBindings() {
        return Map.copyOf(serverBindings);
    }

    private ProfileData readProfile(String name) {
        validateName(name);
        Path path = profilePath(name);
        if (!Files.isRegularFile(path)) {
            throw new IllegalArgumentException("Profile does not exist: " + name);
        }
        try {
            // Parsed as a tree first so the version is checked before Gson coerces anything: a
            // profile from a later client must be left alone, not loaded and written back in
            // today's shape. One read, then both checks work off the same tree.
            var root = com.google.gson.JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
            if (!root.isJsonObject()) throw new IllegalArgumentException("Profile is empty or invalid.");
            me.mrhakan.agalarhack.config.SchemaVersions.require(
                    root.getAsJsonObject(), PROFILE_SCHEMA_VERSION, "profile");
            ProfileData data = gson.fromJson(root, ProfileData.class);
            validateProfileData(data);
            return data;
        } catch (JsonSyntaxException e) {
            throw new IllegalArgumentException("Profile JSON is invalid: " + name);
        } catch (IOException e) {
            throw new IllegalStateException("Could not load profile: " + e.getMessage(), e);
        }
    }

    private void writeProfile(String name, ProfileData data, boolean overwrite) {
        validateName(name);
        validateProfileData(data);
        if (!overwrite && exists(name)) {
            throw new IllegalArgumentException("Profile already exists: " + name);
        }
        try {
            SafeFile.write(profilePath(name), gson.toJson(data).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Could not save profile: " + SafeFile.why(e), e);
        }
    }

    private void validateProfileData(ProfileData data) {
        if (data == null) {
            throw new IllegalArgumentException("Profile is empty or invalid.");
        }
        // Gson leaves the field at 0 when the JSON omits it, which is every pre-versioning profile.
        if (data.schemaVersion <= 0) {
            data.schemaVersion = PROFILE_SCHEMA_VERSION;
        }
        if (data.schemaVersion > PROFILE_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Profile was written by a newer version");
        }
        if (data.modules == null) {
            data.modules = new LinkedHashMap<>();
        }
        if (data.hud == null) {
            data.hud = new LinkedHashMap<>();
        }
        // A hand-edited or older file can hold anything; bring it back inside the documented bounds
        // rather than letting an unbounded description reach a chat line.
        if (data.meta != null) {
            data.meta = data.meta.sanitised();
        }
    }

    private void sanitizeImportedData(ProfileData data) {
        data.modules.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        for (Settings settings : data.modules.values()) {
            if (settings.settings == null) {
                settings.settings = new LinkedHashMap<>();
            }
        }
        data.hud.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        if (data.targetPolicy != null && data.targetPolicy.settings == null) {
            data.targetPolicy.settings = new LinkedHashMap<>();
        }
    }

    private String currentServer(Minecraft mc) {
        if (mc == null || mc.getCurrentServer() == null || mc.getCurrentServer().ip == null) {
            throw new IllegalStateException("You are not connected to a multiplayer server.");
        }
        return normalizeServer(mc.getCurrentServer().ip);
    }

    private void saveBindingFile(BoundedJsonFile<Map<String, String>> file,
            Map<String, String> bindings) {
        try {
            file.save(bindings);
        } catch (IOException | IllegalArgumentException failure) {
            AgalarHackClient.LOGGER.warn("Could not save profile bindings", failure);
        }
    }

    private static void ensureBindingCapacity(Map<String, String> bindings, String key) {
        if (!bindings.containsKey(key) && bindings.size() >= ProfileBindingCodec.MAX_BINDINGS) {
            throw new IllegalStateException("Profile binding limit reached ("
                    + ProfileBindingCodec.MAX_BINDINGS + ")");
        }
    }

    private void saveBindings() {
        saveBindingFile(serverBindingFile, serverBindings);
    }

    private Path profilePath(String name) {
        return dir.resolve(name + ".json");
    }

    private void validateName(String name) {
        if (!isValidName(name)) {
            throw new IllegalArgumentException("Profile name must be 1-32 characters: letters, digits, dot, dash or underscore.");
        }
    }

    private boolean isValidName(String name) {
        return name != null && name.matches("[A-Za-z0-9._-]{1,32}");
    }

    private String normalizeServer(String server) {
        return server == null ? "" : server.trim().toLowerCase(Locale.ROOT);
    }

    private <T> T deepCopy(T value, Class<T> type) {
        return gson.fromJson(gson.toJson(value), type);
    }
}