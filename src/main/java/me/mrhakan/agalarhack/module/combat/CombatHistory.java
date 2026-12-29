package me.mrhakan.agalarhack.module.combat;

import java.util.ArrayList;
import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.module.render.EffectTimers;
import me.mrhakan.agalarhack.services.CombatLog;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.hud.HudInfoProvider;
import me.mrhakan.agalarhack.ui.hud.HudLine;
import net.minecraft.world.entity.LivingEntity;

/**
 * Client-only record of recent combat targets.
 *
 * <p>It reports what this client did and saw, never anything the server keeps to itself. In
 * particular it does not report damage dealt: the client is not told that, and deriving it from
 * health differences would be wrong the moment a server heals, absorbs or cancels a hit.
 */
public class CombatHistory extends Module implements HudInfoProvider {
    private final CombatLog log = new CombatLog(CombatLog.MAX_ENTRIES);
    private final List<HudLine> lines = new ArrayList<>();
    private LivingEntity lastTarget;

    public CombatHistory() {
        super("CombatHistory", Category.COMBAT, "Lists who you recently fought, from what this client observed");
    }

    @Override
    public void selfSettings() {
        addNumberSetting("entries", 8, 1, CombatLog.MAX_ENTRIES, "How many of them to show, the latest first");
        addNumberSetting("forgetAfter", 120, 10, 900, "Seconds before an idle target is forgotten");
        addBooleanSetting("showTimeSince", true, "Show seconds since the last combat in the module list");
    }

    public CombatLog log() { return log; }

    @Override
    public void onEnable() {
        log.clear();
        lines.clear();
        lastTarget = null;
    }

    @Override
    public void onDisable() {
        log.clear();
        lines.clear();
        lastTarget = null;
        setDisplayName(null);
    }

    @Override public void onDisconnect() { onDisable(); }

    @Override
    public void onUpdate() {
        if (mc.player == null) return;
        long now = System.currentTimeMillis();
        log.expire(now, (long) (getNumberSetting("forgetAfter", 120) * 1000));

        LivingEntity target = AgalarHackClient.TARGET_TRACKER.get(2.0);
        if (target != null && target.isAlive()) {
            // A change of target counts as a fresh engagement; the same target refreshes its entry.
            log.record(target.getName().getString(), now, target.getHealth(), target != lastTarget);
            lastTarget = target;
        } else {
            lastTarget = null;
        }
        updateDisplay(now);
        lines.clear();
        log.recent().stream().limit((long) getNumberSetting("entries", 8)).forEach(fight -> lines.add(new HudLine(
                fight.name() + " " + Math.round(fight.lastKnownHealth()) + " HP, " + EffectTimers.format((int) ((now - fight.lastSeen()) / 1000)) + " ago", ClientUiTheme.TEXT)));
    }

    @Override public List<HudLine> getHudLines() { return lines; }

    /** Without a fight there is nothing to be seen of it, and the seconds since the last are shown in the list of modules. */
    @Override public boolean showsItself() { return false; }

    private void updateDisplay(long now) {
        if (!getBooleanSetting("showTimeSince", true) || log.size() == 0) {
            setDisplayName(null);
            return;
        }
        double seconds = log.secondsSinceCombat(now);
        if (seconds < 0) { setDisplayName(null); return; }
        setDisplayName(String.format(java.util.Locale.ROOT, "CombatHistory [%.0fs ago]", seconds));
    }
}
