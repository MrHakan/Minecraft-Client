package me.mrhakan.agalarhack.commands.impl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.managers.MessageManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.builder.BlueprintReader;
import me.mrhakan.agalarhack.services.builder.Builder;
import me.mrhakan.agalarhack.services.builder.Site;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;

/** Loads a schematic from the schematics folder and builds it. */
public final class Build extends Command {
    public Build() {
        super("build", "Loads a schematic (.schem, .litematic or .nbt) from the schematics folder and builds it",
                "build list | <file> [<x> <y> <z>] [90|180|270] | start | stop | materials | status | unload", "schematic");
    }

    private static void say(ChatFormatting color, String message) { MessageManager.sendMessagePrefix(color + message); }

    /** Beside the saves and the resource packs, where Litematica keeps them too. */
    public static Path folder() { return Minecraft.getInstance().gameDirectory.toPath().resolve("schematics"); }

    @Override public void onCommand(String[] args) {
        Builder builder = ClientServices.require(Builder.class);
        if (args.length < 2) { sendUsage(); return; }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "list" -> list();
            case "start", "resume" -> {
                if (builder.start()) say(ChatFormatting.GREEN, "Building " + builder.site().name + ". " + ChatFormatting.GRAY + ".build stop ends it.");
                else say(ChatFormatting.RED, "Load a schematic in this world first: .build <file>");
            }
            case "stop", "pause" -> { builder.stop(); say(ChatFormatting.GREEN, "Stopped."); }
            case "unload" -> { builder.unload(); say(ChatFormatting.GREEN, "Put away."); }
            case "status" -> say(ChatFormatting.GRAY, builder.describe() + ".");
            case "materials" -> materials(builder);
            default -> load(builder, args);
        }
    }

    private void list() {
        List<String> names = files();
        if (names.isEmpty()) say(ChatFormatting.GRAY, "No schematics in " + folder() + ".");
        else say(ChatFormatting.GRAY, names.size() + " schematics: " + ChatFormatting.WHITE + names.stream().limit(40).collect(Collectors.joining(", ")));
    }

    private static List<String> files() {
        try (var all = Files.list(folder())) {
            return all.filter(Files::isRegularFile).map(file -> file.getFileName().toString()).filter(name -> name.matches("(?i).+\\.(schem|litematic|nbt)")).sorted().toList();
        } catch (IOException none) { return List.of(); }
    }

    private void materials(Builder builder) {
        var mc = Minecraft.getInstance();
        if (builder.site() == null || mc.level == null) { say(ChatFormatting.RED, "Load a schematic first: .build <file>"); return; }
        var needed = builder.site().materials(mc.level, 0);
        if (needed.isEmpty()) { say(ChatFormatting.GREEN, "Nothing is missing."); return; }
        say(ChatFormatting.GRAY, "Still needed for " + builder.site().name + ":");
        needed.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(24).forEach(entry -> {
            int carried = mc.player.getInventory().countItem(entry.getKey());
            say(carried >= entry.getValue() ? ChatFormatting.GREEN : ChatFormatting.WHITE, entry.getValue() + " " + new ItemStack(entry.getKey()).getHoverName().getString() + ChatFormatting.GRAY + ", you carry " + carried);
        });
        if (needed.size() > 24) say(ChatFormatting.GRAY, "and " + (needed.size() - 24) + " kinds more");
    }

    private void load(Builder builder, String[] args) {
        var player = Minecraft.getInstance().player;
        if (player == null) { say(ChatFormatting.RED, "You need to be in a world."); return; }
        String wanted = args[1], file = files().stream().filter(name -> name.equalsIgnoreCase(wanted) || name.replaceFirst("\\.[^.]+$", "").equalsIgnoreCase(wanted)).findFirst().orElse(null);
        if (file == null) { say(ChatFormatting.RED, "No schematic called " + ChatFormatting.WHITE + wanted + ChatFormatting.RED + " in " + folder() + "."); return; }
        BlockPos origin = player.blockPosition();
        Rotation turn = Rotation.NONE;
        try {
            if (args.length >= 5) origin = new BlockPos(Integer.parseInt(args[2]), Integer.parseInt(args[3]), Integer.parseInt(args[4]));
            if (args.length == 3 || args.length == 6) turn = switch (Integer.parseInt(args[args.length - 1])) {
                case 0 -> Rotation.NONE; case 90 -> Rotation.CLOCKWISE_90; case 180 -> Rotation.CLOCKWISE_180; case 270 -> Rotation.COUNTERCLOCKWISE_90;
                default -> throw new NumberFormatException();
            };
            else if (args.length != 2 && args.length != 5) throw new NumberFormatException();
        } catch (NumberFormatException wrong) { sendUsage(); return; }
        try {
            Site site = Site.of(file.replaceFirst("\\.[^.]+$", ""), BlueprintReader.read(folder().resolve(file)), origin, turn);
            builder.load(site);
            say(ChatFormatting.GREEN, site.name + " is " + site.width + " by " + site.height + " by " + site.length + " blocks, from " + origin.toShortString() + ". " + ChatFormatting.GRAY
                    + "Turn Schematic on to see it, .build materials lists what it takes, .build start builds it.");
            if (!site.left().isEmpty()) say(ChatFormatting.YELLOW, "Left out: " + site.left().entrySet().stream().limit(8).map(entry -> entry.getValue() + " " + entry.getKey().replace("minecraft:", "")).collect(Collectors.joining(", ")) + ".");
        } catch (IOException broken) { say(ChatFormatting.RED, file + " could not be read: " + broken.getMessage()); }
    }
}
