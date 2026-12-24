package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.GrindExecutor;
import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.ChatFormatting;

public class Panic extends Command {
    public Panic() {
        super("panic", "Stops AutoGrind and travelling where you are, and disables every module", "panic", "disableall", "off");
    }

    @Override
    public void onCommand(String[] args) {
        if (args.length != 1) {
            sendUsage();
            return;
        }

        // Whatever is moving the player goes first. None of it is a module.
        Navigator navigator = ClientServices.require(Navigator.class);
        Harvester harvester = ClientServices.require(Harvester.class);
        boolean moving = ClientServices.require(GrindExecutor.class).stop() | harvester.active() | navigator.active();
        harvester.stop();
        navigator.stop();
        int disabled = AgalarHackClient.moduleManager.disableAll();
        if (disabled == 0 && !moving) {
            MessageManager.sendMessagePrefix(ChatFormatting.GRAY + "Nothing was on.");
            return;
        }
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + (moving ? "Stopped where you are. " : "")
                + "Disabled " + disabled + " active module" + (disabled == 1 ? "." : "s."));
    }
}
