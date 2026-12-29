package me.mrhakan.agalarhack.module.movement;

import com.mojang.blaze3d.platform.InputConstants;
import me.mrhakan.agalarhack.input.KeyChord;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;
import me.mrhakan.agalarhack.ui.ClientScreen;
import me.mrhakan.agalarhack.ui.KeyCapture;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * Reads the movement keys from the keyboard itself while a container covers the screen.
 *
 * <p>Minecraft releases every key when a screen opens. A screen with a text field in focus is left
 * alone, since those keys are being typed. The one of the recipe book is inside of something that has the focus, so the
 * screen is asked as well.
 */
public final class InventoryMove extends Module {
    public InventoryMove() { super("InventoryMove", Category.MOVEMENT, "Keep walking while a chest or your inventory is open"); }

    @Override public void selfSettings() {
        addBooleanSetting("jump", true, "Allow jumping as well");
        addBooleanSetting("sneak", false, "Allow sneaking as well; Shift also moves whole stacks");
        addBooleanSetting("clientMenus", true, "Also in this client's own menus");
    }

    @Override public void onUpdate() {
        var screen = mc.gui.screen();
        boolean allowed = screen instanceof AbstractContainerScreen<?> || screen instanceof ClientScreen && getBooleanSetting("clientMenus", true);
        if (mc.player == null || !allowed || screen.getFocused() instanceof EditBox || screen.isInputCaptured() || KeyCapture.active()) return;
        hold(mc.options.keyUp, PlayerInputOverrides.Key.FORWARD);
        hold(mc.options.keyDown, PlayerInputOverrides.Key.BACKWARD);
        hold(mc.options.keyLeft, PlayerInputOverrides.Key.LEFT);
        hold(mc.options.keyRight, PlayerInputOverrides.Key.RIGHT);
        hold(mc.options.keySprint, PlayerInputOverrides.Key.SPRINT);
        if (getBooleanSetting("jump", true)) hold(mc.options.keyJump, PlayerInputOverrides.Key.JUMP);
        if (getBooleanSetting("sneak", false)) hold(mc.options.keyShift, PlayerInputOverrides.Key.SNEAK);
    }

    private static void hold(KeyMapping mapping, PlayerInputOverrides.Key key) {
        var bound = KeyMappingHelper.getBoundKeyOf(mapping);
        if (bound.getType() == InputConstants.Type.KEYBOARD && bound.getValue() >= KeyChord.FIRST_KEY && InputConstants.isKeyDown(bound.getValue())) {
            PlayerInputOverrides.hold(key);
        }
    }
}
