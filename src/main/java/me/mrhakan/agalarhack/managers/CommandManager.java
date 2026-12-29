package me.mrhakan.agalarhack.managers;

import java.util.ArrayList;
import java.util.List;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.commands.impl.Alias;
import me.mrhakan.agalarhack.commands.impl.MacroCommand;
import me.mrhakan.agalarhack.commands.impl.Bind;
import me.mrhakan.agalarhack.commands.impl.Friend;
import me.mrhakan.agalarhack.commands.impl.Gui;
import me.mrhakan.agalarhack.commands.impl.Help;
import me.mrhakan.agalarhack.commands.impl.ModuleSettings;
import me.mrhakan.agalarhack.commands.impl.Modules;
import me.mrhakan.agalarhack.commands.impl.Panic;
import me.mrhakan.agalarhack.commands.impl.Profile;
import me.mrhakan.agalarhack.commands.impl.Set;
import me.mrhakan.agalarhack.commands.impl.Toggle;
import me.mrhakan.agalarhack.commands.impl.PortalCommand;
import me.mrhakan.agalarhack.commands.impl.WaypointCommand;
import net.minecraft.ChatFormatting;

public class CommandManager {
    public static final List<Command> commands = new ArrayList<>();
    private static final me.mrhakan.agalarhack.services.CommandAliases ALIASES =
            new me.mrhakan.agalarhack.services.CommandAliases();

    private static final me.mrhakan.agalarhack.config.BoundedJsonFile<java.util.Map<String, String>> ALIAS_FILE =
            new me.mrhakan.agalarhack.config.BoundedJsonFile<>(
                    net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("agalarhack-aliases.json"),
                    me.mrhakan.agalarhack.config.AliasCodec.MAX_BYTES,
                    me.mrhakan.agalarhack.config.AliasCodec::decode,
                    me.mrhakan.agalarhack.config.AliasCodec::encode);

    public static me.mrhakan.agalarhack.services.CommandAliases aliases() { return ALIASES; }

    private static final me.mrhakan.agalarhack.services.MacroDefinitions MACROS =
            new me.mrhakan.agalarhack.services.MacroDefinitions();
    private static final me.mrhakan.agalarhack.config.BoundedJsonFile<java.util.List<me.mrhakan.agalarhack.services.MacroDefinitions.Macro>> MACRO_FILE =
            new me.mrhakan.agalarhack.config.BoundedJsonFile<>(
                    net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("agalarhack-macros.json"),
                    me.mrhakan.agalarhack.config.MacroCodec.MAX_BYTES,
                    me.mrhakan.agalarhack.config.MacroCodec::decode,
                    me.mrhakan.agalarhack.config.MacroCodec::encode);

    public static me.mrhakan.agalarhack.services.MacroDefinitions macros() { return MACROS; }

    public static void loadMacros() {
        try {
            MACRO_FILE.load().ifPresent(MACROS::replaceAll);
        } catch (java.io.IOException failure) {
            AgalarHackClient.LOGGER.warn("Macros preserved; saving disabled until a successful reload", failure);
        }
    }

    /** Whether they are in the file now. If not, the command has to say so, for they are gone after this game. */
    public static boolean saveMacros() {
        try {
            MACRO_FILE.save(MACROS.all());
            return true;
        } catch (java.io.IOException | IllegalArgumentException failure) {
            AgalarHackClient.LOGGER.error("Could not save macros", failure);
            return false;
        }
    }

    /** An unreadable alias file is preserved and saving stays off, as with every other store. */
    public static void loadAliases() {
        try {
            ALIAS_FILE.load().ifPresent(ALIASES::replaceAll);
        } catch (java.io.IOException failure) {
            AgalarHackClient.LOGGER.warn("Aliases preserved; saving disabled until a successful reload", failure);
        }
    }

    /** Whether they are in the file now. If not, the command has to say so, for they are gone after this game. */
    public static boolean saveAliases() {
        try {
            ALIAS_FILE.save(ALIASES.all());
            return true;
        } catch (java.io.IOException | IllegalArgumentException failure) {
            AgalarHackClient.LOGGER.error("Could not save aliases", failure);
            return false;
        }
    }

    /**
     * Adds a command, refusing a name or alias that is already taken.
     *
     * <p>Public because addons register through it. The duplicate check is new: the list itself
     * never had one, and two commands answering the same word would have made which one ran depend
     * on registration order.
     */
    public static void register(Command command) {
        if (command == null) throw new IllegalArgumentException("Command must not be null");
        String taken = me.mrhakan.agalarhack.services.CommandNames.collision(commands, command);
        if (taken != null) {
            throw new IllegalStateException("Command \"" + taken + "\" is already registered, so "
                    + command.getCommand() + " was refused");
        }
        commands.add(command);
    }

    public static void init() {
        commands.clear();
        add(new Help());
        add(new Modules());
        add(new Toggle());
        add(new Bind());
        add(new Set());
        add(new ModuleSettings());
        add(new Friend());
        add(new Profile());
        add(new Gui());
        add(new WaypointCommand());
        add(new PortalCommand());
        loadAliases();
        loadMacros();
        add(new Alias());
        add(new MacroCommand());
        add(new Panic());
        add(new me.mrhakan.agalarhack.commands.impl.Look());
        add(new me.mrhakan.agalarhack.commands.impl.Goto());
        add(new me.mrhakan.agalarhack.commands.impl.Fly());
        add(new me.mrhakan.agalarhack.commands.impl.Search());
        add(new me.mrhakan.agalarhack.commands.impl.Follow());
        add(new me.mrhakan.agalarhack.commands.impl.Patrol());
        add(new me.mrhakan.agalarhack.commands.impl.Clear());
        add(new me.mrhakan.agalarhack.commands.impl.Tunnel());
        add(new me.mrhakan.agalarhack.commands.impl.Build());
        add(new me.mrhakan.agalarhack.commands.impl.Farm());
        add(new me.mrhakan.agalarhack.commands.impl.Trade());
        add(new me.mrhakan.agalarhack.commands.impl.Kit());
        add(new me.mrhakan.agalarhack.commands.impl.Mine());
        add(new me.mrhakan.agalarhack.commands.impl.Addons());
        add(new me.mrhakan.agalarhack.commands.impl.Grind());
    }

    /**
     * Registers a built-in command through the same duplicate check addons get.
     *
     * <p>A collision between two built-ins is a mistake by whoever added the second one, and before
     * this the list silently kept both and let registration order decide which answered. It is
     * logged rather than thrown because crashing a player's client over a duplicate alias is the
     * wrong trade - and the message is in the game test's swallowed-failure list, so a collision
     * fails CI on the pull request that introduced it instead.
     */
    private static void add(Command command) {
        try {
            register(command);
        } catch (IllegalStateException collision) {
            AgalarHackClient.LOGGER.error("Command registration failed for {}",
                    command.getCommand(), collision);
        }
    }

    private static String firstWord(String line) {
        int space = line.indexOf(' ');
        return space < 0 ? line : line.substring(0, space);
    }

    public static Command getCommand(String label) {
        for (Command c : commands) {
            if (c.matches(label)) {
                return c;
            }
        }
        return null;
    }

    /**
     * Whether this is meant for the client and not for everybody. Every command begins with a word, so "..." and ".)" are only
     * things to say. With one dot too many in front of a command it is kept back all the same: it may have coordinates in it.
     */
    static boolean isCommand(String message) {
        String prefix = AgalarHackClient.prefix;
        if (!message.startsWith(prefix)) return false;
        String line = message.substring(prefix.length()).trim();
        boolean doubled = line.startsWith(prefix);
        String command = doubled ? line.substring(prefix.length()).trim() : line;
        return getCommand(firstWord(command)) != null || ALIASES.expand(command).isPresent() || !doubled && !line.isEmpty() && Character.isLetter(line.charAt(0));
    }

    public static boolean handleChat(String message) {
        if (!isCommand(message)) {
            return false;
        }

        String line = message.substring(AgalarHackClient.prefix.length()).trim();
        if (line.startsWith(AgalarHackClient.prefix)) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "That is a command with one " + AgalarHackClient.prefix + " too many, so it was not sent.");
            return true;
        }
        // Aliases resolve before dispatch and only once, so an alias can never shadow a real command
        // or expand into itself.
        if (getCommand(firstWord(line)) == null) {
            line = ALIASES.expand(line).orElse(line);
        }
        String[] args = line.split("\\s+");
        if (args.length == 0 || args[0].isEmpty()) {
            return true;
        }

        Command command = getCommand(args[0]);
        if (command == null) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "Unknown command. Use " + ChatFormatting.WHITE + AgalarHackClient.prefix + "help" + ChatFormatting.RED + " for a list of commands.");
            return true;
        }
        try {
            command.onCommand(args);
        } catch (Exception e) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "An error occurred while running that command.");
            me.mrhakan.agalarhack.AgalarHackClient.LOGGER.error("Operation failed", e);
        }
        return true;
    }
}
