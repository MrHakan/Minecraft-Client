package me.mrhakan.agalarhack.ui.components;

import java.util.List;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.WindowScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * Asks before something irreversible happens.
 *
 * <p>Deleting a profile, clearing every waypoint and resetting the whole HUD layout all happened on
 * a single click, next to buttons that do something harmless. None of them can be undone, and the
 * profile and waypoint stores are the only copy of work a player put real time into.
 *
 * <p>Cancel is the default: it is focused, it is what Escape does, and it is the left-hand button, so
 * the reflex of pressing Enter or clicking through does not confirm. The destructive button says what
 * it will destroy rather than "OK", because a dialog that only says "Are you sure?" trains people to
 * click yes without reading.
 */
public final class ConfirmScreen extends WindowScreen {
    private final List<String> detail;
    private final String confirmLabel;
    private final Runnable onConfirm;
    private UiButton cancel;

    /**
     * @param detail lines explaining exactly what will be lost; keep them concrete
     * @param confirmLabel the destructive button's text, which should name the action
     */
    public ConfirmScreen(Screen parent, String title, List<String> detail, String confirmLabel, Runnable onConfirm) {
        super(parent, title, 340, 74 + detail.size() * 12);
        this.detail = List.copyOf(detail);
        this.confirmLabel = confirmLabel;
        this.onConfirm = onConfirm;
    }

    @Override protected int emblem() { return ClientUiTheme.DANGER; }
    @Override protected boolean feedbackLine() { return false; }
    @Override protected int bannerHeight() { return detail.size() * 12 + 4; }

    @Override
    protected void drawBanner(GuiGraphicsExtractor g, Box banner) {
        for (int line = 0; line < detail.size(); line++) {
            g.text(font, ClientUiTheme.truncate(font, detail.get(line), banner.width()), banner.x(),
                    banner.y() + 2 + line * 12, ClientUiTheme.MUTED, false);
        }
    }

    @Override
    protected void build() {
        cancel = UiButton.plain("Cancel", this::onClose);
        action(cancel);
        action(UiButton.danger(confirmLabel, () -> {
            // Close first: the action may open a screen of its own, and reopening the parent
            // afterwards would put this dialog's parent on top of it.
            minecraft.gui.setScreen(parent);
            onConfirm.run();
        }));
    }

    /** Focused so Enter cancels rather than confirms. */
    @Override protected void laidOut() { setInitialFocus(cancel); }
}
