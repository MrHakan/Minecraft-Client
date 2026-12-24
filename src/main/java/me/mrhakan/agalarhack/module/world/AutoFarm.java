package me.mrhakan.agalarhack.module.world;

import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.Fieldwork;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.WorldActions;
import net.minecraft.core.BlockPos;

/** Works the crops within reach, one action at a time, while you walk along them. */
public final class AutoFarm extends Module {
    public AutoFarm() { super("AutoFarm", Category.WORLD, "Harvests what is ripe around you and plants it again; .farm walks the field too"); }

    private static final String OWNER = "autofarm";
    private int wait;

    @Override public void selfSettings() {
        addNumberSetting("range", 4, 1, 5, "How far to reach, in blocks");
        addNumberSetting("delay", 2, 0, 20, "Ticks between actions");
        addBooleanSetting("harvest", true, "Take crops and nether wart that are fully grown, and sugar cane down to its last block");
        addBooleanSetting("replant", true, "Plant seeds from your hotbar on bare farmland, and nether wart on soul sand");
    }

    @Override public void onEnable() { wait = 0; }
    @Override public void onDisable() { service(InventoryService.class).release(OWNER); }

    @Override public void onUpdate() {
        if (mc.player == null || mc.level == null || mc.gameMode == null || mc.gui.screen() != null || wait-- > 0) return;
        double range = Math.min(getNumberSetting("range", 4), mc.player.blockInteractionRange());
        for (BlockPos pos : WorldActions.nearest(mc.player.getEyePosition(), range)) {
            if (getBooleanSetting("harvest", true) && Fieldwork.ripe(mc.level, pos)) {
                Fieldwork.harvest(mc, pos);
                wait = (int) getNumberSetting("delay", 2);
                return;
            }
            if (getBooleanSetting("replant", true) && Fieldwork.bare(mc.level, pos) && Fieldwork.plant(mc, service(InventoryService.class), OWNER, pos)) {
                wait = (int) getNumberSetting("delay", 2);
                return;
            }
        }
        service(InventoryService.class).release(OWNER);
    }
}
