package me.mrhakan.agalarhack;

import me.mrhakan.agalarhack.events.*;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.InventoryService;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mojang.blaze3d.platform.InputConstants;
import me.mrhakan.agalarhack.managers.CommandManager;
import me.mrhakan.agalarhack.managers.FriendManager;
import me.mrhakan.agalarhack.managers.HudLayoutManager;
import me.mrhakan.agalarhack.managers.KeybindManager;
import me.mrhakan.agalarhack.managers.ModuleManager;
import me.mrhakan.agalarhack.managers.ProfileManager;
import me.mrhakan.agalarhack.managers.SettingsManager;
import me.mrhakan.agalarhack.managers.TargetPolicyManager;
import me.mrhakan.agalarhack.managers.TargetTracker;
import me.mrhakan.agalarhack.managers.UtilityActionManager;
import me.mrhakan.agalarhack.ui.ClickGuiScreen;
import me.mrhakan.agalarhack.ui.Hud;
import me.mrhakan.agalarhack.ui.HudEditorScreen;
import me.mrhakan.agalarhack.ui.ProfileScreen;
import me.mrhakan.agalarhack.ui.TargetPolicyScreen;
import me.mrhakan.agalarhack.ui.overlay.WorldOverlays;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

public class AgalarHackClient implements ClientModInitializer {

    public static final String NAME = "Agalar Hack";
    public static final String MOD_ID = "agalarhack";
    /**
     * The installed version, read from the mod's own metadata. {@code fabric.mod.json} is expanded
     * from {@code mod_version} at build time, so this cannot drift from the jar the way a literal did:
     * 26.2.7 shipped still announcing itself as 26.2.5 in the HUD, the Control Center and the update
     * checker's User-Agent.
     *
     * <p>The raw string is kept in a custom value because Fabric normalises the parsed version:
     * {@code 2.0.01} would come back as {@code 2.0.1}, losing the two-digit update the 2.x.yy scheme
     * is written in.
     */
    public static final String VERSION = installedVersion();
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final EventBus EVENTS = new EventBus((owner, failure) -> LOGGER.error("Event listener failed: {}", owner, failure));
    public static String prefix = ".";

    public static ModuleManager moduleManager = new ModuleManager();
    /** Addons, loaded once during startup between the commands and the module settings. */
    public static final me.mrhakan.agalarhack.services.AddonLoader ADDONS =
            new me.mrhakan.agalarhack.services.AddonLoader();
    public static final SettingsManager SETTINGS_MANAGER = new SettingsManager();
    public static final FriendManager FRIEND_MANAGER = new FriendManager();
    public static final HudLayoutManager HUD_LAYOUT = new HudLayoutManager();
    public static final TargetPolicyManager TARGET_POLICY = new TargetPolicyManager();
    public static final TargetTracker TARGET_TRACKER = new TargetTracker();
    public static final ProfileManager PROFILES = new ProfileManager();
    public static final UtilityActionManager UTILITY_ACTIONS = new UtilityActionManager();

    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "client"));
    private static KeyMapping clickGuiKey;
    public static final me.mrhakan.agalarhack.ui.state.UiSession<Screen> UI_SESSION =
            new me.mrhakan.agalarhack.ui.state.UiSession<>(
                    screen -> screen instanceof me.mrhakan.agalarhack.ui.ClientScreen client ? client.parentScreen() : null,
                    screen -> { if (screen instanceof me.mrhakan.agalarhack.ui.ClientScreen client) client.abandoned(); });

    private static String installedVersion() {
        try {
            return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(MOD_ID)
                    .map(container -> {
                        var metadata = container.getMetadata();
                        var raw = metadata.getCustomValue("agalarhack:version");
                        return raw != null && raw.getType() == net.fabricmc.loader.api.metadata.CustomValue.CvType.STRING
                                ? raw.getAsString() : metadata.getVersion().getFriendlyString();
                    })
                    .filter(version -> !version.isBlank())
                    .orElse("dev");
        } catch (RuntimeException unavailable) {
            return "dev";
        }
    }

    /**
     * Whether a key pressed in one of this client's screens is the one that opened them.
     *
     * <p>Minecraft does not report key mappings while a screen is open, so the screens ask. With a
     * text field focused only a key that types nothing counts, or the menu would close on a letter.
     */
    public static boolean closesMenu(net.minecraft.client.input.KeyEvent event, boolean typing) {
        return clickGuiKey != null && clickGuiKey.matches(event) && !(typing && event.keycode() > 31 && event.keycode() < 0x40000000);
    }

    /** The GUI binding is vanilla-configurable and does not require an exact modifier mask. */
    public static boolean conflictsWithGuiKey(me.mrhakan.agalarhack.input.KeyChord chord) {
        if (clickGuiKey == null || chord.unbound()) return false;
        var key = KeyMappingHelper.getBoundKeyOf(clickGuiKey);
        if (key.getType() == InputConstants.Type.MOUSE) return chord.mouse() && chord.mouseButton() == key.getValue();
        return key.getType() == InputConstants.Type.KEYBOARD && !chord.mouse() && chord.key() == key.getValue();
    }

    @Override
    public void onInitializeClient() {
        var services = ClientServices.registry();
        services.register(EventBus.class, EVENTS);
        services.register(ModuleManager.class, moduleManager);
        services.register(SettingsManager.class, SETTINGS_MANAGER);
        services.register(FriendManager.class, FRIEND_MANAGER);
        services.register(HudLayoutManager.class, HUD_LAYOUT);
        services.register(TargetPolicyManager.class, TARGET_POLICY);
        services.register(TargetTracker.class, TARGET_TRACKER);
        services.register(ProfileManager.class, PROFILES);
        services.register(UtilityActionManager.class, UTILITY_ACTIONS);
        InventoryService inventory = services.register(InventoryService.class, new InventoryService(Minecraft.getInstance(), UTILITY_ACTIONS));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "open-screens", 95, event -> me.mrhakan.agalarhack.services.OpenScreens.tick(event.client()));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "inventory", 90, event -> inventory.tick());
        EVENTS.subscribe(ClientEvents.Disconnected.class, "inventory", 100, event -> inventory.reset());
        var scanners = services.register(me.mrhakan.agalarhack.services.ScannerService.class,
                new me.mrhakan.agalarhack.services.ScannerService(Minecraft.getInstance()));
        services.register(me.mrhakan.agalarhack.services.TargetService.class, new me.mrhakan.agalarhack.services.TargetService(Minecraft.getInstance(), FRIEND_MANAGER, TARGET_POLICY));
        var rotations = services.register(me.mrhakan.agalarhack.services.RotationService.class,
                new me.mrhakan.agalarhack.services.RotationService(Minecraft.getInstance()));
        // Between the modules at 40 and the resolve at 20, so a command's aim is arbitrated against
        // a module's on the same tick rather than a tick behind it.
        var navigator = services.register(me.mrhakan.agalarhack.services.nav.Navigator.class,
                new me.mrhakan.agalarhack.services.nav.Navigator(Minecraft.getInstance(), inventory, rotations));
        var harvester = services.register(me.mrhakan.agalarhack.services.nav.Harvester.class,
                new me.mrhakan.agalarhack.services.nav.Harvester(Minecraft.getInstance(), navigator));
        services.register(me.mrhakan.agalarhack.services.KitService.class, new me.mrhakan.agalarhack.services.KitService(
                net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("agalarhack-kits.json"))).load();
        var errands = services.register(me.mrhakan.agalarhack.services.Errands.class, new me.mrhakan.agalarhack.services.Errands(navigator, harvester, inventory, rotations, UTILITY_ACTIONS));
        // Ahead of the harvester and the navigator, which do what it says.
        EVENTS.subscribe(ClientEvents.ClientTick.class, "errands", 46, event -> errands.tick());
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "errands", 95, event -> errands.stop());
        EVENTS.subscribe(ClientEvents.Disconnected.class, "errands", 95, event -> errands.stop());
        var flyer = services.register(me.mrhakan.agalarhack.services.nav.Flyer.class,
                new me.mrhakan.agalarhack.services.nav.Flyer(Minecraft.getInstance(), navigator, inventory, rotations));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "flyer", 42, event -> flyer.tick());
        navigator.preferences(() -> moduleManager.getModule("Pathfinder") instanceof me.mrhakan.agalarhack.module.movement.Pathfinder pathfinder
                ? pathfinder.preferences() : me.mrhakan.agalarhack.services.nav.Navigator.Preferences.DEFAULT);
        rotations.natural(() -> !(moduleManager.getModule("Pathfinder") instanceof me.mrhakan.agalarhack.module.movement.Pathfinder pathfinder) || pathfinder.preferences().natural());
        navigator.listener(me.mrhakan.agalarhack.commands.impl.Goto::ended);
        var builder = services.register(me.mrhakan.agalarhack.services.builder.Builder.class,
                new me.mrhakan.agalarhack.services.builder.Builder(navigator, harvester, inventory, rotations, UTILITY_ACTIONS));
        builder.preferences(() -> ((me.mrhakan.agalarhack.module.world.Schematic) moduleManager.getModule("Schematic")).preferences());
        EVENTS.subscribe(ClientEvents.ClientTick.class, "builder", 46, event -> builder.tick());
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "builder", 95, event -> builder.unload());
        EVENTS.subscribe(ClientEvents.Disconnected.class, "builder", 95, event -> builder.unload());
        harvester.listener(me.mrhakan.agalarhack.commands.impl.Mine::ended);
        var grind = services.register(me.mrhakan.agalarhack.services.GrindExecutor.class,
                new me.mrhakan.agalarhack.services.GrindExecutor(Minecraft.getInstance(), inventory,
                        scanners, rotations, navigator, harvester));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "autogrind", 45, event -> grind.tick());
        // Once everybody who walks the player has decided, and before the modules have their turn at 40.
        var company = services.register(me.mrhakan.agalarhack.services.Company.class, new me.mrhakan.agalarhack.services.Company(Minecraft.getInstance(), moduleManager,
                () -> !(moduleManager.getModule("Pathfinder") instanceof me.mrhakan.agalarhack.module.movement.Pathfinder pathfinder) || pathfinder.getBooleanSetting("othersWait", true),
                () -> navigator.active() || flyer.active(),
                () -> harvester.active() || grind.running() || builder.running() || errands.doing() != null,
                message -> services.find(me.mrhakan.agalarhack.services.NotificationService.class).ifPresent(notes -> notes.publish(me.mrhakan.agalarhack.services.NotificationService.Type.INFO, message))));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "company", 41, event -> company.tick());
        navigator.company(company);
        // After AutoGrind has said what it wants, and ahead of the aim being settled for the tick.
        EVENTS.subscribe(ClientEvents.ClientTick.class, "harvester", 44, event -> harvester.tick());
        EVENTS.subscribe(ClientEvents.ClientTick.class, "navigator", 43, event -> navigator.tick());
        EVENTS.subscribe(ClientEvents.ChunkUnloaded.class, "navigator-passed", 0, event -> navigator.leaves(event.chunk()));
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "navigator-world", 90, event -> {
            // Whoever is on the way somewhere is told why they are not any more.
            String why = event.ready() ? "you are in another world now" : "you died";
            harvester.cutShort(why); flyer.stop(); navigator.worldChanged(why);
        });
        EVENTS.subscribe(ClientEvents.Disconnected.class, "navigator-disconnect", 90, event -> { harvester.stop(); flyer.stop(); navigator.worldChanged(null); });
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "autogrind-world", 100, event -> grind.worldChanged());
        EVENTS.subscribe(ClientEvents.Disconnected.class, "autogrind-disconnect", 100, event -> grind.reset());
        var look = services.register(me.mrhakan.agalarhack.services.LookController.class,
                new me.mrhakan.agalarhack.services.LookController());
        EVENTS.subscribe(ClientEvents.ClientTick.class, "look", 35, event -> {
            var player = event.client().player;
            if (player == null) { look.cancel(); return; }
            var aim = look.tick(player.getYRot(), player.getXRot());
            if (aim == null) {
                rotations.release("look");
                return;
            }
            rotations.request(new me.mrhakan.agalarhack.services.RotationService.Request("look",
                    me.mrhakan.agalarhack.commands.impl.Look.priority(),
                    aim.smooth() ? me.mrhakan.agalarhack.services.RotationService.Mode.SMOOTH
                            : me.mrhakan.agalarhack.services.RotationService.Mode.CLIENT,
                    aim.yaw(), aim.pitch(), aim.speed(), aim.maxYawStep(), aim.maxPitchStep(), false));
        });
        EVENTS.subscribe(ClientEvents.ClientTick.class, "rotations", 20, event -> rotations.resolve());
        EVENTS.subscribe(ClientEvents.Disconnected.class, "rotations", 100, event -> rotations.clear());
        // A held aim belongs to the world it was asked for. Its coordinates were resolved to angles
        // when the command ran, so carrying it into another dimension points the player at a number
        // that means nothing there - and it would take rotation control straight back off the clear
        // above. The budget would expire it in three seconds; that is three seconds too long.
        EVENTS.subscribe(ClientEvents.Disconnected.class, "look", 100, event -> look.cancel());
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "look", 100, event -> look.cancel());
        var notifications = services.register(me.mrhakan.agalarhack.services.NotificationService.class,
                new me.mrhakan.agalarhack.services.NotificationService());
        var hudRegistry=services.register(me.mrhakan.agalarhack.ui.hud.HudRegistry.class,new me.mrhakan.agalarhack.ui.hud.HudRegistry(HUD_LAYOUT));
        var notificationHud = new me.mrhakan.agalarhack.ui.NotificationHud(notifications, moduleManager);
        hudRegistry.register(new me.mrhakan.agalarhack.ui.hud.HudRegistry.Component("notifications","Notifications",notificationHud::width,notificationHud::height,notificationHud::render),
                new HudLayoutManager.WidgetState(HudLayoutManager.Anchor.BOTTOM_RIGHT,8,8,true));
        var context = services.register(me.mrhakan.agalarhack.services.ServerContextService.class,
                new me.mrhakan.agalarhack.services.ServerContextService(EVENTS));
        var input = services.register(me.mrhakan.agalarhack.services.InputStateService.class,
                new me.mrhakan.agalarhack.services.InputStateService(EVENTS));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "server-context", 300, event -> context.tick(event.client()));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "input", 200, event -> input.tick(event.client()));
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "world-services", 100, event -> {
            inventory.reset();
            rotations.clear();
            // A key request made in the world being left must not be applied in the one being entered.
            me.mrhakan.agalarhack.services.PlayerInputOverrides.clear();
        });
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "module-lifecycle", 0, event -> moduleManager.onWorldChanged(event.ready()));
        EVENTS.subscribe(ClientEvents.Disconnected.class, "server-context", 110, event -> context.disconnected());
        services.register(me.mrhakan.agalarhack.services.RenderService.class, new me.mrhakan.agalarhack.services.RenderService());
        services.register(me.mrhakan.agalarhack.services.MenuService.class, new me.mrhakan.agalarhack.services.MenuService()).load();
        var themes=services.register(me.mrhakan.agalarhack.services.ThemeService.class,new me.mrhakan.agalarhack.services.ThemeService());
        var waypoints = services.register(me.mrhakan.agalarhack.services.WaypointService.class,
                new me.mrhakan.agalarhack.services.WaypointService());
        var scout = services.register(me.mrhakan.agalarhack.services.Scout.class, new me.mrhakan.agalarhack.services.Scout(flyer, waypoints));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "scout", 41, event -> scout.tick());
        EVENTS.subscribe(ClientEvents.ChunkLoaded.class, "scout", 0, event -> scout.saw(event.chunk()));
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "scout", 95, event -> scout.stop());
        EVENTS.subscribe(ClientEvents.Disconnected.class, "scout", 95, event -> scout.stop());
        var timings = services.register(me.mrhakan.agalarhack.services.ModuleTimings.class,
                new me.mrhakan.agalarhack.services.ModuleTimings());
        var overlayTimings = services.register(me.mrhakan.agalarhack.services.OverlayTimings.class,
                new me.mrhakan.agalarhack.services.OverlayTimings());
        var movement = services.register(me.mrhakan.agalarhack.services.MovementStats.class,
                new me.mrhakan.agalarhack.services.MovementStats());
        var packets = services.register(me.mrhakan.agalarhack.services.PacketRates.class,
                new me.mrhakan.agalarhack.services.PacketRates());
        // Published to the network thread, which counts into it without touching the registry.
        packets.install();
        EVENTS.subscribe(ClientEvents.ClientTick.class, "packet-rates", 58,
                event -> packets.tick(System.nanoTime() / 1_000_000L));
        // A new connection counts from zero; the previous server's rate says nothing about this one.
        EVENTS.subscribe(ClientEvents.Disconnected.class, "packet-rates-disconnect", 100, event -> packets.reset());
        EVENTS.subscribe(ClientEvents.ClientTick.class, "movement-stats", 55, event -> {
            var player = Minecraft.getInstance().player;
            if (player == null) movement.reset();
            else movement.sample(player.getX(), player.getY(), player.getZ());
        });
        // A new world or a fresh connection is a different situation; smearing across it would lie.
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "movement-stats-world", 100, event -> movement.reset());
        EVENTS.subscribe(ClientEvents.Disconnected.class, "movement-stats-disconnect", 100, event -> movement.reset());
        // Ahead of the module tick (priority 30 below) so a tick is counted from its own beginning.
        EVENTS.subscribe(ClientEvents.ClientTick.class, "module-timings", 60, event -> timings.beginTick());
        EVENTS.subscribe(ClientEvents.Disconnected.class, "module-timings-disconnect", 100, event -> timings.clear());
        // Frames are opened by WorldOverlays itself; only the reset on a new connection lives here.
        EVENTS.subscribe(ClientEvents.Disconnected.class, "overlay-timings-disconnect", 100, event -> overlayTimings.clear());
        EVENTS.subscribe(ClientEvents.ClientTick.class, "scanners", 30, event -> scanners.tick());
        EVENTS.subscribe(ClientEvents.WorldChanged.class, "scanner-world", 100, event -> scanners.reset());
        EVENTS.subscribe(ClientEvents.Disconnected.class, "scanner-disconnect", 100, event -> scanners.reset());
        me.mrhakan.agalarhack.config.BoundedJsonFile.notices(me.mrhakan.agalarhack.services.FileNotices::tell);
        EVENTS.subscribe(ClientEvents.ClientTick.class, "file-notices", 0, event -> me.mrhakan.agalarhack.services.FileNotices.tick(event.client()));
        themes.load();
        waypoints.load();
        FRIEND_MANAGER.load();
        HUD_LAYOUT.load();
        TARGET_POLICY.load();
        PROFILES.loadBindings();
        // This order is load-bearing, not tidiness. CommandManager.init() starts with a clear(), so
        // an addon command registered before it is wiped; loadModules() is what applies saved
        // settings, so an addon module registered after it never gets any. Addons therefore go
        // between the two, which means init() has to come first.
        CommandManager.init();
        services.register(me.mrhakan.agalarhack.services.AddonLoader.class, ADDONS);
        ADDONS.load();
        moduleManager.loadModules();
        var notificationModule = moduleManager.getModule("Notifications");
        notifications.setEnabled(notificationModule != null && notificationModule.isToggled());
        var updateChecker = services.register(me.mrhakan.agalarhack.services.GitHubUpdateChecker.class,
                new me.mrhakan.agalarhack.services.GitHubUpdateChecker(notifications,
                        () -> notificationModule != null && notificationModule.isToggled()
                                && notificationModule.getBooleanSetting("updateChecks", true)));
        updateChecker.register(EVENTS);
        // The bus detaches a listener that throws, which would disable chat handling for every chat
        // module for the rest of the session because they share one callback. Each module runs inside
        // the guard instead, so a failure costs only the module that caused it.
        var moduleGuard = services.register(me.mrhakan.agalarhack.services.ModuleGuard.class,
                new me.mrhakan.agalarhack.services.ModuleGuard((module, failure) -> {
                    LOGGER.error("Disabling module after a callback failure: {}", module.getName(), failure);
                    moduleManager.forceDisable(module);
                    SETTINGS_MANAGER.updateSettings();
                    notifications.publish(me.mrhakan.agalarhack.services.NotificationService.Type.ERROR,
                            module.getName() + " disabled after an error");
                }));
        EVENTS.subscribe(ClientEvents.ChatReceived.class, "chat-modules", 0, event -> {
            var mentions = moduleManager.getModule("ChatMentions");
            if (mentions instanceof me.mrhakan.agalarhack.module.misc.ChatMentions chat && chat.isToggled()) {
                moduleGuard.run(chat, () -> chat.onChatMessage(event.message(), event.gameMessage()));
            }
            var accept = moduleManager.getModule("AutoAccept");
            if (accept instanceof me.mrhakan.agalarhack.module.misc.AutoAccept auto && auto.isToggled()) {
                // Game messages carry plugin request lines on most servers, so both kinds are offered;
                // the module's own rules decide, not the message kind.
                moduleGuard.run(auto, () -> auto.onChatMessage(event.message()));
            }
            var filter = moduleManager.getModule("ChatFilter");
            if (filter instanceof me.mrhakan.agalarhack.module.misc.ChatFilter chatFilter && chatFilter.isToggled()) {
                // A filter that throws must not hide the message: failing open keeps chat readable,
                // which is the safer of the two outcomes for something that decides what you see.
                boolean[] hide = { false };
                moduleGuard.run(chatFilter, () -> hide[0] = chatFilter.shouldHide(event.message(), event.gameMessage()));
                if (hide[0]) event.veto();
            }
        });

        clickGuiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.agalarhack.open_gui",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_RSHIFT,
                KEY_CATEGORY));

        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !CommandManager.handleChat(message));
        ClientSendMessageEvents.CHAT.register(message -> {
            if (moduleManager.getModule("ChatMentions") instanceof me.mrhakan.agalarhack.module.misc.ChatMentions mentions) mentions.said(message);
        });

        EVENTS.subscribe(ClientEvents.Disconnected.class, "disconnect", 0, event -> {
            me.mrhakan.agalarhack.services.PlayerInputOverrides.clear();
            // First, while everything is as the player had it.
            PROFILES.onDisconnect();
            moduleManager.onDisconnect();
            TARGET_TRACKER.clear();
        });

        EVENTS.subscribe(ClientEvents.ClientTick.class, "utility-actions", 100, event -> UTILITY_ACTIONS.beginTick());
        EVENTS.subscribe(ClientEvents.ClientTick.class, "profiles", 80, event -> PROFILES.tick(event.client()));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "keybinds", 60, event -> KeybindManager.tick(event.client()));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "modules", 40, event -> moduleManager.tick(event.client()));
        EVENTS.subscribe(ClientEvents.ClientTick.class, "gui-key", 0, event -> {
            var client = event.client();

            while (clickGuiKey.consumeClick()) {
                if (client.player == null) {
                    continue;
                }
                if (client.gui.screen() == null) client.gui.setScreen(me.mrhakan.agalarhack.ui.MenuTools.menu());
            }
        });

        Hud hud = new Hud();
        EVENTS.subscribe(ClientEvents.HudRender.class, "hud", 0, event -> hud.extractRenderState(event.graphics()));
        EVENTS.subscribe(ClientEvents.RenderSubmit.class, "world-overlays", 0, event -> WorldOverlays.collect(event.context()));
        FabricEventBridge.register(EVENTS);
    }

}
