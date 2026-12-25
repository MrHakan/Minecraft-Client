package me.mrhakan.agalarhack.services;

import java.util.Set;
import me.mrhakan.agalarhack.services.builder.Builder;
import me.mrhakan.agalarhack.services.nav.Flyer;
import me.mrhakan.agalarhack.services.nav.Harvester;
import me.mrhakan.agalarhack.services.nav.Navigator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;

/**
 * What an open screen means for whatever was sent off to work by itself: AutoGrind, a journey, a build.
 *
 * <p>Modules leave the game alone while any screen is open. The workers go on behind the chat, the menus
 * and the options, and in a window that nobody looks at. Only what the player has their own hands on
 * makes them wait: a chest, a sign, or a world that stands still.
 */
public final class OpenScreens {
    /** The names under which they ask for the view, the hotbar and clicks. */
    private static final Set<String> WORKERS = Set.of("autogrind", "navigator", "flyer", "errand", "search", "builder");

    /** The screen of a table or furnace that was opened while the player had another one in front of them. */
    private static Screen behind;

    private OpenScreens() { }

    /** Whether nobody can do anything now: the world stands still, or the player writes on a sign or lies in bed. */
    public static boolean paused(Minecraft mc) {
        if (mc.player == null || mc.player.isSleeping()) return true;
        Screen screen = mc.gui.screen();
        return screen != null && (screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen || screen instanceof DeathScreen
                || screen instanceof LevelLoadingScreen || screen.isPauseScreen() && mc.hasSingleplayerServer() && !mc.getSingleplayerServer().isPublished());
    }

    /** Whether nobody can walk, dig or use what is in the hand now. At an open chest or furnace nobody walks away either. */
    public static boolean stops(Minecraft mc) { return paused(mc) || containerOpen(mc); }

    /** Whether clicks in the pack have to wait as well, since the player is in there. */
    public static boolean packTaken(Minecraft mc) { return stops(mc) || mc.gui.screen() instanceof MenuAccess<?>; }

    static boolean containerOpen(Minecraft mc) { return mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu; }

    /** Whether somebody may turn the view, change the hotbar or click. Without a screen anybody may. */
    static boolean lets(Minecraft mc, String owner) { return mc.gui.screen() == null || works(owner) && !stops(mc); }

    static boolean works(String owner) { return owner != null && WORKERS.contains(owner); }

    /** Whether anything is at work that should not be stopped by looking at another window. */
    public static boolean working() {
        var services = ClientServices.registry();
        return services.find(GrindExecutor.class).map(GrindExecutor::atWork).orElse(false)
                || services.find(Navigator.class).map(Navigator::active).orElse(false)
                || services.find(Harvester.class).map(Harvester::active).orElse(false)
                || services.find(Flyer.class).map(Flyer::active).orElse(false)
                || services.find(Builder.class).map(Builder::running).orElse(false)
                || services.find(Errands.class).map(errands -> errands.doing() != null).orElse(false);
    }

    /**
     * Asked before one screen takes the place of another. That of a table a worker opened does not push
     * aside what the player is looking at: its menu is there all the same, and that is what it is used
     * by. When that menu closes, what the player is looking at does not close with it.
     *
     * @return true when the one there now stays
     */
    public static boolean keeps(Screen now, Screen next) {
        Minecraft mc = Minecraft.getInstance();
        if (now == null || now instanceof MenuAccess<?> || mc.player == null) return false;
        if (next == null) {
            if (!(behind instanceof MenuAccess<?> station) || station.getMenu() == mc.player.containerMenu) return false;
            behind = null;
            return true;
        }
        if (!(next instanceof MenuAccess<?> station) || station.getMenu() == mc.player.inventoryMenu || station.getMenu() != mc.player.containerMenu || !working()) return false;
        behind = next;
        return true;
    }

    /** Once nothing is in front of it any more, the table is seen like any other. */
    public static void tick(Minecraft mc) {
        if (behind == null) return;
        if (mc.player == null || !(behind instanceof MenuAccess<?> station) || station.getMenu() != mc.player.containerMenu) { behind = null; return; }
        if (mc.gui.screen() != null) return;
        Screen shown = behind;
        behind = null;
        mc.gui.setScreen(shown);
    }
}
