package me.mrhakan.agalarhack.commands.impl;

import java.util.Locale;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.input.KeyChord;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.ChatFormatting;

public class Bind extends Command {
    public Bind() {
        super("bind", "Binds a module to a key", "bind <module> <key|none>", "b");
    }

    @Override
    public void onCommand(String[] args) {
        if (args.length < 3) {
            sendUsage();
            return;
        }
        Module module = AgalarHackClient.moduleManager.getModule(args[1]);
        if (module == null) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "No module named " + ChatFormatting.WHITE + args[1] + ChatFormatting.RED + ". Use " + ChatFormatting.WHITE + AgalarHackClient.prefix + "modules" + ChatFormatting.RED + " to list them.");
            return;
        }

        String keyName = args[2].toLowerCase(Locale.ROOT);
        if (keyName.equals("none")) {
            module.settings.setSetting("keyModifiers", 0.0);
            module.settings.setSetting("keybind", KeyChord.UNBOUND);
            AgalarHackClient.SETTINGS_MANAGER.updateSettings();
            MessageManager.sendMessagePrefix(ChatFormatting.AQUA + module.getName() + ChatFormatting.WHITE + " is now unbound.");
            return;
        }

        int key = KeyChord.keyFromName(keyName);
        if (key == KeyChord.NONE) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "Unknown key: " + ChatFormatting.WHITE + args[2] + ChatFormatting.RED + " (examples: r, g, left.shift, f4)");
            return;
        }
        KeyChord chord = new KeyChord(key, 0);

        module.settings.setSetting("keyModifiers", 0.0);
        module.settings.setSetting("keybind", chord.storage());
        AgalarHackClient.SETTINGS_MANAGER.updateSettings();
        MessageManager.sendMessagePrefix(ChatFormatting.AQUA + module.getName() + ChatFormatting.WHITE + " is now bound to " + ChatFormatting.GREEN + chord.label());
    }
}
