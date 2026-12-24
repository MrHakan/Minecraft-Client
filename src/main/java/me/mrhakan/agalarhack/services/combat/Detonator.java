package me.mrhakan.agalarhack.services.combat;

import java.util.List;
import java.util.Set;
import me.mrhakan.agalarhack.managers.FriendManager;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.combat.BlastMath.Trade;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Decides which explosion is worth it: what it has to do to the target, and what it may do to everybody else. */
public final class Detonator {
    private final Module module;
    private final float power;

    public Detonator(Module module, float power) { this.module = module; this.power = power; }

    public void settings() {
        var s = module.settings;
        s.addNumberSetting("minDamage", 6, 0, 36, "The least an explosion has to do to the target");
        s.addNumberSetting("maxSelfDamage", 8, 0, 36, "The most an explosion may do to you");
        s.addNumberSetting("spareHealth", 3, 0, 20, "Never go below this much health of your own");
        s.addNumberSetting("finishBelow", 8, 0, 36, "Settle for any damage once the target has this much health left");
        s.addNumberSetting("friendDamage", 4, 0, 36, "The most an explosion may do to a friend");
        s.addNumberSetting("predict", 1, 0, 6, "Ticks to look ahead of a moving target");
    }

    /**
     * How good an explosion here would be, or minus infinity when it is not worth it.
     *
     * @param gone blocks that will be out of the way by then
     */
    public double score(List<LivingEntity> targets, Vec3 center, Set<BlockPos> gone) {
        Minecraft mc = Minecraft.getInstance();
        double least = module.getNumberSetting("minDamage", 6), mostToSelf = module.getNumberSetting("maxSelfDamage", 8);
        double best = Double.NEGATIVE_INFINITY;
        float self = -1;
        for (LivingEntity target : targets) {
            Vec3 lead = Fighter.lead(target, module.getNumberSetting("predict", 1));
            float health = Blasts.health(target);
            double needed = health <= module.getNumberSetting("finishBelow", 8) ? Math.min(least, 1.5) : Math.min(least, health);
            if (Blasts.atMost(target, lead, center, power) < needed) continue;
            if (self < 0) {
                self = mc.player.getAbilities().invulnerable ? 0 : Blasts.damage(mc.player, Vec3.ZERO, center, power, gone);
                if (self > mostToSelf || hurtsFriend(mc, center, gone)) return Double.NEGATIVE_INFINITY;
            }
            Trade trade = new Trade(Blasts.damage(target, lead, center, power, gone), self);
            if (trade.worth(needed, mostToSelf, Blasts.health(mc.player), module.getNumberSetting("spareHealth", 3))) best = Math.max(best, trade.score(health));
        }
        return best;
    }

    private boolean hurtsFriend(Minecraft mc, Vec3 center, Set<BlockPos> gone) {
        FriendManager friends = ClientServices.require(FriendManager.class);
        for (Player other : mc.level.players()) {
            if (other != mc.player && friends.isFriend(other.getName().getString())
                    && Blasts.damage(other, Vec3.ZERO, center, power, gone) > module.getNumberSetting("friendDamage", 4)) return true;
        }
        return false;
    }
}
