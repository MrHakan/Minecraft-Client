package me.mrhakan.agalarhack.ui;

import me.mrhakan.agalarhack.events.ClientEvents;
import me.mrhakan.agalarhack.managers.HudLayoutManager;
import me.mrhakan.agalarhack.managers.ModuleManager;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.NotificationService;
import me.mrhakan.agalarhack.services.ThemeService;
import me.mrhakan.agalarhack.ui.hud.HudText;
import me.mrhakan.agalarhack.ui.hud.NotificationLayout;
import net.minecraft.client.Minecraft;

public final class NotificationHud {
    private final NotificationService notifications;
    private final ModuleManager modules;
    private int measuredWidth = 220, measuredHeight = 25;
    public NotificationHud(NotificationService notifications, ModuleManager modules) {
        this.notifications = notifications; this.modules = modules;
    }
    public int width() { return measuredWidth; }
    public int height() { return measuredHeight; }
    public void render(ClientEvents.HudRender event) {
        var module = modules.getModule("Notifications");
        var notices = notifications.visible();
        if (module == null || !module.isToggled() || notices.isEmpty()) {
            measuredWidth = 220; measuredHeight = 25;
            return;
        }
        var graphics = event.graphics();
        var font = Minecraft.getInstance().font;
        var layout = ClientServices.require(HudLayoutManager.class);
        var bounds = NotificationLayout.measure(notices.stream().map(notice -> font.width(notice.text())).toList(),
                layout.logicalWidth(graphics.guiWidth()), layout.logicalHeight(graphics.guiHeight()), font.lineHeight);
        measuredWidth = bounds.width(); measuredHeight = bounds.height();
        if (bounds.rows() == 0) return;
        var anchor = layout.get("notifications").anchor;
        boolean left = anchor == HudLayoutManager.Anchor.TOP_LEFT || anchor == HudLayoutManager.Anchor.BOTTOM_LEFT;
        // Where there is no room for all, the newest. And one is worth more than what it covers for a moment.
        int each = bounds.rowHeight() + NotificationLayout.GAP;
        var at = layout.placeList("notifications", graphics.guiWidth(), graphics.guiHeight(), bounds.width(), -NotificationLayout.GAP, each, bounds.rows());
        if (at == null) at = layout.placeAnyway("notifications", graphics.guiWidth(), graphics.guiHeight(), bounds.width(), bounds.rowHeight());
        measuredHeight = at.height();
        int baseX = at.x(), baseY = at.y();
        var theme = ClientServices.require(ThemeService.class).current();
        long now = notifications.now();
        int rows = (at.height() + NotificationLayout.GAP) / each;
        for (int row = 0; row < rows; row++) {
            var notice = notices.get(notices.size() - rows + row);
            int y = baseY + row * each;
            double progress = Math.max(0, Math.min(1, (now - notice.created()) * theme.animationSpeed / 180.0));
            int offset = module.getBooleanSetting("animations", true) && theme.motionEnabled() ? (int)((1 - progress) * 20) : 0;
            int x = baseX + (left ? -offset : offset);
            int color = switch (notice.type()) {
                case INFO -> ClientUiTheme.ACCENT; case SUCCESS -> ClientUiTheme.SUCCESS; case WARNING -> ClientUiTheme.WARNING; case ERROR -> ClientUiTheme.DANGER;
            };
            ClientUiTheme.surface(graphics, x, y, bounds.width(), bounds.rowHeight(), ClientUiTheme.PANEL, ClientUiTheme.BORDER);
            ClientUiTheme.star(graphics, x + 11, y + bounds.rowHeight() / 2, 5, color);
            graphics.text(font, HudText.fitWithEllipsis(notice.text(), Math.max(1, bounds.width() - 28), value -> font.width(value),
                        (value, width) -> font.plainSubstrByWidth(value, width)),
                    x + 21, y + 8, ClientUiTheme.TEXT, false);
        }
    }
}
