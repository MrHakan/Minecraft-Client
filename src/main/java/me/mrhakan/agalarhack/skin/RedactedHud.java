package me.mrhakan.agalarhack.skin;

import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.RedactedStyle;
import me.mrhakan.agalarhack.ui.RedactedStyle.Sign;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Numbers on strips of tape in place of hearts and drumsticks, and a card of its own for every slot. */
final class RedactedHud extends HudDrawing {
    static final RedactedHud INSTANCE = new RedactedHud();
    /** From the bottom of the screen: the slots, the bar over them, and the strips over that. */
    private static final int SLOTS = 22, STRIPS = 45, STRIP = 14, HALF = 91;
    private static final int GAP = 2;

    private static int shownHealth = -1;
    private static long hurtAt = Long.MIN_VALUE;

    private RedactedHud() { }

    @Override public int chatUp(int width) { return mortal() ? STRIPS - 38 : 0; }

    // -------------------------------------------------------------------------------------- strips

    /** A strip with a sign on its left end. @return how wide it is */
    private static int strip(GuiGraphicsExtractor g, int x, int top, Sign sign, String text, int colour, boolean flash, double degrees) {
        var font = Minecraft.getInstance().font;
        int width = widthOf(text);
        g.pose().pushMatrix();
        g.pose().rotateAbout((float) Math.toRadians(degrees), x + width / 2f, top + STRIP / 2f);
        RedactedStyle.tape(g, x + 5, top, width - 5, STRIP, flash ? HudFigures.PALE : RedactedStyle.INK);
        RedactedStyle.sign(g, sign, x - 1, top - 1, STRIP + 2, colour);
        g.text(font, text, x + STRIP + 3, top + 3, flash ? HudFigures.RED : colour, false);
        g.pose().popMatrix();
        return width;
    }

    private static int widthOf(String text) { return STRIP + 3 + Minecraft.getInstance().font.width(text) + 6; }

    private static String healthOf(Player player) {
        return HudFigures.of(Mth.ceil(player.getHealth()), Mth.ceil(player.getMaxHealth()), Mth.ceil(player.getAbsorptionAmount()));
    }

    @Override public void health(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int left = Mth.ceil(player.getHealth()), most = Mth.ceil(player.getMaxHealth());
        long time = now();
        if (left < shownHealth) hurtAt = time;
        shownHealth = left;
        boolean flash = hurtAt != Long.MIN_VALUE && time - hurtAt < 260;
        // Close to death the strip will not lie still, as the hearts of the game do not.
        boolean shaking = HudFigures.low(left, most) && GameDress.moves();
        strip(g, middle(g) - HALF, g.guiHeight() - STRIPS + (shaking ? (int) (time / 90 % 2) : 0), Sign.CROSS, healthOf(player), HudFigures.health(left, most, condition(player)), flash,
                -1.6 + (shaking ? (time / 70 % 3 - 1) * 1.4 : 0));
    }

    /** The armour begins where the health ends. */
    private static int armorAt(GuiGraphicsExtractor g, Player player) { return middle(g) - HALF + widthOf(healthOf(player)) + GAP; }

    @Override public void armor(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null || player.getArmorValue() <= 0) return;
        strip(g, armorAt(g, player), g.guiHeight() - STRIPS, Sign.VEST, Integer.toString(player.getArmorValue()), HudFigures.PALE, false, 1.4);
    }

    @Override public void food(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int now = player.getFoodData().getFoodLevel();
        String text = HudFigures.of(now, 20, 0);
        strip(g, middle(g) + HALF - widthOf(text), g.guiHeight() - STRIPS, Sign.FOOD, text, HudFigures.food(now, player.hasEffect(MobEffects.HUNGER)), false, 1.5);
    }

    @Override public void air(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int most = player.getMaxAirSupply(), ticks = Math.clamp(player.getAirSupply(), 0, most);
        if (ticks >= most && !player.isEyeInFluid(FluidTags.WATER)) return;
        int bubbles = HudFigures.air(ticks, most);
        String text = HudFigures.of(bubbles, 10, 0);
        // Over the hunger, where the bubbles of the game are too.
        strip(g, middle(g) + HALF - widthOf(text), g.guiHeight() - STRIPS - STRIP - GAP, Sign.BUBBLE, text, bubbles <= 3 ? HudFigures.RED : HudFigures.CYAN, false, -1.2);
    }

    @Override public void mount(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null || !(player.getVehicle() instanceof LivingEntity mount) || !mount.showVehicleHealth()) return;
        String text = HudFigures.of(Mth.ceil(mount.getHealth()), Mth.ceil(mount.getMaxHealth()), 0);
        // The game puts it where the hunger was, which it leaves out for as long.
        strip(g, middle(g) + HALF - widthOf(text), g.guiHeight() - STRIPS, Sign.HOOF, text, HudFigures.ORANGE, false, -1.5);
    }

    /** The level, black on the yellow tape that marks what is new. */
    @Override public void level(GuiGraphicsExtractor g) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        var font = Minecraft.getInstance().font;
        String text = Integer.toString(player.experienceLevel);
        int width = font.width(text) + 12, x = middle(g) - width / 2, top = g.guiHeight() - STRIPS + 1;
        // Health and armour together can reach beyond the middle.
        if (player() != null && player().getArmorValue() > 0) x = Math.max(x, armorAt(g, player()) + widthOf(Integer.toString(player().getArmorValue())) + GAP);
        g.pose().pushMatrix();
        g.pose().rotateAbout((float) Math.toRadians(-2), x + width / 2f, top + 6);
        RedactedStyle.tape(g, x, top, width, 12, HudFigures.YELLOW);
        g.text(font, text, x + 6, top + 2, RedactedStyle.INK, false);
        g.pose().popMatrix();
    }

    @Override public void heldItem(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        int alpha = nameAlpha();
        Component name = heldName();
        if (alpha <= 8 || name == null) return;
        int width = client.font.width(name), x = middle(g) - width / 2;
        int top = g.guiHeight() - (client.gameMode != null && client.gameMode.canHurtPlayer() ? STRIPS + STRIP + 2 : STRIPS);
        RedactedStyle.tape(g, x - 7, top, width + 14, STRIP - 1, ClientUiTheme.withAlpha(RedactedStyle.INK, alpha));
        g.text(client.font, name, x, top + 3, ClientUiTheme.withAlpha(0xFFFFFF, alpha), false);
    }

    // --------------------------------------------------------------------------------------- slots

    @Override public void hotbar(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        Minecraft client = Minecraft.getInstance();
        int left = middle(g) - HALF, top = g.guiHeight() - SLOTS, chosen = player.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) if (i != chosen) slot(g, player, player.getInventory().getItem(i), left + 1 + i * 20, top, i, false);
        ItemStack offhand = player.getOffhandItem();
        boolean toTheLeft = player.getMainArm().getOpposite() == HumanoidArm.LEFT;
        if (!offhand.isEmpty()) slot(g, player, offhand, toTheLeft ? left - 27 : left + HALF * 2 + 7, top, 9, false);
        // Last, because it lies on top of the two beside it.
        slot(g, player, player.getInventory().getItem(chosen), left + 1 + chosen * 20, top, chosen, true);
        if (client.options.attackIndicator().get() != AttackIndicatorStatus.HOTBAR || client.player == null) return;
        float ready = client.player.getAttackStrengthScale(0);
        if (ready >= 1) return;
        int x = toTheLeft ? left + HALF * 2 + 6 : left - 12;
        RedactedStyle.tape(g, x, top + 1, 6, 19, RedactedStyle.INK);
        int filled = Math.round(15 * ready);
        g.fill(x + 2, top + 18 - filled, x + 4, top + 18, HudFigures.PALE);
    }

    /** One slot, twenty across, on a card of its own. The chosen one is white, larger and lies higher. */
    private static void slot(GuiGraphicsExtractor g, Player player, ItemStack stack, int x, int top, int number, boolean chosen) {
        int lift = chosen ? 3 : 0;
        g.pose().pushMatrix();
        g.pose().rotateAbout((float) Math.toRadians(chosen ? -3 : new double[] { 2, -1.5, 1, -2.5, 2, -1, 2.5, -2, 1.5, -2 }[number]), x + 10, top + 10 - lift);
        if (chosen) {
            RedactedStyle.card(g, x - 4, top - 4 - lift, 28, 28, HudFigures.RED);
            RedactedStyle.card(g, x - 3, top - 3 - lift, 26, 26, HudFigures.PALE);
        } else {
            RedactedStyle.card(g, x, top, 20, 20, ClientUiTheme.withAlpha(RedactedStyle.INK, stack.isEmpty() ? 0xB4 : 0xF0));
        }
        g.pose().popMatrix();
        item(g, player, stack, x + 2, top + 2 - lift, number + 1);
    }
}
