package me.mrhakan.agalarhack.module.render;

import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.services.NotificationService;

public final class Notifications extends Module {
    private String lastPosition;
    public Notifications() { super("Notifications", Category.RENDER, "Bounded first-party status and error toasts"); }
    @Override public boolean showsItself() { return true; }
    @Override public void selfSettings() {
        settings.setSetting("enabled", true);
        addNumberSetting("duration", 4, 0.5, 30, "Seconds each new notification remains visible");
        addNumberSetting("maximum", 5, 1, 10, "Maximum queued notifications");
        addChoiceSetting("position", "bottom_right", "Default corner; HUD editor can override placement", "bottom_right", "top_right", "bottom_left", "top_left");
        addBooleanSetting("animations", true, "Ease notifications into view");
        addBooleanSetting("moduleToggles", true, "Notify when a module is enabled or disabled");
        addBooleanSetting("updateChecks", true, "Check GitHub once at startup for a newer stable release");
        addBooleanSetting("sound", false, "Play a short cue when a notification appears");
        addNumberSetting("soundVolume", 0.5, 0.05, 1.0, "Notification cue volume");
        addChoiceSetting("soundFor", "all", "Which severities are audible", "all", "warnings", "errors");
    }
    @Override public void onEnable() {
        var notifications = service(NotificationService.class);
        notifications.setEnabled(true);
        notifications.onPublished(notice -> {
            if (!getBooleanSetting("sound", false)) return;
            if (!me.mrhakan.agalarhack.services.NotificationSounds.audible(notice.type(), getStringSetting("soundFor", "all"))) return;
            me.mrhakan.agalarhack.services.NotificationSounds.play(notice.type(), (float) getNumberSetting("soundVolume", 0.5));
        });
        onUpdate();
    }
    @Override public void onDisable() {
        var notifications = service(NotificationService.class);
        notifications.onPublished(null);
        notifications.setEnabled(false);
    }
    @Override public boolean runsWithoutWorld() { return true; }
    @Override public void onUpdate() {
        String position=getStringSetting("position","bottom_right");
        if(lastPosition!=null && !lastPosition.equals(position)) {
            var layout=service(me.mrhakan.agalarhack.managers.HudLayoutManager.class);
            layout.get("notifications").anchor=me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.valueOf(position.toUpperCase(java.util.Locale.ROOT));
            layout.save();
        }
        lastPosition=position;
        service(NotificationService.class).configure((int) getNumberSetting("maximum", 5), (long) (getNumberSetting("duration", 4) * 1000));
    }
}
