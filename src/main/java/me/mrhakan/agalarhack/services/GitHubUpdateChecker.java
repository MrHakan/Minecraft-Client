package me.mrhakan.agalarhack.services;

import com.google.gson.JsonParser;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.events.ClientEvents;
import me.mrhakan.agalarhack.events.EventBus;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks GitHub's latest stable release once per client launch without blocking the game thread.
 *
 * <p>What it says depends on the version, not on whether the two builds are the same commit. A build
 * made from a branch, or a release that is still newer than what GitHub lists, used to be told that
 * an update was available when there was nothing to update to.
 */
public final class GitHubUpdateChecker {
    private static final URI LATEST_RELEASE = URI.create(
            "https://api.github.com/repos/MrHakan/Minecraft-Client/releases/latest");
    private static final Pattern FULL_COMMIT = Pattern.compile("(?i)\\+([0-9a-f]{40})(?:\\b|$)");
    private static final Pattern VERSION = Pattern.compile("(?i)\\bv?([0-9]{1,4}\\.[0-9]{1,4}\\.[0-9]{1,4})\\b");
    /** The first line of the release notes, written by tools/release_notes.py. */
    private static final Pattern MINECRAFT = Pattern.compile("Minecraft ([0-9]{1,4}(?:\\.[0-9]{1,4}){1,2})");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private final NotificationService notifications;
    private final BooleanSupplier updateChecksEnabled;
    private final AtomicBoolean checkStarted = new AtomicBoolean();
    private EventBus events;
    private EventBus.Subscription pendingWorldSubscription;
    private String pendingMessage;

    public GitHubUpdateChecker(NotificationService notifications, BooleanSupplier updateChecksEnabled) {
        this.notifications = Objects.requireNonNull(notifications);
        this.updateChecksEnabled = Objects.requireNonNull(updateChecksEnabled);
    }

    public void register(EventBus events) {
        this.events = Objects.requireNonNull(events);
        ClientLifecycleEvents.CLIENT_STARTED.register(this::checkOnce);
    }

    private void checkOnce(Minecraft client) {
        if (!checkStarted.compareAndSet(false, true) || shouldSkipCheck()) return;

        String installedCommit = installedCommit();
        String minecraft = net.minecraft.SharedConstants.getCurrentVersion().name();
        HttpRequest request = HttpRequest.newBuilder(LATEST_RELEASE)
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "AgalarHack/" + AgalarHackClient.VERSION)
                .GET()
                .build();

        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(response -> {
                    if (response.statusCode() != 200) {
                        throw new IllegalStateException("GitHub releases API returned HTTP " + response.statusCode());
                    }
                    return parseLatestRelease(response.body());
                })
                .thenAccept(release -> {
                    String message = message(AgalarHackClient.VERSION, installedCommit, minecraft, release);
                    if (message != null) client.execute(() -> queueNotification(client, message));
                })
                .exceptionally(failure -> {
                    AgalarHackClient.LOGGER.debug("GitHub release check failed", failure);
                    return null;
                });
    }

    private void queueNotification(Minecraft client, String message) {
        if (client.player != null) {
            notifications.publish(NotificationService.Type.INFO, message);
            return;
        }
        pendingMessage = message;
        pendingWorldSubscription = events.subscribe(ClientEvents.WorldChanged.class,
                "github-update-notification", 10, event -> {
                    if (!event.ready() || client.player == null || pendingMessage == null) return;
                    String readyMessage = pendingMessage;
                    pendingMessage = null;
                    EventBus.Subscription subscription = pendingWorldSubscription;
                    pendingWorldSubscription = null;
                    if (subscription != null) subscription.close();
                    notifications.publish(NotificationService.Type.INFO, readyMessage);
                });
    }

    private boolean shouldSkipCheck() {
        return shouldSkipCheck(updateChecksEnabled.getAsBoolean(),
                FabricLoader.getInstance().isDevelopmentEnvironment(),
                Boolean.getBoolean("agalarhack.disableUpdateCheck"));
    }

    static boolean shouldSkipCheck(boolean updateChecksEnabled, boolean developmentEnvironment,
                                   boolean disabledByProperty) {
        return !updateChecksEnabled || developmentEnvironment || disabledByProperty;
    }

    private static String installedCommit() {
        return FabricLoader.getInstance().getModContainer(AgalarHackClient.MOD_ID)
                .map(container -> {
                    var value = container.getMetadata().getCustomValue("agalarhack:commit");
                    return value == null ? "" : value.getAsString();
                })
                .orElse("");
    }

    static Release parseLatestRelease(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) return null;
        try {
            var json = JsonParser.parseString(responseBody);
            if (!json.isJsonObject()) return null;
            var nameValue = json.getAsJsonObject().get("name");
            if (nameValue == null || !nameValue.isJsonPrimitive() || !nameValue.getAsJsonPrimitive().isString()) {
                return null;
            }
            String name = nameValue.getAsString();
            Matcher versionMatcher = VERSION.matcher(name);
            if (!versionMatcher.find()) return null;
            Matcher commitMatcher = FULL_COMMIT.matcher(name);
            String commit = commitMatcher.find() ? commitMatcher.group(1).toLowerCase(Locale.ROOT) : "";
            var body = json.getAsJsonObject().get("body");
            Matcher minecraft = MINECRAFT.matcher(body != null && body.isJsonPrimitive() ? body.getAsString() : "");
            return new Release(versionMatcher.group(1), commit, minecraft.find() ? minecraft.group(1) : "");
        } catch (RuntimeException malformedJson) {
            return null;
        }
    }

    private static boolean isFullCommit(String value) {
        return value != null && value.matches("(?i)[0-9a-f]{40}");
    }

    /** What the latest release is to the one that is running. */
    enum Standing { NEWER, SAME, OTHER_BUILD, OLDER, UNKNOWN }

    static Standing compare(String installedVersion, String installedCommit, Release latest) {
        if (latest == null) return Standing.UNKNOWN;
        int[] ours = parts(installedVersion), theirs = parts(latest.version());
        if (ours == null || theirs == null) return Standing.UNKNOWN;
        int order = java.util.Arrays.compare(theirs, ours);
        if (order != 0) return order > 0 ? Standing.NEWER : Standing.OLDER;
        return isFullCommit(installedCommit) && isFullCommit(latest.commit()) && !installedCommit.equalsIgnoreCase(latest.commit())
                ? Standing.OTHER_BUILD : Standing.SAME;
    }

    /** Numbers, so that 2.0.10 follows 2.0.09 and 2.10.00 follows 2.9.00. */
    private static int[] parts(String version) {
        if (version == null || !version.matches("[0-9]{1,4}\\.[0-9]{1,4}\\.[0-9]{1,4}")) return null;
        return java.util.Arrays.stream(version.split("\\.")).mapToInt(Integer::parseInt).toArray();
    }

    /** @return what to tell the player, or null when there is nothing worth interrupting them for */
    static String message(String installedVersion, String installedCommit, String minecraft, Release latest) {
        return switch (compare(installedVersion, installedCommit, latest)) {
            case NEWER -> "Agalar Hack " + latest.version() + " is out; you have " + installedVersion
                    // An update that needs another game version is a different decision than one that does not.
                    + (latest.minecraft().isEmpty() || latest.minecraft().equals(minecraft) ? "" : ". It needs Minecraft " + latest.minecraft());
            case OTHER_BUILD -> "This is not the released build of " + installedVersion;
            case SAME, OLDER, UNKNOWN -> null;
        };
    }

    /**
     * @param commit the full commit the release was built from, or "" when its name does not say
     * @param minecraft the Minecraft version it needs, or "" when its notes do not say
     */
    record Release(String version, String commit, String minecraft) { }
}
