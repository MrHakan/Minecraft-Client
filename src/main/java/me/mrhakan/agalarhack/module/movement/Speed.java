package me.mrhakan.agalarhack.module.movement;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.nav.Boost;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public class Speed extends Module {

	public Speed() {
		super("Speed", Category.MOVEMENT, "Boosts ground movement with a configurable horizontal speed cap");
	}

	@Override
	public void selfSettings() {
		addNumberSetting("multiplier", 1.2, 1.0, 3.0, "Horizontal velocity multiplier applied while moving on ground");
		addNumberSetting("maxSpeed", 0.65, 0.1, 1.5, "Maximum horizontal velocity in blocks per tick");
		addBooleanSetting("inFluids", false, "Allow the boost while standing in water or lava");
		addBooleanSetting("whileSneaking", false, "Allow the boost while sneaking");
	}

	@Override
	public void onUpdate() {
		if (mc.player == null || !mc.player.onGround()) {
			return;
		}
		if (!getBooleanSetting("inFluids", false) && (mc.player.isInWater() || mc.player.isInLava())) {
			return;
		}
		if (!getBooleanSetting("whileSneaking", false) && mc.player.isShiftKeyDown()) {
			return;
		}

		Vec2 move = mc.player.input.getMoveVector();
		if (move.x == 0.0F && move.y == 0.0F) {
			return;
		}

		// The cap bounds the boost; it must never brake. Its range goes down to 0.1 blocks per tick -
		// below a vanilla sprint at roughly 0.28 - so a low setting used to leave the player slower
		// with the module on than with it off, which is a strange thing for something called Speed to do.
		Vec3 velocity = mc.player.getDeltaMovement();
		double times = boost().at(Math.hypot(velocity.x, velocity.z));
		mc.player.setDeltaMovement(velocity.x * times, velocity.y, velocity.z * times);
	}

	/** What it does to the speed of somebody it applies to. The navigator thinks ahead with it. */
	public Boost boost() {
		return new Boost(getNumberSetting("multiplier", 1.2), getNumberSetting("maxSpeed", 0.65), getBooleanSetting("whileSneaking", false));
	}
}
