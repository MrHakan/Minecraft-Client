package me.mrhakan.agalarhack.managers;

import java.io.IOException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.config.BoundedJsonFile;
import me.mrhakan.agalarhack.config.SafeFile;
import me.mrhakan.agalarhack.services.FileNotices;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Shared first-pass target filter used by all combat/target-aware modules.
 * Individual modules can still apply stricter range/FOV/timing rules afterwards.
 */
public class TargetPolicyManager {
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final BoundedJsonFile<Settings> file = new BoundedJsonFile<>(FabricLoader.getInstance().getConfigDir().resolve("agalarhack-target-policy.json"),
            64 * 1024, json -> gson.fromJson(json, Settings.class), gson::toJson);
    private final Settings settings = new Settings();

    public TargetPolicyManager() {
        registerDefaults();
    }

    private void registerDefaults() {
        settings.addBooleanSetting("players", true, "Allow player targets globally");
        settings.addBooleanSetting("mobs", true, "Allow non-player living targets globally");
        settings.addBooleanSetting("ignoreFriends", true, "Reject players from the local friend list");
        settings.addBooleanSetting("ignoreInvisible", true, "Reject invisible targets");
        settings.addBooleanSetting("ignoreSleeping", true, "Reject sleeping living entities");
        settings.addNumberSetting("minHealth", 0.0, 0.0, 2048.0, "Reject targets below this health value");
        settings.addNumberSetting("maxHealth", 2048.0, 1.0, 2048.0, "Reject targets above this health value");
    }

    public Settings getSettings() {
        return settings;
    }

    public void load() {
        try {
            var loaded = file.loadOrPutAside();
            if (loaded.isPresent() && loaded.get().settings != null) {
                settings.settings.putAll(loaded.get().settings);
                settings.sanitizeLoadedValues();
            }
        } catch (IOException e) {
            FileNotices.tell("Your targets could not be read. The file is left as it is, and no change to them is saved.");
            AgalarHackClient.LOGGER.warn("[Agalar Hack] Failed to load target policy", e);
            return;
        }
        save();
    }

    public void save() {
        try {
            file.save(settings);
        } catch (IOException e) {
            AgalarHackClient.LOGGER.warn("[Agalar Hack] Failed to save target policy", e);
            FileNotices.tell("Your targets could not be saved: " + SafeFile.why(e));
        }
    }

    public void applySnapshot(Settings snapshot) {
        // Profiles are complete snapshots. Clear runtime values first so a field
        // absent from an older profile receives the current default rather than a
        // value inherited from the policy that happened to be active previously.
        settings.settings.clear();
        registerDefaults();
        if (snapshot != null && snapshot.settings != null) {
            settings.settings.putAll(snapshot.settings);
        }
        settings.sanitizeLoadedValues();
        save();
    }

    public boolean allows(LivingEntity target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || target == null || target == mc.player || !target.isAlive()
                || target.getHealth() <= 0 || target.isSpectator()) {
            return false;
        }

        if (Boolean.TRUE.equals(settings.getSetting("ignoreInvisible")) && target.isInvisible()) {
            return false;
        }
        if (Boolean.TRUE.equals(settings.getSetting("ignoreSleeping")) && target.isSleeping()) {
            return false;
        }

        double health = target.getHealth();
        double minHealth = ((Number) settings.getSetting("minHealth")).doubleValue();
        double maxHealth = ((Number) settings.getSetting("maxHealth")).doubleValue();
        if (health < minHealth || health > maxHealth) {
            return false;
        }

        if (target instanceof Player player) {
            if (!Boolean.TRUE.equals(settings.getSetting("players"))) {
                return false;
            }
            return !Boolean.TRUE.equals(settings.getSetting("ignoreFriends"))
                    || !AgalarHackClient.FRIEND_MANAGER.isFriend(player.getName().getString());
        }

        return Boolean.TRUE.equals(settings.getSetting("mobs"));
    }
}
