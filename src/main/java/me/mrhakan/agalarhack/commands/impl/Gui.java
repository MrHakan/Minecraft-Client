package me.mrhakan.agalarhack.commands.impl;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.config.MenuCodec.Layout;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.MenuService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** {@code .gui} opens the module menu; {@code .gui panels} chooses another kind of it first. */
public class Gui extends Command {
    public Gui() {
        super("gui", "Opens the module menu, optionally in another layout", "gui [window|panels|split]", "clickgui");
    }

    @Override
    public void onCommand(String[] args) {
        if (args.length > 2) {
            sendUsage();
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            MessageManager.sendMessagePrefix(ChatFormatting.RED + "The menu can only be opened while in a world.");
            return;
        }
        MenuService menus = ClientServices.require(MenuService.class);
        if (args.length == 2) {
            Layout layout = Layout.parse(args[1]);
            if (layout == null) {
                MessageManager.sendMessagePrefix(ChatFormatting.RED + "Layouts: " + Arrays.stream(Layout.values())
                        .map(value -> value.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", ")));
                return;
            }
            menus.choose(layout);
        }
        minecraft.gui.setScreen(menus.open());
    }
}
