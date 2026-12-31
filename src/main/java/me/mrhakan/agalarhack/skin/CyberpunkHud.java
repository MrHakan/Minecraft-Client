package me.mrhakan.agalarhack.skin;

import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.CyberpunkStyle;
import me.mrhakan.agalarhack.ui.CyberpunkStyle.Piece;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;

/**
 * A red bar beside a badge in the upper corner and thinner ones under it, slots with a strip that tells how
 * rare a thing is, what is in hand counted like ammunition, and a map of the ground.
 */
final class CyberpunkHud extends HudDrawing {
    static final CyberpunkHud INSTANCE = new CyberpunkHud();
    private static final int LEFT = 6, BADGE = 24, START = LEFT + BADGE + 4, LONG = 98, HALF = 91, SLOTS = 22, NARROW = 580;
    /** How far below the first row each of the rows is, and how high they are. */
    private static final int[] ROWS = { 0, 11, 19, 27, 35 };
    private static final int FIRST = 10, OTHER = 7;
    private static final int GROOVE = 0xFF3E1219, STEEL = 0xFF39C4D6, BREATH = 0xFFB2E2FF, HIDE = 0xFFFF9A48, SICK = 0xFFB0CE3A, ASHES = 0xFF968A94, ICE = 0xFF86C8FF, LOST = 0xFF9C3230;
    /** What an empty slot, a full one and the chosen one are made of. */
    private static final int BARE = 0xA0170B13, FULL = 0xD2101A26, HELD = 0xE61A3240, RIM = 0xFF3C6A74;
    /** How long what was lost stays to be seen, and how fast it goes then, in health a second. */
    private static final int LINGER = 600;
    private static final double DRAIN = 16;

    /** Two numbers and the text that says them, written anew only when one of the two is another. */
    private static final class Reading {
        private long shown = Long.MIN_VALUE;
        private String text = "";

        String of(int now, int most, int extra) {
            long key = ((long) now << 42) ^ ((long) most << 21) ^ extra;
            if (key != shown) text = HudFigures.of(now, most, extra);
            shown = key;
            return text;
        }

        /** With noughts in front, as many as it takes. */
        String padded(int number, int digits) {
            if (number != shown) {
                text = Integer.toString(number);
                if (text.length() < digits) text = "0".repeat(digits - text.length()) + text;
            }
            shown = number;
            return text;
        }
    }

    private final Reading health = new Reading(), food = new Reading(), armor = new Reading(), air = new Reading(), mount = new Reading(), level = new Reading(), rounds = new Reading(), stock = new Reading();
    private final CyberpunkMap map = new CyberpunkMap();
    private double trail;
    private int shownHealth = -1;
    private long hurtAt = -10_000, drawnAt;

    private CyberpunkHud() { }

    // ---------------------------------------------------------------------------------------- bars

    private static int top(GuiGraphicsExtractor g) { return underName(g, 6); }

    /** A number behind a bar, on the dark ground that the bar lies on too. */
    private static void reading(GuiGraphicsExtractor g, int x, int y, int height, String text, int colour, float size) {
        var font = Minecraft.getInstance().font;
        g.pose().pushMatrix();
        g.pose().translate(x, y + height / 2f - 3.6f * size).scale(size, size);
        g.text(font, text, 0, 0, colour, false);
        g.pose().popMatrix();
    }

    private static int wide(String text, float size) { return Mth.ceil(Minecraft.getInstance().font.width(text) * size); }

    /** What a row lies on, dark enough for thin lines to be seen in front of a bright sky. */
    private static void ground(GuiGraphicsExtractor g, int y, int width, int height) {
        CyberpunkStyle.draw(g, Piece.GROOVE, START - 3, y, width, height, ClientUiTheme.withAlpha(CyberpunkStyle.NIGHT, 0xB4));
        occupy(START - 3, y, width, height);
    }

    static int length(double most) { return (int) Math.clamp(58 + most * 2, 68, 150); }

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
        boolean low = HudFigures.low(left, most), moves = CyberpunkStyle.moves();
        int colour = switch (condition(player)) { case WITHERED -> ASHES; case POISONED -> SICK; case FROZEN -> ICE; case WELL -> CyberpunkStyle.RED; };
        int y = top(g), length = length(most), cells = Math.min(10, (extra + 1) / 2), shake = moves ? CyberpunkStyle.jump(time - hurtAt) : 0;
        String text = health.of(left, most, extra);
        ground(g, y, 3 + length + cells * 4 + wide(text, 0.86f) + (low ? 25 : 14), FIRST);

        int room = length - 2, now = most <= 0 ? 0 : Math.clamp(Math.round(room * (float) left / most), left > 0 ? 1 : 0, room), before = most <= 0 ? 0 : Math.clamp((int) Math.round(room * trail / most), now, room);
        CyberpunkStyle.draw(g, Piece.GROOVE, START, y + 1, length, 8, GROOVE);
        if (before > now) g.fill(START + 1 + now, y + 2, START + 1 + before, y + 8, time - hurtAt < 90 ? 0xFFFFE9E4 : LOST);
        CyberpunkStyle.draw(g, Piece.CHARGE, START + 1 + shake, y + 2, now, 6, colour);
        // What takes the blow first: a cell for every two of it, behind the end of the bar.
        for (int i = 0; i < cells; i++) {
            boolean half = i == cells - 1 && extra % 2 == 1 && extra < 20;
            g.fill(START + length + 1 + i * 4, half ? y + 5 : y + 2, START + length + 4 + i * 4, y + 8, CyberpunkStyle.CYAN);
        }
        int x = START + length + cells * 4 + 4;
        if (shake != 0) reading(g, x - shake, y, FIRST, text, CyberpunkStyle.CYAN, 0.86f);
        reading(g, x, y, FIRST, text, low ? CyberpunkStyle.YELLOW : CyberpunkStyle.RED, 0.86f);
        if (low) CyberpunkStyle.draw(g, Piece.ALERT, x + wide(text, 0.86f) + 3, y, 9, 9, ClientUiTheme.withAlpha(CyberpunkStyle.YELLOW, moves ? (int) (200 + 55 * Math.sin(time / 260.0)) : 255));
        badge(g, y);
        if (low) danger(g, moves ? 0.72 + 0.28 * Math.sin(time / 420.0) : 0.8);
    }

    /** Red that comes in from above and below, stronger and weaker as one breathes. */
    private static void danger(GuiGraphicsExtractor g, double share) {
        int red = ClientUiTheme.withAlpha(0xE0202A, (int) (0x60 * share)), none = 0x00E0202A, reach = g.guiHeight() / 6;
        g.fillGradient(0, 0, g.guiWidth(), reach, red, none);
        g.fillGradient(0, g.guiHeight() - reach, g.guiWidth(), g.guiHeight(), none, red);
    }

    /** The level, in the badge at the head of the bars. */
    private void badge(GuiGraphicsExtractor g, int y) {
        CyberpunkStyle.draw(g, Piece.BADGE, LEFT, y, BADGE, BADGE, 0xDC0F1E2A);
        CyberpunkStyle.draw(g, Piece.BADGE_EDGE, LEFT, y, BADGE, BADGE, CyberpunkStyle.CYAN);
        occupy(LEFT, y, BADGE, BADGE);
        String text = level.of(player().experienceLevel, 1000, 0);
        float size = text.length() > 2 ? 0.8f : 1;
        reading(g, LEFT + (BADGE - wide(text, size) + 1) / 2, y - 1, BADGE, text, CyberpunkStyle.CYAN, size);
    }

    /** One of the thinner rows. */
    private static void thin(GuiGraphicsExtractor g, int row, double share, int colour, String text, int ink) {
        int y = top(g) + ROWS[row], now = (int) Math.round(LONG * Math.clamp(share, 0, 1));
        ground(g, y, LONG + wide(text, 0.72f) + 16, OTHER);
        g.fill(START, y + 2, START + LONG, y + 5, GROOVE);
        CyberpunkStyle.draw(g, Piece.CHARGE, START, y + 2, now, 3, colour);
        reading(g, START + LONG + 4, y, OTHER, text, ink, 0.72f);
    }

    /** One of the thinner rows in ten cells, each of them worth two. */
    private static void cells(GuiGraphicsExtractor g, int row, int points, int colour, String text) {
        int y = top(g) + ROWS[row];
        ground(g, y, LONG + wide(text, 0.72f) + 16, OTHER);
        for (int i = 0; i < 10; i++) {
            int x = START + i * 10, on = Math.clamp(points - i * 2, 0, 2) * 4;
            g.fill(x + on, y + 2, x + 8, y + 5, GROOVE);
            if (on > 0) g.fill(x, y + 2, x + on, y + 5, colour);
        }
        reading(g, START + LONG + 4, y, OTHER, text, colour, 0.72f);
    }

    @Override
    public void food(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int now = player.getFoodData().getFoodLevel(), colour = player.hasEffect(MobEffects.HUNGER) ? SICK : now <= 6 ? HIDE : CyberpunkStyle.YELLOW;
        thin(g, 1, now / 20.0, colour, food.of(now, 20, 0), colour);
    }

    @Override
    public void armor(GuiGraphicsExtractor g) {
        Player player = player();
        int points = player == null ? 0 : player.getArmorValue();
        if (points > 0) cells(g, 2, points, STEEL, armor.of(points, 1000, 0));
    }

    @Override
    public void air(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null) return;
        int most = player.getMaxAirSupply(), ticks = Math.clamp(player.getAirSupply(), 0, most);
        if (ticks >= most && !player.isEyeInFluid(FluidTags.WATER)) return;
        int bubbles = HudFigures.air(ticks, most);
        cells(g, player.getArmorValue() > 0 ? 3 : 2, bubbles * 2, bubbles <= 3 ? CyberpunkStyle.RED : BREATH, air.of(bubbles, 10, 0));
    }

    /** The game does not say how hungry a rider is, so the row for that is free. */
    @Override
    public void mount(GuiGraphicsExtractor g) {
        Player player = player();
        if (player == null || !(player.getVehicle() instanceof LivingEntity ridden) || !ridden.showVehicleHealth()) return;
        int left = Mth.ceil(ridden.getHealth()), most = Mth.ceil(ridden.getMaxHealth());
        thin(g, 1, most <= 0 ? 0 : left / (double) most, HIDE, mount.of(left, most, 0), HIDE);
    }

    // --------------------------------------------------------------------------------------- lower

    @Override public int chatUp(int width) { return mortal() && width < NARROW ? 4 : 0; }

    /** Beside the bar that fills up to the next one, or over the end of it where the client's lines need the room beside it. */
    @Override
    public void level(GuiGraphicsExtractor g) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        String word = Language.getInstance().getOrDefault("agalarhack.cyberpunk.level", "LEVEL"), number = level.of(player.experienceLevel, 1000, 0);
        int first = wide(word, 0.72f), width = first + wide(number, 1) + 12, x = middle(g) - HALF - width - 3, y = g.guiHeight() - 33;
        if (g.guiWidth() < NARROW) {
            x = middle(g) - HALF;
            y -= 9;
        } else occupy(x, y, width, 11);
        CyberpunkStyle.draw(g, Piece.PLATE, x, y, width, 11, ClientUiTheme.withAlpha(CyberpunkStyle.NIGHT, 0xB4));
        reading(g, x + 4, y + 1, 11, word, CyberpunkStyle.RED, 0.72f);
        reading(g, x + first + 7, y, 11, number, CyberpunkStyle.CYAN, 1);
    }

    /** What has just been taken in hand, as an answer in a talk: black on yellow. */
    @Override
    public void heldItem(GuiGraphicsExtractor g) {
        Component name = heldName();
        int alpha = nameAlpha();
        if (alpha <= 8 || name == null) return;
        var font = Minecraft.getInstance().font;
        String text = name.getString();
        int width = font.width(text) + 14, x = middle(g) - width / 2, y = g.guiHeight() - 48;
        CyberpunkStyle.answer(g, x, y, width, 13, CyberpunkStyle.YELLOW, alpha);
        g.text(font, text, x + 6, y + 3, ClientUiTheme.withAlpha(CyberpunkStyle.NIGHT, alpha), false);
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
        if (ready >= 1) return;
        int x = left + 1 + chosen * 20;
        g.fill(x - 1, top - 7, x + 20, top - 4, CyberpunkStyle.NIGHT);
        g.fill(x, top - 6, x + Math.round(19 * ready), top - 5, CyberpunkStyle.YELLOW);
    }

    /** The strip on the left says how rare a thing is, as on everything one can pick up in that game. */
    private static int rare(ItemStack stack) {
        return switch (stack.getRarity()) { case COMMON -> 0xFFCFDCE0; case UNCOMMON -> 0xFF34E096; case RARE -> 0xFF4C86FF; case EPIC -> 0xFFB45CFF; };
    }

    private static void slot(GuiGraphicsExtractor g, Player player, ItemStack stack, int x, int top, int number, boolean chosen) {
        int more = chosen ? 1 : 0, size = 19 + more * 2, y = top - (chosen ? 2 : 0);
        boolean bare = stack.isEmpty();
        if (chosen) CyberpunkStyle.glow(g, x - more, y - more, size, size, CyberpunkStyle.thin(CyberpunkStyle.CYAN, 0.62));
        CyberpunkStyle.draw(g, Piece.PLATE, x - more, y - more, size, size, chosen ? HELD : bare ? BARE : FULL);
        CyberpunkStyle.draw(g, bare && !chosen ? Piece.TICKS : Piece.EDGE, x - more, y - more, size, size, chosen ? CyberpunkStyle.CYAN : bare ? 0xFFB04844 : RIM);
        if (!bare) g.fill(x - more, y - more, x - more + 2, y - more + size, rare(stack));
        item(g, player, stack, x + 2, y + 2, number + 1);
    }

    // ---------------------------------------------------------------------------------------- more

    @Override
    public void more(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        Player player = player();
        if (player == null || client.getDebugOverlay().showDebugScreen()) return;
        if (!player.isSpectator()) rounds(g, player);
        map.draw(g, player);
    }

    /** What is in hand as if one could shoot it: how much is ready, how much there is, and the thing itself. */
    private void rounds(GuiGraphicsExtractor g, Player player) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) return;
        int ready, all;
        if (held.getItem() instanceof ProjectileWeaponItem weapon) {
            ready = count(player.getInventory(), weapon.getAllSupportedProjectiles());
            all = held.getMaxDamage() - held.getDamageValue();
        } else if (held.isDamageableItem()) {
            ready = held.getMaxDamage() - held.getDamageValue();
            all = held.getMaxDamage();
        } else {
            ready = held.getCount();
            all = 0;
            Inventory inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) if (ItemStack.isSameItem(inventory.getItem(i), held)) all += inventory.getItem(i).getCount();
        }
        String big = rounds.padded(ready, 3), small = stock.padded(all, 4);
        int first = wide(big, 1.7f), second = wide(small, 1), width = first + second + 48, x = g.guiWidth() - width - 6, y = g.guiHeight() - 30;
        if (x < middle(g) + HALF + 6 + (player.getOffhandItem().isEmpty() ? 0 : 30)) return;
        CyberpunkStyle.draw(g, Piece.PLATE, x, y, width, 24, ClientUiTheme.withAlpha(CyberpunkStyle.NIGHT, 0x9C));
        occupy(x, y, width, 24);
        g.fill(x, y, x + 2, y + 24, rare(held));
        CyberpunkStyle.draw(g, Piece.TRIANGLE, x + 5, y + 8, 6, 8, CyberpunkStyle.RED);
        reading(g, x + 14, y, 24, big, held.isDamageableItem() && ready * 10 <= all ? CyberpunkStyle.YELLOW : CyberpunkStyle.CYAN, 1.7f);
        reading(g, x + 17 + first, y + 2, 24, small, CyberpunkStyle.RED, 1);
        g.pose().pushMatrix();
        g.pose().translate(x + width - 25, y + 1).scale(1.35f, 1.35f);
        g.item(player, held, 0, 0, 11);
        g.pose().popMatrix();
    }

    private static int count(Inventory inventory, java.util.function.Predicate<ItemStack> wanted) {
        int found = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) if (wanted.test(inventory.getItem(i))) found += inventory.getItem(i).getCount();
        return found;
    }
}
