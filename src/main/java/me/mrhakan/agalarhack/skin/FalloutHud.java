package me.mrhakan.agalarhack.skin;

import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.FalloutStyle;
import me.mrhakan.agalarhack.ui.FalloutStyle.Piece;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Two readings of cells in the lower corners: health with the line of a heart and a compass under it, and food
 * with armour and level. Between them a rail of nine slots. In a window too narrow for that the two stand over
 * the rail, where the game has its hearts.
 */
final class FalloutHud extends HudDrawing {
    static final FalloutHud INSTANCE = new FalloutHud();
    private static final int EDGE = 9, HALF = 91, OFFHAND = 29, CELLS = 20, WIDE = CELLS * FalloutStyle.CELL, HIGH = 8, SLOTS = 22, GROUND = 0xC0;
    private static final int SICK = 0xFFCED646, ASHES = 0xFF7E947A, FROST = 0xFFA0ECE0, HIDE = 0xFFC8D88E;
    /** How long what was lost stays to be seen, and how fast it goes then, in health a second. */
    private static final int LINGER = 550;
    private static final double DRAIN = 14;
    /** In the languages of the skin, whose other words are the game's. */
    private static final Component HP = word("health"), FOOD = word("food"), ARMOR = word("armor"), LEVEL = word("level"), AIR = word("air"), RIDE = word("mount");

    private final Reading health = new Reading(), food = new Reading(), armor = new Reading(), level = new Reading(), mount = new Reading();
    private double trail;
    private int shownHealth = -1;
    private long hurtAt, drawnAt;

    private FalloutHud() { }

    private static Component word(String name) { return Component.translatable("agalarhack.fallout." + name); }

    /** A number that is written anew only when it is another one. */
    private static final class Reading {
        private int now = -1, most = -1, extra = -1;
        private String text = "";

        String of(int now, int most, int extra) {
            if (now == this.now && most == this.most && extra == this.extra) return text;
            this.now = now;
            this.most = most;
            this.extra = extra;
            return text = most > 0 ? HudFigures.of(now, most, extra) : Integer.toString(now);
        }
    }

    // --------------------------------------------------------------------------------------- places

    private static boolean roomy(GuiGraphicsExtractor g) { return roomy(g.guiWidth()); }
    private static boolean roomy(int width) { return width / 2 - HALF - OFFHAND - EDGE >= WIDE; }
    private static int left(GuiGraphicsExtractor g) { return roomy(g) ? EDGE : middle(g) - HALF; }
    private static int right(GuiGraphicsExtractor g) { return roomy(g) ? g.guiWidth() - EDGE : middle(g) + HALF; }
    /** Over the hotbar the readings are where the chat of the game ends, and beside it they come close. */
    @Override public int chatUp(int width) { return !mortal() ? 0 : roomy(width) ? 4 : 24; }

    /** Where the words over the cells are. */
    private static int top(GuiGraphicsExtractor g) { return g.guiHeight() - (roomy(g) ? 38 : 50); }

    private static Font font() { return Minecraft.getInstance().font; }
    private static boolean rides(Player player) { return player.getVehicle() instanceof LivingEntity mount && mount.showVehicleHealth(); }
    private static int cells(double now, double most) { return most <= 0 ? 0 : Math.clamp((int) Math.ceil(now / most * CELLS), 0, CELLS); }

    /** Between 0 and 1 and back, about twice a second, or always 1 for whoever wants nothing to move. */
    private static double beacon() { return GameDress.moves() ? 0.5 + 0.5 * Math.cos(now() % 520 / 520.0 * 2 * Math.PI) : 1; }

    // ----------------------------------------------------------------------------------------- left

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
        int colour = switch (condition(player)) { case WITHERED -> ASHES; case POISONED -> SICK; case FROZEN -> FROST; case WELL -> FalloutStyle.PHOSPHOR; };
        boolean low = HudFigures.low(left, most);
        int x = left(g), y = top(g), ink = low ? FalloutStyle.AMBER : FalloutStyle.PALE;
        Font font = font();
        if (low) FalloutStyle.draw(g, Piece.HALO, x - 3, y + 8, WIDE + 5, HIGH + 4, FalloutStyle.thin(FalloutStyle.AMBER, 0.25 + 0.75 * beacon()));
        String text = health.of(left, most, extra);
        int label = font.width(HP), number = x + WIDE - 1 - font.width(text);
        g.text(font, HP, x, y, ink, true);
        g.text(font, text, number, y, ink, true);
        pulse(g, x + label + 4, y, number - x - label - 8, left, most, low ? FalloutStyle.AMBER : FalloutStyle.DIM);
        FalloutStyle.cells(g, x, y + 10, CELLS, cells(left, most), cells(trail, most), HIGH, colour, false);
        // What takes the blow first lies over the cells like a second row.
        if (extra > 0) FalloutStyle.draw(g, Piece.CELLS, x, y + 10, cells(extra, most) * FalloutStyle.CELL, 3, FalloutStyle.PALE);
    }

    /** The beam runs from left to right and wipes what it wrote the last time just ahead of itself. */
    private static void pulse(GuiGraphicsExtractor g, int x, int y, int width, int now, int most, int colour) {
        if (width < 12) return;
        double seconds = GameDress.moves() ? now() % 3_600_000 / 1000.0 : 0, speed = 30, rate = Pulse.rate(now, most);
        int head = (int) (seconds * speed) % width, before = Integer.MIN_VALUE;
        for (int i = 0; i < width; i++) {
            int age = Math.floorMod(head - i, width), at = y + 5 - Math.round(Pulse.at((seconds - age / speed) * rate) * 5);
            if (age > width - 4) { before = Integer.MIN_VALUE; continue; }
            int from = before == Integer.MIN_VALUE ? at : before;
            g.fill(x + i, Math.min(at, from), x + i + 1, Math.max(at, from) + 1, age < 2 ? FalloutStyle.PALE : FalloutStyle.thin(colour, 1 - 0.6 * age / width));
            before = at;
        }
    }

    // ---------------------------------------------------------------------------------------- right

    /** One reading on the right, which fills up towards the middle of the screen. */
    private static void reading(GuiGraphicsExtractor g, Component word, String text, int lit, int colour, int ink) {
        int right = right(g), x = right - WIDE, y = top(g);
        Font font = font();
        g.text(font, word, right - 1 - font.width(word), y, ink, true);
        g.text(font, text, x, y, ink, true);
        FalloutStyle.cells(g, x, y + 10, CELLS, lit, lit, HIGH, colour, true);
    }

    @Override
    public void food(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int now = player.getFoodData().getFoodLevel();
        boolean low = now <= 6;
        if (low) FalloutStyle.draw(g, Piece.HALO, right(g) - WIDE - 3, top(g) + 8, WIDE + 5, HIGH + 4, FalloutStyle.thin(FalloutStyle.AMBER, 0.25 + 0.75 * beacon()));
        reading(g, FOOD, food.of(now, 20, 0), cells(now, 20), player.hasEffect(MobEffects.HUNGER) ? SICK : FalloutStyle.PHOSPHOR, low ? FalloutStyle.AMBER : FalloutStyle.PALE);
    }

    @Override
    public void mount(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null || !rides(player)) return;
        LivingEntity ridden = (LivingEntity) player.getVehicle();
        int left = Mth.ceil(ridden.getHealth()), most = Mth.ceil(ridden.getMaxHealth());
        if (!mortal()) {
            FalloutStyle.shade(g, right(g) - WIDE, top(g), WIDE, 18, GROUND);
            occupy(right(g) - WIDE, top(g), WIDE, 18);
        }
        // The game does not say how hungry a rider is, so the place for that is free.
        reading(g, RIDE, mount.of(left, most, 0), cells(left, most), HIDE, HudFigures.low(left, most) ? FalloutStyle.AMBER : FalloutStyle.PALE);
    }

    /** The game begins with this one, also for whoever wears nothing, so the glass under all the readings is put down here. */
    @Override
    public void armor(GuiGraphicsExtractor g) {
        FalloutStyle.shade(g, left(g), top(g), WIDE, roomy(g) ? 33 : 18, GROUND);
        FalloutStyle.shade(g, right(g) - WIDE, top(g), WIDE, roomy(g) ? 30 : 18, GROUND);
        // With some air over what says how one is.
        for (int x : new int[] { left(g), right(g) - WIDE }) occupy(x, top(g) - 15, WIDE, 48);
        Player player = player();
        int points = player == null ? 0 : player.getArmorValue();
        if (points <= 0) return;
        if (roomy(g)) pair(g, ARMOR, armor.of(points, 0, 0), right(g) - WIDE, top(g) + 21, false);
        else { FalloutStyle.shade(g, left(g), top(g) - 10, 40, 8, GROUND); pair(g, ARMOR, armor.of(points, 0, 0), left(g), top(g) - 10, false); }
    }

    /** A word and its number. @param ends whether {@code x} is where they end */
    private static void pair(GuiGraphicsExtractor g, Component word, String number, int x, int y, boolean ends) {
        Font font = font();
        int first = font.width(word) + 4, from = ends ? x - first - font.width(number) : x;
        g.text(font, word, from, y, FalloutStyle.PHOSPHOR, true);
        g.text(font, number, from + first, y, FalloutStyle.PALE, true);
    }

    /** Ten cells over the reading on the right, one for each bubble the game would show. */
    @Override
    public void air(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int most = player.getMaxAirSupply(), ticks = Math.clamp(player.getAirSupply(), 0, most);
        if (ticks >= most && !player.isEyeInFluid(FluidTags.WATER)) return;
        int left = HudFigures.air(ticks, most), right = right(g), y = top(g) - 14;
        FalloutStyle.shade(g, right - WIDE, y, WIDE, 9, GROUND);
        occupy(right - WIDE, y, WIDE, 9);
        g.text(font(), AIR, right - WIDE, y, left <= 3 ? FalloutStyle.AMBER : FalloutStyle.PALE, true);
        FalloutStyle.cells(g, right - 10 * FalloutStyle.CELL, y, 10, left, left, HIGH, left <= 3 ? FalloutStyle.AMBER : FROST, true);
    }

    @Override
    public void level(GuiGraphicsExtractor g) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        String number = level.of(player.experienceLevel, 0, 0);
        if (roomy(g)) pair(g, LEVEL, number, right(g) - 1, top(g) + 21, true);
        else g.text(font(), number, middle(g) - font().width(number) / 2, g.guiHeight() - 38, FalloutStyle.PALE, true);
    }

    // --------------------------------------------------------------------------------------- middle

    @Override
    public void heldItem(GuiGraphicsExtractor g) {
        Component name = heldName();
        int alpha = nameAlpha();
        if (alpha <= 8 || name == null) return;
        int width = font().width(name), x = middle(g) - width / 2, y = g.guiHeight() - (roomy(g) ? 46 : 80);
        g.fill(x - 7, y - 3, x + width + 7, y + 11, ClientUiTheme.withAlpha(FalloutStyle.GLASS, alpha * 190 / 255));
        FalloutStyle.draw(g, Piece.BRACKETS, x - 7, y - 3, width + 14, 14, ClientUiTheme.withAlpha(FalloutStyle.DIM, alpha));
        g.text(font(), name, x, y, ClientUiTheme.withAlpha(FalloutStyle.PALE, alpha), true);
    }

    @Override
    public void hotbar(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        Minecraft client = Minecraft.getInstance();
        int left = middle(g) - HALF, top = g.guiHeight() - SLOTS, chosen = player.getInventory().getSelectedSlot();
        rail(g, left, top, HALF * 2);
        for (int i = 1; i < 9; i++) {
            g.fill(left + i * 20, top + 1, left + i * 20 + 1, top + 4, FalloutStyle.DIM);
            g.fill(left + i * 20, top + 17, left + i * 20 + 1, top + 20, FalloutStyle.DIM);
        }
        for (int i = 0; i < 9; i++) if (i != chosen) item(g, player, player.getInventory().getItem(i), left + 3 + i * 20, top + 3, i + 1);
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty()) {
            int x = player.getMainArm().getOpposite() == HumanoidArm.LEFT ? left - 26 : left + HALF * 2 + 4;
            rail(g, x, top, 22);
            item(g, player, offhand, x + 3, top + 3, 10);
        }
        int x = left + chosen * 20 - 1;
        g.fill(x + 1, top, x + 22, top + 21, ClientUiTheme.withAlpha(FalloutStyle.PHOSPHOR, 0x3C));
        FalloutStyle.draw(g, Piece.HALO, x, top - 1, 23, 23, FalloutStyle.PALE);
        item(g, player, player.getInventory().getItem(chosen), x + 4, top + 3, chosen + 1);
        if (client.options.attackIndicator().get() != AttackIndicatorStatus.HOTBAR || client.player == null) return;
        float ready = client.player.getAttackStrengthScale(0);
        if (ready < 1) g.fill(x + 2, top + 18, x + 2 + Math.round(19 * ready), top + 20, FalloutStyle.AMBER);
    }

    private static void rail(GuiGraphicsExtractor g, int x, int y, int width) {
        g.fill(x, y, x + width, y + 21, ClientUiTheme.withAlpha(FalloutStyle.GLASS, 0xC4));
        FalloutStyle.draw(g, Piece.BRACKETS, x, y, width, 21, FalloutStyle.DIM);
    }

    // -------------------------------------------------------------------------------------- compass

    private static final String[] WINDS = { "S", "W", "N", "E" };

    /** The half of the horizon that is ahead, on a scale under the health. */
    @Override
    public void more(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        if (client.getCameraEntity() == null || !roomy(g)) return;
        Font font = client.font;
        float yaw = client.getCameraEntity().getViewYRot(g.deltaTracker().getGameTimeDeltaPartialTick(true));
        int middle = left(g) + WIDE / 2, y = top(g) + 20;
        if (!mortal()) FalloutStyle.shade(g, left(g), y, WIDE, 13, GROUND);
        occupy(left(g), y - 2, WIDE, 15);
        FalloutStyle.draw(g, Piece.RULE_BOTH, middle - WIDE / 2, y, WIDE, 2, FalloutStyle.DIM);
        for (int tick = 0; tick < 24; tick++) {
            double away = Mth.wrapDegrees(tick * 15 - yaw), share = away / 90;
            if (Math.abs(share) >= 1) continue;
            int x = middle + (int) Math.round(share * WIDE / 2), alpha = (int) (255 * Math.min(1, (1 - Math.abs(share)) * 3));
            boolean wind = tick % 6 == 0;
            g.fill(x, y, x + 1, y + (wind ? 4 : tick % 3 == 0 ? 3 : 2), ClientUiTheme.withAlpha(wind ? FalloutStyle.PALE : FalloutStyle.DIM, alpha));
            if (wind && alpha > 16) g.text(font, WINDS[tick / 6], x - font.width(WINDS[tick / 6]) / 2, y + 5, ClientUiTheme.withAlpha(FalloutStyle.PALE, alpha), true);
        }
        FalloutStyle.draw(g, Piece.POINTER, middle - 2, y - 2, 5, 3, FalloutStyle.AMBER);
    }
}
