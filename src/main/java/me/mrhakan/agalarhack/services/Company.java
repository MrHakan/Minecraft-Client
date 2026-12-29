package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.module.movement.Flight;
import me.mrhakan.agalarhack.module.movement.Pathfinder;
import me.mrhakan.agalarhack.module.render.Freecam;
import me.mrhakan.agalarhack.managers.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;

/**
 * Gets the modules that move, turn or dig for themselves along with whoever is walking the player: AutoGrind, {@code .goto}, {@code .mine} and the like.
 *
 * <p>There are two ways to get along. What a module can do that the player cannot, such as standing on water with Jesus or walking up a block with Step, the
 * way is planned with. What only gets between the player and the next step stands back until the work is done and then carries on by itself. It stays
 * switched on in the meantime. Which are which was measured, by walking the same three lanes with each of them on; see {@code CompanyGameTest}.
 */
public final class Company {
    /** What stands back for whoever walks, and what it did to them otherwise. */
    static final Map<String, String> FOR_WALKING = Map.ofEntries(
            Map.entry("AutoWalk", "keeps going forward at the edge of a bridge that is still being built"),
            Map.entry("AutoSneak", "takes three times as long, and never gets out of water"),
            Map.entry("AutoSwim", "holds the head above water when the way goes under it"),
            Map.entry("SafeWalk", "does not let go of any ledge, steps down included"),
            Map.entry("Parkour", "jumps off steps that are to be walked down"),
            Map.entry("BunnyHop", "jumps in the middle of building and at the edge"),
            Map.entry("LongJump", "carries jumps past where they were to come down"),
            Map.entry("HighJump", "makes every jump up a step a third longer"),
            Map.entry("Glide", "hangs in the air where the feet are to come down"),
            Map.entry("Scaffold", "fills in the hole that was dug to go down, and the edge that is to be stepped off"),
            Map.entry("Flight", "leaves nothing to stand on"),
            Map.entry("AntiAfk", "turns and jumps in the middle of something that takes a while"));
    /** What stands back besides for whoever works with the hands, the pack or chests. */
    static final Map<String, String> FOR_WORK = Map.of(
            "Nuker", "digs at something else at the same time",
            "AutoMine", "digs at whatever is looked at on the way",
            "Surround", "walls the player in with what was mined for something else",
            "ChestStealer", "takes everything out of the chest again that was just put in",
            "InventoryCleaner", "throws away what was gathered on purpose");
    /** For so many ticks after the last step they wait, for the next journey mostly begins right after the last. */
    private static final int AFTER = 20;
    /** Below this much of it, in ticks, one is glad of anything that brings one up. */
    private static final int AIR = 100;
    /** How far down a ground to come down on is looked for, in blocks. */
    private static final int BELOW = 120;

    private final Minecraft mc;
    private final ModuleManager modules;
    private final BooleanSupplier wanted, walks, works;
    private final Consumer<String> tell;
    private final Set<Module> back = new HashSet<>();
    private final Set<String> told = new HashSet<>();
    private int walked, worked, dives, wings;
    private double speed;

    /**
     * @param wanted whether anything may be made to stand back at all
     * @param walks  whether the player is being walked just now
     * @param works  whether something is being dug, built, carried or fetched for them
     * @param tell   for a word to the player about what waits
     */
    public Company(Minecraft mc, ModuleManager modules, BooleanSupplier wanted, BooleanSupplier walks, BooleanSupplier works, Consumer<String> tell) {
        this.mc = mc;
        this.modules = modules;
        this.wanted = wanted;
        this.walks = walks;
        this.works = works;
        this.tell = tell;
    }

    /** After whoever walks the player has decided, and before the modules have their turn. */
    public void tick() {
        boolean here = mc.player != null && mc.level != null;
        boolean working = here && works.getAsBoolean();
        worked = working ? AFTER : Math.max(0, worked - 1);
        walked = working || here && walks.getAsBoolean() ? AFTER : Math.max(0, walked - 1);
        // Whoever works under water stays there for it. The navigator comes up for air in time.
        if (worked > 0 && here && mc.player.isUnderWater() && mc.player.getAirSupply() > AIR) dive();
        if (dives > 0) dives--;
        List<String> waiting = new ArrayList<>();
        boolean may = here && wanted.getAsBoolean();
        for (String name : FOR_WALKING.keySet()) stand(name, may && walked > 0 && !(wings > 0 && name.equals("Flight")), waiting);
        if (modules.getModule("Flight") instanceof Flight flight) {
            if (wings > 0 && here && mc.player.isAlive()) flight.lend(speed);
            else flight.giveBack();
        }
        if (wings > 0) wings--;
        for (String name : FOR_WORK.keySet()) stand(name, may && worked > 0, waiting);
        stand("Jesus", here && dives > 0, null);
        if (!waiting.isEmpty()) tell.accept("Waiting until that is done: " + String.join(", ", waiting));
        if (walked == 0) told.clear();
    }

    private void stand(String name, boolean away, List<String> waiting) {
        Module module = modules.getModule(name);
        if (module == null) return;
        if (!away) {
            if (back.remove(module)) module.standBack(false);
            return;
        }
        if (!module.acts()) return;
        if (name.equals("Flight") && !landed()) return;
        module.standBack(true);
        back.add(module);
        if (waiting != null && told.add(name)) waiting.add(name);
    }

    /** Comes down first, for whoever stops flying in the air falls. True once the feet are on something. */
    private boolean landed() {
        if (mc.player.onGround() || mc.player.isInWater() || !mc.player.getAbilities().flying) return true;
        BlockPos.MutableBlockPos below = mc.player.blockPosition().mutable();
        for (int i = 0; i < BELOW && below.getY() >= mc.level.getMinY(); i++, below.move(0, -1, 0)) {
            var state = mc.level.getBlockState(below);
            if (state.getFluidState().is(FluidTags.LAVA)) break;
            if (state.getFluidState().is(FluidTags.WATER) || !state.getCollisionShape(mc.level, below).isEmpty()) {
                PlayerInputOverrides.hold(PlayerInputOverrides.Key.SNEAK);
                return false;
            }
        }
        if (told.add("ground")) tell.accept("Flight is on and there is no ground to come down on here. Fly to some first.");
        return false;
    }

    /** Whether somebody is walking the player just now, or was a moment ago. */
    public boolean walking() { return walked > 0; }

    /** The way goes under water for the next few ticks, where Jesus would not let it. */
    public void dive() { dives = 5; }

    /** Whether Flight may get the player out of something that kills: because they have it on, or because Pathfinder's settings allow it. */
    public boolean mayFly() {
        return modules.getModule("Flight") instanceof Flight flight && (flight.isToggled() || modules.getModule("Pathfinder") instanceof Pathfinder pathfinder && pathfinder.mayFly());
    }

    /** Flies this fast for the next tick or two. To be asked for again for as long as it takes. */
    public void fly(double speed) { wings = 2; this.speed = speed; }

    /** What the Speed module does to somebody who runs. */
    public me.mrhakan.agalarhack.services.nav.Boost boost() {
        return modules.getModule("Speed") instanceof me.mrhakan.agalarhack.module.movement.Speed speed && speed.acts() ? speed.boost() : me.mrhakan.agalarhack.services.nav.Boost.NONE;
    }

    /** Whether water carries the player, because Jesus is on for it. */
    public boolean carriedByWater() { return modules.getModule("Jesus") instanceof me.mrhakan.agalarhack.module.movement.Jesus jesus && jesus.isToggled() && jesus.getBooleanSetting("water", true); }

    /** Whether the camera is somewhere else while the player's body is being walked. The keyboard and the mouse belong to the camera then. */
    public static boolean walksWithoutCamera() {
        var registry = ClientServices.registry();
        Company company = registry == null ? null : registry.find(Company.class).orElse(null);
        return company != null && company.walking() && company.modules.getModule("Freecam") instanceof Freecam camera && camera.away();
    }
}
