package me.mrhakan.agalarhack.api;

import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.module.Module;
import org.slf4j.Logger;

/**
 * What an addon is handed when it loads: its own identity, somewhere to log, what it can add, and
 * what it can listen to.
 *
 * <p>Both {@code add} methods are the client's existing {@link Module} and {@link Command} types
 * rather than addon-specific copies. That is a real commitment and worth stating plainly: those two
 * classes are now part of the published surface, and changing them breaks addons. Everything else
 * this client has stays private.
 */
public interface AddonContext {
    /** The addon's Fabric mod id, from its own {@code fabric.mod.json}. */
    String id();

    /** The addon's display name. */
    String name();

    /** The addon's version string. */
    String version();

    /** A logger named for the addon, so its output is attributable. */
    Logger logger();

    /**
     * Registers a module, which appears in the ClickGUI and the module list like any other.
     *
     * @throws IllegalStateException if a module of that name already exists
     */
    void addModule(Module module);

    /**
     * Registers a command under the client's own prefix.
     *
     * @throws IllegalStateException if that name or alias is already taken
     */
    void addCommand(Command command);

    /**
     * Puts something on the HUD, hidden or shown, where the player can then move it. Since API 2.
     *
     * @throws IllegalArgumentException if the id or the title is not usable
     * @throws IllegalStateException    if this addon already has a widget of that id
     */
    void addWidget(AddonWidget widget);

    /** Things that happen in the game. Kept until closed, or until the addon fails. Since API 2. */
    AddonEvents events();

    /** Shows a short message where the client shows its own. Since API 2. */
    void notify(Notice kind, String text);

    /** How a message looks, and which sound goes with it. */
    enum Notice { INFO, SUCCESS, WARNING, ERROR }
}
