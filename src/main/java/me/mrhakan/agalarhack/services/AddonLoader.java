package me.mrhakan.agalarhack.services;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import java.util.function.Consumer;
import me.mrhakan.agalarhack.api.AddonContext;
import me.mrhakan.agalarhack.api.AddonEvents;
import me.mrhakan.agalarhack.api.AddonWidget;
import me.mrhakan.agalarhack.api.AgalarHackApi;
import me.mrhakan.agalarhack.api.AgalarHackAddon;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.events.ClientEvents;
import me.mrhakan.agalarhack.events.EventBus;
import me.mrhakan.agalarhack.managers.HudLayoutManager;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.hud.HudRegistry;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Finds addons through the Fabric loader and gives each one a turn.
 *
 * <p>Discovery is the loader's job. An addon is an ordinary Fabric mod declaring an
 * {@code agalarhack} entrypoint, so version conflicts, load order and metadata are all handled by
 * something that already does them properly — there is no folder scan and no class loader here.
 *
 * <p>Each addon is called inside its own guard, so a broken addon does not stop the client or any
 * other addon. Its registrations stop where it threw rather than being undone: a module already
 * registered stays registered and working, which is better for the player than tearing down
 * something that functions, and the recorded counts say how far it got. The same applies to an addon
 * that registers a module whose name is already taken - that is its mistake to fix, and it is
 * reported against its own id.
 */
public final class AddonLoader {
    /** What loaded, and what did not, for the {@code .addons} command to report. */
    public record Loaded(String id, String name, String version, int modules, int commands, int widgets,
                         String failure) {
        public boolean ok() { return failure == null; }
    }

    /** Below everything the client does itself, so that an addon sees the outcome of it. A world is left before the next is joined. */
    private static final int LEFT = -99, JOINED = -100;

    private final List<Loaded> loaded = new ArrayList<>();
    private boolean ran;

    public List<Loaded> loaded() { return List.copyOf(loaded); }

    /** True once loading has been attempted, whether or not anything was found. */
    public boolean ran() { return ran; }

    /**
     * Calls every declared addon once.
     *
     * <p>Must run after the commands are registered and before modules are loaded: an addon module
     * registered after {@code loadModules} never receives its saved settings, and an addon command
     * registered before {@code CommandManager.init} is wiped by the {@code clear()} it starts with.
     */
    public void load() {
        if (ran) return;
        ran = true;
        List<net.fabricmc.loader.api.entrypoint.EntrypointContainer<AgalarHackAddon>> found;
        try {
            found = FabricLoader.getInstance()
                    .getEntrypointContainers(AgalarHackApi.ENTRYPOINT, AgalarHackAddon.class);
        } catch (RuntimeException failure) {
            AgalarHackClient.LOGGER.error("Could not read addon entrypoints; continuing without addons",
                    failure);
            return;
        }
        for (var container : found) {
            var metadata = container.getProvider().getMetadata();
            Registrar registrar = new Registrar(metadata.getId(), metadata.getName(),
                    metadata.getVersion().getFriendlyString());
            try {
                container.getEntrypoint().onAgalarHackReady(registrar);
                loaded.add(registrar.result(null));
                AgalarHackClient.LOGGER.info("Loaded addon {} {} ({} module(s), {} command(s))",
                        registrar.name, registrar.version, registrar.modules, registrar.commands);
            } catch (RuntimeException | LinkageError failure) {
                loaded.add(registrar.result(failure.toString()));
                registrar.shutDown();
                AgalarHackClient.LOGGER.error("Addon {} failed to load; it has been skipped",
                        registrar.id, failure);
            }
        }
    }

    /** The published surface, one instance per addon so each is told only about itself. */
    private final class Registrar implements AddonContext, AddonEvents {
        private final String id;
        private final String name;
        private final String version;
        private final org.slf4j.Logger logger;
        private int modules;
        private int commands;
        private final List<AddonWidget> widgets = new ArrayList<>();
        private final List<EventBus.Subscription> subscriptions = new ArrayList<>();
        /** Something of this addon's threw. It gets no more events and draws nothing until the next start. */
        private boolean shut;

        private Registrar(String id, String name, String version) {
            this.id = id;
            this.name = name;
            this.version = version;
            this.logger = org.slf4j.LoggerFactory.getLogger("agalarhack-addon/" + id);
        }

        @Override public String id() { return id; }

        @Override public String name() { return name; }

        @Override public String version() { return version; }

        @Override public org.slf4j.Logger logger() { return logger; }

        @Override
        public void addModule(Module module) {
            if (module == null) throw new IllegalArgumentException("Addon " + id + " added a null module");
            AgalarHackClient.moduleManager.register(module);
            modules++;
        }

        @Override
        public void addCommand(Command command) {
            if (command == null) throw new IllegalArgumentException("Addon " + id + " added a null command");
            me.mrhakan.agalarhack.managers.CommandManager.register(command);
            commands++;
        }

        // ------------------------------------------------------------ since API 2

        @Override
        public void addWidget(AddonWidget widget) {
            if (widget == null) throw new IllegalArgumentException("Addon " + id + " added a null widget");
            if (widget.id() == null || !widget.id().matches("[a-z0-9_-]{1,32}")) throw new IllegalArgumentException("Addon " + id + " added a widget with the id " + widget.id());
            if (widgets.stream().anyMatch(other -> other.id().equals(widget.id()))) throw new IllegalStateException("Addon " + id + " already has a widget " + widget.id());
            String full = id + "." + widget.id();
            var layout = AgalarHackClient.HUD_LAYOUT;
            ClientServices.require(HudRegistry.class).register(new HudRegistry.Component(full, widget.title(), () -> shut ? 0 : widget.width(), () -> shut ? 0 : widget.height(), event -> {
                if (shut) return;
                var graphics = event.graphics();
                graphics.pose().pushMatrix();
                try {
                    graphics.pose().translate(layout.resolveX(full, graphics.guiWidth(), widget.width()), layout.resolveY(full, graphics.guiHeight(), widget.height()));
                    widget.render(graphics);
                } finally { graphics.pose().popMatrix(); }
            }), new HudLayoutManager.WidgetState(HudLayoutManager.Anchor.TOP_LEFT, 8, 60 + 40 * widgets.size(), true));
            widgets.add(widget);
        }

        @Override public AddonEvents events() { return this; }

        @Override
        public void notify(Notice kind, String text) {
            if (kind == null || text == null || text.isBlank()) throw new IllegalArgumentException("Addon " + id + " sent an empty notice");
            ClientServices.require(NotificationService.class).publish(NotificationService.Type.valueOf(kind.name()), text);
        }

        @Override public Subscription onTick(Runnable listener) {
            return listen(ClientEvents.ClientTick.class, event -> { if (event.client().player != null && event.client().level != null) listener.run(); }, listener);
        }
        @Override public Subscription onWorldJoined(Runnable listener) {
            // The client also says so after a death. The world is the same one then.
            Object[] in = new Object[1];
            return both(listen(ClientEvents.WorldChanged.class, JOINED, event -> {
                if (!event.ready() || event.level() == in[0]) return;
                in[0] = event.level();
                listener.run();
            }, listener), listen(ClientEvents.Disconnected.class, JOINED, event -> in[0] = null, listener));
        }
        @Override public Subscription onWorldLeft(Runnable listener) {
            Object[] in = new Object[1];
            return both(listen(ClientEvents.WorldChanged.class, LEFT, event -> {
                boolean gone = in[0] != null && event.level() != in[0];
                if (event.level() != in[0]) in[0] = event.ready() ? event.level() : null;
                if (gone) listener.run();
            }, listener), listen(ClientEvents.Disconnected.class, LEFT, event -> {
                boolean gone = in[0] != null;
                in[0] = null;
                if (gone) listener.run();
            }, listener));
        }
        private Subscription both(Subscription one, Subscription other) { return () -> { one.close(); other.close(); }; }
        @Override public Subscription onChat(Consumer<Chat> listener) {
            return listen(ClientEvents.ChatReceived.class, event -> listener.accept(new Chat() {
                @Override public String text() { return event.message(); }
                @Override public boolean fromGame() { return event.gameMessage(); }
                @Override public void hide() { event.veto(); }
            }), listener);
        }

        private <T> Subscription listen(Class<T> type, Consumer<T> callback, Object listener) { return listen(type, JOINED, callback, listener); }

        private <T> Subscription listen(Class<T> type, int priority, Consumer<T> callback, Object listener) {
            if (listener == null) throw new IllegalArgumentException("Addon " + id + " added a null listener");
            var subscription = ClientServices.require(EventBus.class).subscribe(type, "addon " + id, priority, event -> {
                if (shut) return;
                try { callback.accept(event); }
                catch (RuntimeException | LinkageError failure) { fail(failure); }
            });
            subscriptions.add(subscription);
            return () -> { if (subscriptions.remove(subscription)) subscription.close(); };
        }

        private void fail(Throwable failure) {
            AgalarHackClient.LOGGER.error("Addon {} failed and has been switched off", id, failure);
            shutDown();
            loaded.replaceAll(record -> record.id().equals(id) && record.ok() ? result(failure.toString()) : record);
            ClientServices.require(NotificationService.class).publish(NotificationService.Type.ERROR, name + " failed and has been switched off");
        }

        private void shutDown() {
            shut = true;
            subscriptions.forEach(EventBus.Subscription::close);
            subscriptions.clear();
        }

        private Loaded result(String failure) {
            return new Loaded(id, name, version, modules, commands, widgets.size(), failure);
        }
    }
}
