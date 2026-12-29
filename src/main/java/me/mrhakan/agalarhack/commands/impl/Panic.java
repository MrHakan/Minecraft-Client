package me.mrhakan.agalarhack.commands.impl;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.GrindExecutor;
import me.mrhakan.agalarhack.services.nav.Flyer;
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
        var errands = ClientServices.require(me.mrhakan.agalarhack.services.Errands.class);
        var builder = ClientServices.require(me.mrhakan.agalarhack.services.builder.Builder.class);
        Flyer flyer = ClientServices.require(Flyer.class);
        Harvester harvester = ClientServices.require(Harvester.class);
        boolean moving = ClientServices.require(GrindExecutor.class).stop() | harvester.active() | navigator.active() | flyer.active() | errands.doing() != null | builder.running();
        errands.stop();
        builder.stop();
        ClientServices.require(me.mrhakan.agalarhack.services.Scout.class).stop();
        flyer.stop();
        harvester.stop();
        navigator.stop();
        int disabled = AgalarHackClient.moduleManager.disableAll();
        // The profile that is bound to this server is to have everything on again the next time.
        AgalarHackClient.PROFILES.letGo();
        if (disabled == 0 && !moving) {
            MessageManager.sendMessagePrefix(ChatFormatting.GRAY + "Nothing was on.");
            return;
        }
        MessageManager.sendMessagePrefix(ChatFormatting.GREEN + (moving ? "Stopped where you are. " : "")
                + "Disabled " + disabled + " active module" + (disabled == 1 ? "." : "s."));
    }
}
