package me.mrhakan.agalarhack.module;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guards the experimental marking by reading the sources directly.
 *
 * <p>Constructing a Module needs a Minecraft client, so this checks the source text instead. It is
 * coarse on purpose: the point is that a module added later cannot quietly ship unmarked, not that
 * every existing module is classified perfectly.
 */
class ExperimentalFlagTest {
    private static final Path MODULES = Path.of("src/main/java/me/mrhakan/agalarhack/module");

    /**
     * Modules whose flag has been cleared, each mapped to the scenario in
     * {@code ModuleBehaviourGameTest} that earned it.
     *
     * <p>A name can only be added here alongside a scenario that actually exists - the test below
     * checks that - so clearing a flag cannot be done by editing a list. That is the whole point of
     * the flag: it says a human or a running game confirmed the module works, and a list anyone can
     * append to says nothing.
     */
    private static final java.util.Map<String, String> VERIFIED_IN_GAME = java.util.Map.ofEntries(
            java.util.Map.entry("AutoTotem.java", "autoTotem"),
            java.util.Map.entry("AutoArmor.java", "autoArmor"),
            java.util.Map.entry("CameraTweaks.java", "cameraTweaks"),
            java.util.Map.entry("AutoWalk.java", "autoWalk"),
            java.util.Map.entry("Parkour.java", "parkour"),
            java.util.Map.entry("SafeWalk.java", "safeWalk"),
            java.util.Map.entry("AutoRefill.java", "autoRefill"),
            java.util.Map.entry("InventoryCleaner.java", "inventoryCleaner"),
            java.util.Map.entry("AutoWeapon.java", "autoWeapon"),
            java.util.Map.entry("BetterChat.java", "betterChat"),
            java.util.Map.entry("ChatFilter.java", "chatFilter"),
            java.util.Map.entry("ChatMentions.java", "chatMentions"),
            java.util.Map.entry("GamemodeAlerts.java", "gamemodeAlerts"),
            java.util.Map.entry("AutoAccept.java", "autoAccept"),
            java.util.Map.entry("HoleESP.java", "holeEsp"),
            java.util.Map.entry("Tracers.java", "tracersAndNametags"),
            java.util.Map.entry("Nametags.java", "tracersAndNametags"),
            java.util.Map.entry("ItemESP.java", "itemEsp"),
            java.util.Map.entry("Breadcrumbs.java", "breadcrumbs"),
            java.util.Map.entry("Waypoints.java", "waypoints"),
            java.util.Map.entry("SpawnESP.java", "spawnEsp"),
            java.util.Map.entry("ProjectileESP.java", "projectileEsp"),
            java.util.Map.entry("ProjectileWarning.java", "projectileWarning"),
            java.util.Map.entry("Performance.java", "performance"),
            java.util.Map.entry("ServerInfo.java", "serverInfo"),
            java.util.Map.entry("AutoFish.java", "autoFish"),
            java.util.Map.entry("CritInfo.java", "critInfo"),
            java.util.Map.entry("TotemTracker.java", "totemTracker"),
            java.util.Map.entry("CombatHistory.java", "combatHistory"),
            java.util.Map.entry("ElytraInfo.java", "elytraInfo"),
            java.util.Map.entry("AutoRespawn.java", "autoRespawn"),
            java.util.Map.entry("BaseFinder.java", "baseFinder"),
            java.util.Map.entry("PlayerAlerts.java", "playerAlerts"),
            java.util.Map.entry("SessionTimer.java", "sessionTimer"));

    private static final Path GAME_TESTS = Path.of("src/gametest/java/me/mrhakan/agalarhack/gametest");
    private static final Path BEHAVIOUR_TEST = GAME_TESTS.resolve("ModuleBehaviourGameTest.java");

    /**
     * Whether {@code NewModulesGameTest} measures a module, which clears its flag as well. A scenario
     * there is a call naming the module, comparing the game with it off and with it on.
     */
    private static boolean measured(String name) throws IOException {
        String module = name.substring(0, name.length() - ".java".length());
        return Files.readString(GAME_TESTS.resolve("NewModulesGameTest.java"))
                .matches("(?s).*\\b(compare|check)\\(\"" + module + "\",.*");
    }

    /** Modules whose scenarios fill a game test of their own. */
    private static final java.util.Map<String, String> OWN_TEST = java.util.Map.of(
            "AutoLog.java", "DedicatedServerGameTest.java", "Pathfinder.java", "NavigatorGameTest.java",
            "Schematic.java", "BuilderGameTest.java");

    /** Modules that predate this work and were shipped before; they are not marked. */
    private static final List<String> PRE_EXISTING = List.of(
            "Aura.java", "TriggerBot.java", "AutoEat.java", "AutoReconnect.java", "AutoTool.java",
            "Flight.java", "Jesus.java", "NoFall.java", "Speed.java", "Sprint.java", "Step.java",
            "BlockESP.java", "Coordinates.java", "Durability.java", "EntityESP.java", "Freecam.java",
            "Fullbright.java", "ModuleList.java", "Notifications.java", "StorageESP.java",
            "TargetHUD.java", "Trajectories.java");

    private static List<Path> moduleFiles() throws IOException {
        try (Stream<Path> files = Files.walk(MODULES)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> !path.getFileName().toString().equals("Module.java"))
                    .filter(path -> !path.getFileName().toString().equals("Category.java"))
                    .toList();
        }
    }

    @Test void everyModuleAddedInThisWorkIsMarkedUntested() throws IOException {
        List<String> unmarked = new ArrayList<>();
        for (Path file : moduleFiles()) {
            String name = file.getFileName().toString();
            if (PRE_EXISTING.contains(name) || VERIFIED_IN_GAME.containsKey(name) || measured(name)) continue;
            String own = OWN_TEST.get(name);
            if (own != null && Files.isRegularFile(GAME_TESTS.resolve(own))) continue;
            if (!Files.readString(file).contains("markExperimental()")) unmarked.add(name);
        }
        assertTrue(unmarked.isEmpty(),
                "New modules must be marked experimental until verified in game: " + unmarked);
    }

    @Test void clearedFlagsNameAScenarioThatExists() throws IOException {
        String behaviour = Files.readString(BEHAVIOUR_TEST);
        List<String> missing = new ArrayList<>();
        for (var entry : VERIFIED_IN_GAME.entrySet()) {
            if (!behaviour.contains("void " + entry.getValue() + "(")) {
                missing.add(entry.getKey() + " -> " + entry.getValue());
            }
        }
        assertTrue(missing.isEmpty(),
                "A cleared flag must point at a game test scenario that still exists: " + missing);
    }

    @Test void modulesVerifiedInGameNoLongerCarryTheFlag() throws IOException {
        List<String> stale = new ArrayList<>();
        for (Path file : moduleFiles()) {
            String name = file.getFileName().toString();
            if (!VERIFIED_IN_GAME.containsKey(name)) continue;
            if (Files.readString(file).contains("markExperimental()")) stale.add(name);
        }
        assertTrue(stale.isEmpty(), "Verified modules should have had the flag removed: " + stale);
    }

    @Test void preExistingModulesAreNotMarked() throws IOException {
        List<String> wronglyMarked = new ArrayList<>();
        for (Path file : moduleFiles()) {
            String name = file.getFileName().toString();
            if (!PRE_EXISTING.contains(name)) continue;
            if (Files.readString(file).contains("markExperimental()")) wronglyMarked.add(name);
        }
        assertTrue(wronglyMarked.isEmpty(), "Shipped modules should not be marked: " + wronglyMarked);
    }

    @Test void theModuleDirectoryIsWhereThisTestThinksItIs() throws IOException {
        assertTrue(Files.isDirectory(MODULES), "module sources moved; update this test");
        assertFalse(moduleFiles().isEmpty());
    }
}
