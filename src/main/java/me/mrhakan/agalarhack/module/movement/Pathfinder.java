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
        addChoiceSetting("flight", "own_worlds", "Where it may use Flight for a moment to get out of lava that it can neither shut off nor swim out of quickly. A server may kick for flying. With Flight switched on by yourself it always may",
                "never", "own_worlds", "everywhere");
        addNumberSetting("maxDrop", 3, 1, 20, "Furthest fall onto solid ground, in blocks; more than 3 hurts, but it never risks its life");
        addBooleanSetting("natural", true, "Turn the view and work the way a person does. Off is quicker and looks like a machine");
        addBooleanSetting("hop", true, "Jump along while running straight on. Faster, and makes hungry sooner");
        addBooleanSetting("crouch", true, "Crouch for the bottom of a tree, then stand up and work upwards");
        addBooleanSetting("othersWait", true, "Let modules that would get in the way, such as Scaffold, SafeWalk or Nuker, wait until it is done");
    }

    public Navigator.Preferences preferences() {
        return new Navigator.Preferences(getBooleanSetting("dig", true), getBooleanSetting("breakBuildings", false), getBooleanSetting("build", true),
                getBooleanSetting("leap", true), getBooleanSetting("sprint", true), getBooleanSetting("avoidMobs", true), (int) getNumberSetting("maxDrop", 3),
                getBooleanSetting("natural", true), getBooleanSetting("hop", true), getBooleanSetting("crouch", true));
    }

    /** Whether Flight may be used in an emergency, although it is switched off. */
    public boolean mayFly() {
        return switch (getStringSetting("flight", "own_worlds")) {
            case "everywhere" -> true;
            case "never" -> false;
            default -> mc.hasSingleplayerServer();
        };
    }

    public List<Route.Step> route() { return service(Navigator.class).remaining(); }
}
