package me.mrhakan.agalarhack.managers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.config.ConfigMerge;
import me.mrhakan.agalarhack.config.SafeFile;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.FileNotices;
import net.fabricmc.loader.api.FabricLoader;

public class SettingsManager {
    private static final int LIMIT = 4 * 1024 * 1024;

    private boolean writable = true;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Path configPath = FabricLoader.getInstance().getConfigDir().resolve("agalarhack.json");
    /** The modules in the file, those of missing add-ons included, and the file itself, as they were read or written last. */
    private JsonObject inFile = new JsonObject();
    private byte[] known;
    /** The modules of this game as they were then. What is different from it now is what the player has changed since. */
    private JsonObject written;
    private boolean failing, toldOfAnother;

    private Map<String, Settings> readSettings() {
        writable = true;
        inFile = new JsonObject();
        known = null;
        written = null;
        if (!Files.isRegularFile(configPath)) return Map.of();

        try {
            takeUp(read());
            Map<String, Settings> loaded = gson.fromJson(inFile, new TypeToken<Map<String, Settings>>() { }.getType());
            if (loaded != null) return loaded;
        } catch (ConfigCodec.UnsupportedVersionException e) {
            writable = false;
            AgalarHackClient.LOGGER.error("Cannot load config", e);
            FileNotices.tell("Your settings are from a newer version of this mod. They are left as they are, and nothing you change now is saved.");
        } catch (com.google.gson.JsonParseException | IllegalArgumentException e) {
            AgalarHackClient.LOGGER.error("Malformed config", e);
            inFile = new JsonObject();
            writable = putBrokenAside("Your settings were broken and begin anew.");
        } catch (IOException e) {
            writable = false;
            AgalarHackClient.LOGGER.error("Cannot read config; writes are disabled to preserve it", e);
            FileNotices.tell("Your settings could not be read. They are left as they are, and nothing you change now is saved.");
        }
        return Map.of();
    }

    private byte[] read() throws IOException {
        if (Files.size(configPath) > LIMIT) throw new IOException("Config exceeds 4 MiB limit");
        return Files.readAllBytes(configPath);
    }

    private void takeUp(byte[] bytes) {
        inFile = ConfigCodec.modules(com.google.gson.JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)));
        known = bytes;
    }

    /**
     * Saves what is different from the last time, over whatever is in the file; see {@link ConfigMerge}. Nothing gets out of
     * here but a word to the player: this is called for every key that switches a module, and an exception on that way
     * would be the end of all of them.
     */
    public void updateSettings() {
        if (!writable) return;
        try {
            JsonObject now = gson.toJsonTree(captureSettings()).getAsJsonObject();
            boolean another = takeUpAnother();
            JsonObject next = inFile.deepCopy();
            ConfigMerge.lay(next, written, now);
            byte[] bytes = gson.toJson(ConfigCodec.encode(next)).getBytes(StandardCharsets.UTF_8);
            if (!Arrays.equals(bytes, known) || Files.notExists(configPath)) SafeFile.write(configPath, bytes);
            inFile = next;
            known = bytes;
            written = now;
            failing = false;
            if (another && !toldOfAnother) FileNotices.tell("Another game from the same folder saves its settings as well. What you change is saved in both, and for the same setting the last one counts.");
            toldOfAnother |= another;
        } catch (IOException | RuntimeException e) {
            AgalarHackClient.LOGGER.warn("[Agalar Hack] Failed to write config", e);
            if (!failing) FileNotices.tell("Your settings cannot be saved: " + SafeFile.why(e) + ". What you change now is gone after this game.");
            failing = true;
        }
    }

    /** Reads the file again if somebody else has written it since. */
    private boolean takeUpAnother() throws IOException {
        if (known == null || !Files.isRegularFile(configPath)) return false;
        byte[] there = read();
        if (Arrays.equals(there, known)) return false;
        try {
            takeUp(there);
        } catch (ConfigCodec.UnsupportedVersionException e) {
            writable = false;
            throw new IOException("a newer version of this mod uses the same folder", e);
        } catch (com.google.gson.JsonParseException | IllegalArgumentException e) {
            if (!putBrokenAside("The file with your settings was broken by something else and is written anew.")) throw new IOException("the file is broken and cannot be moved away", e);
            return false;
        }
        return true;
    }

    private boolean putBrokenAside(String what) {
        try {
            Path backup = SafeFile.putAside(configPath);
            FileNotices.tell(what + " The broken one is kept as " + backup.getFileName() + ".");
            return true;
        } catch (IOException backupError) {
            AgalarHackClient.LOGGER.error("Could not back up broken config", backupError);
            FileNotices.tell("Your settings are broken and could not be moved away. They are left as they are, and nothing you change now is saved.");
            return false;
        }
    }

    public Map<String, Settings> captureSettings() {
        Map<String, Settings> settingsArray = new LinkedHashMap<>();
        for (Module module : AgalarHackClient.moduleManager.getModuleList()) {
            Settings copy = gson.fromJson(gson.toJson(module.settings), Settings.class);
            settingsArray.put(module.getName(), copy);
        }
        return settingsArray;
    }

    public void loadSettings() {
        applyValues(readSettings(), false);
        updateSettings();
    }

    /** Applies a profile snapshot and synchronizes live module enabled states in one batch. */
    public void applySettings(Map<String, Settings> snapshot) {
        applyValues(snapshot == null ? Map.of() : snapshot, true);
        updateSettings();
    }

    /**
     * Applies only the modules a selection names, leaving every other module untouched.
     *
     * <p>Deliberately not routed through {@link #applyValues}: a whole-profile load resets every
     * module to defaults first, because a complete snapshot must not leak values from whichever
     * profile was active before it. A partial load is the opposite promise — everything outside the
     * selection has to survive — so the reset would be exactly the wrong behaviour.
     *
     * @return the names of the modules that were actually changed
     */
    public java.util.List<String> applyPartialSettings(Map<String, Settings> snapshot,
            me.mrhakan.agalarhack.config.ProfileSelection selection) {
        java.util.List<String> applied = new java.util.ArrayList<>();
        if (snapshot == null || selection == null) return java.util.List.of();
        for (Module module : AgalarHackClient.moduleManager.getModuleList()) {
            boolean moduleSelected = selection.includesModule(module.getName(), module.getCategory().name);
            boolean keybindSelected = selection.includesKeybinds();
            if (!moduleSelected && !keybindSelected) continue;

            Settings saved = snapshot.get(module.getName());
            if (saved == null || saved.settings == null) continue;

            boolean changed = false;
            if (moduleSelected) {
                module.settings.settings.putAll(saved.settings);
                module.settings.sanitizeLoadedValues();
                changed = true;
            } else {
                changed |= copySetting(saved, module.settings, "keybind");
                changed |= copySetting(saved, module.settings, "keyModifiers");
                if (changed) {
                    module.settings.sanitizeLoadedValues(java.util.List.of("keybind", "keyModifiers"));
                }
            }
            if (!changed) continue;

            applied.add(module.getName());
            // A keybind-only slice must never toggle a module as a side effect.
            if (!moduleSelected) continue;

            boolean desired = Boolean.TRUE.equals(module.settings.getSetting("enabled"));
            if (module.isToggled() == desired) continue;
            try {
                module.setToggled(desired, false);
            } catch (RuntimeException failure) {
                AgalarHackClient.LOGGER.error("Failed to apply partial profile state for {}", module.getName(), failure);
                module.settings.setSetting("enabled", false);
            }
        }
        updateSettings();
        return java.util.List.copyOf(applied);
    }

    private static boolean copySetting(Settings source, Settings target, String name) {
        String sourceKey = source.getKeyIgnoreCase(name);
        if (sourceKey == null) return false;
        target.setSetting(name, source.getSetting(sourceKey));
        return true;
    }

    private void applyValues(Map<String, Settings> values, boolean syncEnabledState) {
        if (syncEnabledState) {
            for (Module module : AgalarHackClient.moduleManager.getModuleList()) {
                if (module.isToggled()) module.setToggled(false, false);
            }
        }
        for (Module module : AgalarHackClient.moduleManager.getModuleList()) {
            if (syncEnabledState) {
                // A named profile is a complete snapshot: modules/settings not present
                // in an older profile should use current-version defaults, not leak values
                // from whichever profile happened to be active before it.
                module.setSettings(new Settings());
            }
            module.registerSettings();
            Settings saved = values.get(module.getName());
            if (saved != null && saved.settings != null) {
                module.settings.settings.putAll(saved.settings);
            }
            module.settings.sanitizeLoadedValues();
        }

        if (!syncEnabledState) {
            return;
        }

        for (Module module : AgalarHackClient.moduleManager.getModuleList()) {
            boolean desired = Boolean.TRUE.equals(module.settings.getSetting("enabled"));
            if (module.isToggled() == desired) {
                continue;
            }
            try {
                module.setToggled(desired, false);
            } catch (RuntimeException e) {
                me.mrhakan.agalarhack.AgalarHackClient.LOGGER.warn("[Agalar Hack] Failed to apply profile state for " + module.getName());
                me.mrhakan.agalarhack.AgalarHackClient.LOGGER.error("Operation failed", e);
                module.settings.setSetting("enabled", false);
            }
        }
    }
}
