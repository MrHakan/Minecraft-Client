package me.mrhakan.agalarhack.module;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.Settings;
import net.minecraft.client.Minecraft;

public class Module {
	protected final Minecraft mc = Minecraft.getInstance();

	private String name, displayName;
	private String description;
	private Category category;
	private boolean toggled;
	private boolean experimental;
	public Settings settings = new Settings();

	public Module(String name, Category category) {
		this(name, category, "");
	}

	public Module(String name, Category category, String description) {
		this.name = name;
		this.category = category;
		this.description = description;
		toggled = false;
	}

	/**
	 * Marks a module as not yet validated in a running game.
	 *
	 * <p>The criterion is deliberately blunt: anything that manipulates the player's inventory,
	 * depends on a mixin, or has otherwise never been exercised in Minecraft is experimental until
	 * someone confirms it works there. Compiling and passing unit tests is not that confirmation.
	 * Clearing a flag is a statement that the module was actually used in game.
	 */
	protected final Module markExperimental() {
		this.experimental = true;
		return this;
	}

	/**
	 * Whether it can be seen by itself that this is on, because it is a widget of the HUD. The list of modules leaves
	 * these out: beside the radar, a line that says "Radar" says nothing.
	 */
	public boolean showsItself() { return this instanceof me.mrhakan.agalarhack.ui.hud.HudInfoProvider; }

	public boolean isExperimental() { return experimental; }

	public void registerSettings() {
		settings.addSetting("enabled", false);
		settings.addSetting("keybind", me.mrhakan.agalarhack.input.KeyChord.UNBOUND);
		settings.addNumberSetting("keyModifiers", 0, 0, 15, "Keyboard modifier mask for the captured binding");
        settings.addBooleanSetting("showInHud", true, "Include this module in the enabled-module HUD");
        settings.addBooleanSetting("favorite", false, "Pin in the module browser");
        settings.addNumberSetting("lastUsed", 0, 0, 9007199254740991d, "Last module toggle time");
		selfSettings();
	}

	protected final <T> T service(Class<T> type) {
		return me.mrhakan.agalarhack.services.ClientServices.require(type);
	}

	public void onEnable() {
	}

	public void onDisable() {
	}

	public void onUpdate() {
	}

	/** Called after the play connection closes, including before menu-only ticks. */
    public void onDisconnect() {
        if (!runsWithoutWorld()) onDisable();
    }

    /** Preserve enabled preference while rebuilding world-scoped state. */
    public void onWorldChanged(boolean ready) {
        onDisable();
        if (ready) onEnable();
    }

	/** Override for modules such as AutoReconnect that must tick without a loaded world. */
	public boolean runsWithoutWorld() {
		return false;
	}

	public void selfSettings() {
	}

	public void onToggle() {
	}

	public void toggle() {
		setToggled(!toggled, true);
	}

	public void setToggled(boolean enabled) {
		setToggled(enabled, true);
	}

	public void setToggled(boolean enabled, boolean persist) {
		if (toggled == enabled) {
			return;
		}
		// Switched off or on by hand, it begins afresh. Whoever wants it out of the way says so again.
		waiting = false;

        if (persist) settings.setSetting("lastUsed", (double)System.currentTimeMillis());
		toggled = enabled;
		settings.setSetting("enabled", toggled);
        try {
            onToggle();
            if (toggled) onEnable(); else onDisable();
        } catch (RuntimeException failure) {
            // `toggled` already holds the state we were moving to, so this says which direction
            // failed. Cleanup only belongs to a failed switch-on: the module may have taken a lease
            // or changed player state before it threw, and forcing it off has to undo that. A failed
            // switch-off is already off, and calling onDisable a second time only re-runs whatever
            // part of it ran before it threw. Every onDisable here happens to be idempotent, so that
            // was harmless rather than a bug - but it is a requirement nothing states and nothing
            // checks, and not needing it is better than writing it down.
            boolean failedWhileEnabling = toggled;
            toggled = false;
            settings.setSetting("enabled", false);
            if (failedWhileEnabling) {
                try { onDisable(); } catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            }
            AgalarHackClient.LOGGER.error("Module lifecycle failed: {}", name, failure);
            me.mrhakan.agalarhack.services.ClientServices.registry().find(me.mrhakan.agalarhack.services.NotificationService.class)
                    .ifPresent(service -> service.publish(me.mrhakan.agalarhack.services.NotificationService.Type.ERROR, name + " disabled after an error"));
        }
        if (persist) {
            Module notifications = AgalarHackClient.moduleManager.getModule("Notifications");
            if (notifications != null && notifications.getBooleanSetting("moduleToggles", true)) {
                me.mrhakan.agalarhack.services.ClientServices.registry().find(me.mrhakan.agalarhack.services.NotificationService.class)
                        .ifPresent(service -> service.publish(me.mrhakan.agalarhack.services.NotificationService.Type.INFO,
                                name + (toggled ? " enabled" : " disabled")));
            }
        }

		if (persist) {
			AgalarHackClient.SETTINGS_MANAGER.updateSettings();
		}
	}

	public void setSettings(Settings newSettings) {
		settings = newSettings;
	}

	protected void addBooleanSetting(String name, boolean defaultValue, String description) {
		settings.addBooleanSetting(name, defaultValue, description);
	}

	protected void addNumberSetting(String name, double defaultValue, double min, double max, String description) {
		settings.addNumberSetting(name, defaultValue, min, max, description);
	}

	protected void addChoiceSetting(String name, String defaultValue, String description, String... choices) {
		settings.addChoiceSetting(name, defaultValue, description, choices);
	}

    /*
     * The keybind loop asks every module for its chord twice a tick, and parsing it formats and parses
     * the stored value each time. The setting object is replaced whenever it changes, so an identical
     * object with identical modifiers is the same chord; a different object holding the same value
     * just re-parses.
     */
    private Object chordSource;
    private int chordModifiers;
    private me.mrhakan.agalarhack.input.KeyChord chord;

    public me.mrhakan.agalarhack.input.KeyChord getChord() {
        Object raw = settings.getSetting("keybind");
        int modifiers = (int) getNumberSetting("keyModifiers", 0);
        if (chord == null || raw != chordSource || modifiers != chordModifiers) {
            chord = me.mrhakan.agalarhack.input.KeyChord.parse(raw, modifiers);
            chordSource = raw;
            chordModifiers = modifiers;
        }
        return chord;
    }
    public int getKey() { return getChord().key(); }
    public String getBindLabel() { return getChord().label(); }

	public double getNumberSetting(String settingName, double defaultValue) {
		Object value = settings.getSetting(settingName);
		if (value instanceof Number) {
			double parsed = ((Number) value).doubleValue();
			return Double.isFinite(parsed) ? parsed : defaultValue;
		}
		if (value != null) {
			try {
				double parsed = Double.parseDouble(value.toString());
				return Double.isFinite(parsed) ? parsed : defaultValue;
			} catch (NumberFormatException ignored) {
			}
		}
		return defaultValue;
	}

	public boolean getBooleanSetting(String settingName, boolean defaultValue) {
		Object value = settings.getSetting(settingName);
		if (value instanceof Boolean) {
			return (Boolean) value;
		}
		if (value != null) {
			String raw = value.toString();
			if (raw.equalsIgnoreCase("true") || raw.equalsIgnoreCase("on")) {
				return true;
			}
			if (raw.equalsIgnoreCase("false") || raw.equalsIgnoreCase("off")) {
				return false;
			}
		}
		return defaultValue;
	}

	public String getStringSetting(String settingName, String defaultValue) {
		Object value = settings.getSetting(settingName);
		return value == null ? defaultValue : value.toString();
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	/**
	 * The description a player reads, translated when a translation exists.
	 *
	 * <p>Keyed by the module's name, which is stable because the name is also the identifier used by
	 * commands and the config. A missing translation renders the English text passed to the
	 * constructor, so this is safe to translate one module at a time.
	 */
	public String getDescription() {
		return me.mrhakan.agalarhack.services.Translations.string(
				"module." + name.toLowerCase(java.util.Locale.ROOT) + ".description", description);
	}

	/**
	 * The untranslated English text.
	 *
	 * <p>Used by the generated module reference, which must read the same on every machine: a page
	 * regenerated on a Turkish client would otherwise come out half-translated and fail its guard.
	 */
	public String rawDescription() {
		return description;
	}

	public Category getCategory() {
		return category;
	}

	public void setCategory(Category category) {
		this.category = category;
	}

	public boolean isToggled() {
		return toggled;
	}

	private boolean waiting;

	/** Whether it does what it is there for just now: switched on, and not standing back for whoever is walking the player. */
	public final boolean acts() { return toggled && !waiting; }

	/** Whether it is switched on and stands back for the moment; see {@link me.mrhakan.agalarhack.services.Company}. */
	public final boolean waits() { return toggled && waiting; }

	/** Stands back, undoing whatever it does to the player, or carries on. It stays switched on all the while, and nothing is saved. */
	public final void standBack(boolean back) {
		if (waiting == back) return;
		waiting = back;
		if (!toggled) return;
		if (back) onDisable(); else onEnable();
	}

	public String getDisplayName() {
		return displayName == null ? name : displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}
}
