package me.mrhakan.agalarhack.module.movement;

import java.util.List;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.nav.Navigator;
import me.mrhakan.agalarhack.services.nav.Route;

/**
 * What {@code .goto}, {@code .mine} and AutoGrind may do on the way, and a drawing of that way.
 *
 * <p>The settings count whether this is on or not. Switching it on is only for seeing the route.
 */
public final class Pathfinder extends Module {
    public Pathfinder() { super("Pathfinder", Category.MOVEMENT, "Draws the way .goto, .mine and AutoGrind are taking, and sets what they may do on it"); }

    @Override public void selfSettings() {
        addBooleanSetting("dig", true, "Dig through natural blocks when that is quicker");
        addBooleanSetting("breakBuildings", false, "Dig through blocks somebody placed, too. Never chests and the like");
        addBooleanSetting("build", true, "Bridge gaps and climb with spare blocks such as dirt and cobblestone");
        addBooleanSetting("leap", true, "Jump across gaps of up to three blocks");
        addBooleanSetting("sprint", true, "Run where there is room to");
        addBooleanSetting("avoidMobs", true, "Keep away from monsters");
        addBooleanSetting("fly", true, "Fly far journeys on elytra when you carry one and rockets");
        addNumberSetting("flyFrom", 250, 50, 2000, "How far a journey has to be to fly it, in blocks");
        addNumberSetting("maxDrop", 3, 1, 20, "Furthest fall onto solid ground, in blocks; more than 3 hurts");
    }

    public Navigator.Preferences preferences() {
        return new Navigator.Preferences(getBooleanSetting("dig", true), getBooleanSetting("breakBuildings", false), getBooleanSetting("build", true),
                getBooleanSetting("leap", true), getBooleanSetting("sprint", true), getBooleanSetting("avoidMobs", true), (int) getNumberSetting("maxDrop", 3));
    }

    public List<Route.Step> route() { return service(Navigator.class).remaining(); }
}
