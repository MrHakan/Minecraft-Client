package me.mrhakan.agalarhack.skin;

import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.EldenStyle;
import me.mrhakan.agalarhack.ui.EldenStyle.Piece;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Bars beside an emblem in the upper corner, dark slots in thin frames, a compass along the top, and the
 * level where that game counts runes.
 */
final class EldenHud extends HudDrawing {
    static final EldenHud INSTANCE = new EldenHud();
    private static final int LEFT = 8, EMBLEM = 30, BAR = 8, STEP = 9, HALF = 91, SLOTS = 22;
    private static final int BLOOD = 0xFFB4322C, STAMINA = 0xFF4E9150, STEEL = 0xFF4A76B0, BREATH = 0xFF9CC8D2, HIDE = 0xFFB0733A, SICK = 0xFF98A034, ASHES = 0xFF6A665C;
    /** How long what was lost stays to be seen, and how fast it goes then, in health a second. */
    private static final int LINGER = 550;
    private static final double DRAIN = 14;

    private double trail;
    private int shownHealth = -1;
    private long hurtAt, drawnAt;

    private EldenHud() { }

    // ---------------------------------------------------------------------------------------- bars

    private static int top(GuiGraphicsExtractor g) { return underName(g, 7); }

    /** One bar and its reading. Longer for whoever has more, up to a point. */
    private static void bar(GuiGraphicsExtractor g, int row, double now, double behind, double most, int length, int colour, String text) {
        int x = LEFT + EMBLEM + 2, y = top(g) + 2 + row * STEP;
        EldenStyle.bar(g, x, y, length, BAR, most <= 0 ? 0 : now / most, most <= 0 ? 0 : behind / most, colour);
        var font = Minecraft.getInstance().font;
        g.pose().pushMatrix();
        g.pose().translate(x + length + 4, y + 1.2f).scale(0.72f, 0.72f);
        g.text(font, text, 0, 0, 0xFFD9CFAF, true);
        g.pose().popMatrix();
        occupy(x, y, length + 5 + Mth.ceil(font.width(text) * 0.72f), BAR);
    }

    static int length(double most) { return (int) Math.clamp(60 + most * 2, 70, 170); }

    @Override
    public void health(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int left = Mth.ceil(player.getHealth()), most = Mth.ceil(player.getMaxHealth()), extra = Mth.ceil(player.getAbsorptionAmount());
        long time = now();
        if (left < shownHealth) hurtAt = time;
        if (trail < left || shownHealth < 0) trail = left;
        else if (time - hurtAt > LINGER) trail = Math.max(left, trail - DRAIN * Math.min(200, time - drawnAt) / 1000.0);
        shownHealth = left;
        drawnAt = time;
        int colour = switch (condition(player)) { case WITHERED -> ASHES; case POISONED -> SICK; case FROZEN -> BREATH; case WELL -> BLOOD; };
        EldenStyle.draw(g, Piece.DISC, LEFT, top(g), EMBLEM, EMBLEM, ClientUiTheme.withAlpha(EldenStyle.NIGHT, 0xB8));
        EldenStyle.draw(g, Piece.EMBLEM, LEFT, top(g), EMBLEM, EMBLEM, EldenStyle.GOLD);
        occupy(LEFT, top(g), EMBLEM, EMBLEM);
        bar(g, 0, left, trail, most, length(most), colour, HudFigures.of(left, most, extra));
        // What takes the blow first lies over the end of the bar like a sheen of gold.
        if (extra > 0) EldenStyle.draw(g, Piece.HAIRLINE, LEFT + EMBLEM + 2, top(g) + 1, Math.min(length(most), extra * 6), 2, EldenStyle.PALE);
    }

    @Override
    public void food(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int now = player.getFoodData().getFoodLevel();
        bar(g, 1, now, now, 20, 92, player.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER) ? SICK : STAMINA, HudFigures.of(now, 20, 0));
    }

    @Override
    public void armor(GuiGraphicsExtractor g) {
        Player player = player();
        int points = player == null ? 0 : player.getArmorValue();
        if (points > 0) bar(g, 2, points, points, 20, 78, STEEL, Integer.toString(points));
    }

    /** Under the bars that are there. */
    private static int free(Player player) { return player.getArmorValue() > 0 ? 3 : 2; }

    @Override
    public void air(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int most = player.getMaxAirSupply(), ticks = Math.clamp(player.getAirSupply(), 0, most);
        if (ticks >= most && !player.isEyeInFluid(FluidTags.WATER)) return;
        bar(g, free(player) + (rides(player) ? 1 : 0), ticks, ticks, most, 78, BREATH, HudFigures.of(HudFigures.air(ticks, most), 10, 0));
    }

    private static boolean rides(Player player) { return player.getVehicle() instanceof LivingEntity mount && mount.showVehicleHealth(); }

    @Override
    public void mount(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null || !rides(player)) return;
        LivingEntity mount = (LivingEntity) player.getVehicle();
        int left = Mth.ceil(mount.getHealth()), most = Mth.ceil(mount.getMaxHealth());
        // The game does not say how hungry a rider is, so the row for that is free.
        bar(g, 1, left, left, most, length(most), HIDE, HudFigures.of(left, most, 0));
    }

    // --------------------------------------------------------------------------------------- lower

    @Override
    public void level(GuiGraphicsExtractor g) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        var font = Minecraft.getInstance().font;
        String text = Integer.toString(player.experienceLevel);
        int width = Math.max(56, font.width(text) + 26), x = g.guiWidth() - width - 8, y = g.guiHeight() - 24;
        EldenStyle.framed(g, x, y, width, 16, ClientUiTheme.withAlpha(EldenStyle.NIGHT, 0xB0), EldenStyle.thin(EldenStyle.STONE, 0.9));
        EldenStyle.draw(g, Piece.DIAMOND_HOLLOW, x + 5, y + 4, 8, 8, EldenStyle.GOLD);
        EldenStyle.draw(g, Piece.DIAMOND, x + 7, y + 6, 4, 4, EldenStyle.PALE);
        g.text(font, text, x + width - 6 - font.width(text), y + 4, EldenStyle.CREAM, false);
        occupy(x, y, width, 16);
    }

    @Override
    public void heldItem(GuiGraphicsExtractor g) {
        Component name = heldName();
        int alpha = nameAlpha();
        if (alpha <= 8 || name == null) return;
        var font = Minecraft.getInstance().font;
        int width = font.width(name), x = middle(g) - width / 2, y = g.guiHeight() - 46;
        EldenStyle.draw(g, Piece.BAND, x - 40, y - 3, width + 80, 14, ClientUiTheme.withAlpha(EldenStyle.NIGHT, alpha * 150 / 255));
        g.text(font, name, x, y, ClientUiTheme.withAlpha(EldenStyle.CREAM, alpha), true);
    }

    @Override
    public void hotbar(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        Minecraft client = Minecraft.getInstance();
        int left = middle(g) - HALF, top = g.guiHeight() - SLOTS, chosen = player.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) if (i != chosen) slot(g, player, player.getInventory().getItem(i), left + 1 + i * 20, top, i, false);
        ItemStack offhand = player.getOffhandItem();
        boolean toTheLeft = player.getMainArm().getOpposite() == HumanoidArm.LEFT;
        if (!offhand.isEmpty()) slot(g, player, offhand, toTheLeft ? left - 27 : left + HALF * 2 + 7, top, 9, false);
        slot(g, player, player.getInventory().getItem(chosen), left + 1 + chosen * 20, top, chosen, true);
        if (client.options.attackIndicator().get() != AttackIndicatorStatus.HOTBAR || client.player == null) return;
        float ready = client.player.getAttackStrengthScale(0);
        if (ready < 1) EldenStyle.bar(g, left + 1 + chosen * 20, top - 9, 20, 6, ready, ready, EldenStyle.GOLD);
    }

    private static void slot(GuiGraphicsExtractor g, Player player, ItemStack stack, int x, int top, int number, boolean chosen) {
        int more = chosen ? 2 : 0;
        if (chosen) EldenStyle.draw(g, Piece.HALO, x - 8, top - 10, 36, 36, ClientUiTheme.withAlpha(EldenStyle.GOLD, 0xA8));
        EldenStyle.draw(g, Piece.SLOT, x - more, top - more - more / 2, 20 + more * 2, 20 + more * 2, ClientUiTheme.withAlpha(EldenStyle.NIGHT, stack.isEmpty() && !chosen ? 0xB0 : 0xDC));
        if (chosen) EldenStyle.draw(g, Piece.HALO, x - 1, top - 2, 22, 22, ClientUiTheme.withAlpha(EldenStyle.GOLD, 0x60));
        EldenStyle.draw(g, Piece.SLOT_EDGE, x - more, top - more - more / 2, 20 + more * 2, 20 + more * 2, chosen ? EldenStyle.PALE : EldenStyle.STONE);
        item(g, player, stack, x + 2, top + 2 - more / 2, number + 1);
    }

    // -------------------------------------------------------------------------------------- compass

    private static final int WIDE = 170;
    private static final String[] WINDS = { "S", "W", "N", "E" };

    /** The half of the horizon that is ahead, on a line that fades out to both sides. */
    @Override
    public void more(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        if (client.getCameraEntity() == null) return;
        var font = client.font;
        float yaw = client.getCameraEntity().getViewYRot(g.deltaTracker().getGameTimeDeltaPartialTick(true));
        int middle = middle(g), y = 14;
        // In a narrow window the client's name reaches further than to where it would begin.
        Box name = name(g.guiWidth(), g.guiHeight());
        int wide = name == null ? WIDE : Math.min(WIDE, 2 * (middle - name.right() - 4));
        if (wide < 40) return;
        occupy(middle - wide / 2, 2, wide, 15);
        EldenStyle.draw(g, Piece.HAIRLINE, middle - wide / 2, y - 1, wide, 2, 0xFFD9CFAF);
        EldenStyle.draw(g, Piece.DIAMOND, middle - 2, y - 2, 5, 5, EldenStyle.CREAM);
        for (int tick = 0; tick < 24; tick++) {
            double away = Mth.wrapDegrees(tick * 15 - yaw), share = away / 90;
            if (Math.abs(share) >= 1) continue;
            int x = middle + (int) Math.round(share * wide / 2), alpha = (int) (230 * Math.min(1, (1 - Math.abs(share)) * 2.2));
            boolean wind = tick % 6 == 0;
            g.fill(x, y - (wind ? 3 : 2), x + 1, y + (wind ? 3 : 1), ClientUiTheme.withAlpha(0xD9CFAF, alpha * (wind ? 10 : 5) / 10));
            if (wind && alpha > 16) g.text(font, WINDS[tick / 6], x - font.width(WINDS[tick / 6]) / 2, y - 12, ClientUiTheme.withAlpha(0xE6DFC8, alpha), true);
        }
    }
}
