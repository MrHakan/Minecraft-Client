package me.mrhakan.agalarhack.services.combat;

import java.util.List;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.RotationService;
import me.mrhakan.agalarhack.services.TargetSelection;
import me.mrhakan.agalarhack.services.TargetService;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What every module that fights with explosions or blocks asks for: whom it is about, and where to look. */
public final class Fighter {
    private final Module module;
    private final String owner;
    private final int priority;

    public Fighter(Module module, String owner, int priority) { this.module = module; this.owner = owner; this.priority = priority; }

    public void settings(double range, boolean mobs) {
        module.settings.addNumberSetting("targetRange", range, 1, 16, "How near somebody has to be to count");
        module.settings.addBooleanSetting("players", true, "Go for players, after the global target policy");
        module.settings.addBooleanSetting("mobs", mobs, "Go for mobs, after the global target policy");
        module.settings.addBooleanSetting("ignoreFriends", true, "Never go for players in the local friend list");
        module.settings.addBooleanSetting("ignoreInvisible", false, "Skip invisible targets");
        TargetService.registerFilters(module);
    }

    public void rotationSetting() {
        module.settings.addChoiceSetting("rotation", "NONE", "Turn to what is being clicked, for servers that check", "NONE", "CLIENT", "SMOOTH");
    }

    /** The nearest targets, through walls as well: an explosion does not need to be seen. */
    public List<LivingEntity> targets(int most) {
        double range = module.getNumberSetting("targetRange", 8);
        return ClientServices.require(TargetService.class).select(module, range, range, 360, "closest", most);
    }

    /** Turns towards a point when asked to by the settings. True once it is looked at, or need not be. */
    public boolean facing(Vec3 point) {
        return facing(point, RotationService.Mode.valueOf(module.getStringSetting("rotation", "NONE")));
    }

    public boolean facing(Vec3 point, RotationService.Mode mode) {
        if (mode == RotationService.Mode.NONE) return true;
        Minecraft mc = Minecraft.getInstance();
        Vec3 way = point.subtract(mc.player.getEyePosition());
        return turned((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90), (float) -Math.toDegrees(Math.atan2(way.y, Math.hypot(way.x, way.z))), mode);
    }

    public boolean turned(float yaw, float pitch, RotationService.Mode mode) {
        Minecraft mc = Minecraft.getInstance();
        ClientServices.require(RotationService.class).request(new RotationService.Request(owner, priority, mode, yaw, Math.clamp(pitch, -90, 90), 540, 180, 90, false));
        return Math.abs(TargetSelection.wrapDegrees(yaw - mc.player.getYRot())) < 2 && Math.abs(pitch - mc.player.getXRot()) < 2;
    }

    public void release() { ClientServices.require(RotationService.class).release(owner); }

    /** Where somebody will have got to after this many ticks at their present speed. */
    public static Vec3 lead(LivingEntity entity, double ticks) {
        return ticks <= 0 ? Vec3.ZERO : new Vec3(entity.getX() - entity.xo, 0, entity.getZ() - entity.zo).scale(ticks);
    }
}
