package me.mrhakan.agalarhack.skin;

import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.ui.Backdrop;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientScreen;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.FalloutStyle;
import me.mrhakan.agalarhack.ui.FalloutStyle.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Minecraft on the tube of a terminal, with what is left of a town behind the menus. */
final class FalloutSkin implements Skin {
    static final FalloutSkin INSTANCE = new FalloutSkin();
    /** What the game writes the titles of containers in, on a panel that is pale in every other skin. */
    private static final int TITLES = 0x404040;
    private static final int INVERSE = 0x051007;
    /** What it says on the plate. */
    private static final Component SET = Component.translatable("agalarhack.fallout.set");

    /** Tired machines, heavy doors, and creatures that have been out there too long. */
    private static final SoundMood MOOD = new SoundMood()
            .change("^entity\\.(zombie|husk|drowned|zombie_villager|skeleton|stray|bogged|parched|wither|wither_skeleton|creeper|spider|cave_spider|enderman|witch|vindicator|evoker|pillager|ravager|warden|ghast|blaze|piglin|hoglin|zoglin|iron_golem|phantom|guardian|elder_guardian|creaking|ender_dragon)", 0.78f, 1)
            .change("^item\\.(armor|mace|trident|crossbow|axe)", 0.8f, 1)
            .change("^block\\.(chest|ender_chest|wooden_door|iron_door|wooden_trapdoor|iron_trapdoor|fence_gate|barrel|anvil|grindstone|smithing_table|chain|metal|iron|lever)", 0.8f, 1)
            .change("^block\\.(stone|deepslate|deepslate_bricks|deepslate_tiles|nether_bricks|basalt|tuff|tuff_bricks|netherrack|blackstone|polished_deepslate|dripstone_block|calcite)\\.", 0.84f, 1)
            .change("^block\\.(wood|grass|gravel|sand|rooted_dirt|mud|wet_grass|bamboo_wood|cherry_wood|nether_wood)\\.", 0.9f, 0.95f)
            .change("^entity\\.lightning_bolt|^weather\\.rain", 0.86f, 1);

    private FalloutSkin() { }

    @Override public String folder() { return "fallout"; }
    @Override public String title() { return "FALLOUT"; }
    @Override public Recolour paint() { return Recolour.PHOSPHOR; }
    @Override public HudParts hud() { return FalloutHud.INSTANCE; }
    @Override public WorldPaint world() { return FalloutWorld.PAINT; }
    @Override public boolean lights() { return true; }
    @Override public SoundMood sounds() { return MOOD; }
    @Override public float askew(AbstractWidget widget, boolean ours) { return 0; }

    /** A tube has one colour, so white and the lighter greys turn into more or less of it. Black stays, for what is written on light. */
    @Override
    public int ink(int colour) {
        int red = colour >> 16 & 255, green = colour >> 8 & 255, blue = colour & 255;
        if (red != green || red == 0) return colour;
        if (blue == 0) return red == 255 ? colour & 0xFF000000 | FalloutStyle.AMBER & 0xFFFFFF : colour;
        if (blue != red) return colour;
        if ((colour & 0xFFFFFF) == TITLES) return colour & 0xFF000000 | 0xA8E89C;
        return red < 0x60 ? colour : colour & 0xFF000000 | red * 214 / 255 << 16 | red << 8 | red * 200 / 255;
    }

    /** In the colour of the tube, and dark on whatever is lit up. */
    @Override
    public Component label(AbstractWidget widget, Component message, boolean lit) {
        if (!lit && !widget.isActive()) return message;
        MutableComponent written = Component.empty();
        message.visitWithoutResult((style, text) -> {
            Style shown = lit ? style.withColor(INVERSE).withoutShadow() : style.getColor() == null ? style.withColor(FalloutStyle.PALE & 0xFFFFFF) : style;
            written.append(Component.literal(text).withStyle(shown));
            return Optional.empty();
        }, Style.EMPTY);
        return written;
    }

    @Override
    public void ground(GuiGraphicsExtractor g, StringWidget text, Screen screen) {
        int x = text.getX() - 9, y = text.getY() + text.getHeight() / 2 - 8, width = text.getWidth() + 18;
        g.fill(x, y, x + width, y + 16, ClientUiTheme.withAlpha(FalloutStyle.GLASS, 0xB8));
        FalloutStyle.draw(g, Piece.BRACKETS, x, y, width, 16, FalloutStyle.PHOSPHOR);
    }

    @Override
    public void backdrop(GuiGraphicsExtractor g, Screen screen, boolean still) {
        Backdrop picture = screen instanceof TitleScreen ? FalloutStyle.TITLE : screen instanceof ClientScreen || screen.getClass().getName().contains(".options.") ? FalloutStyle.SETTINGS : FalloutStyle.WORLDS;
        picture.draw(g, screen.width, screen.height, still);
        FalloutStyle.scan(g, 0, 0, screen.width, screen.height);
    }

    @Override
    public void veil(GuiGraphicsExtractor g, Screen screen) {
        FalloutStyle.PAUSED.draw(g, screen.width, screen.height, true);
        FalloutStyle.scan(g, 0, 0, screen.width, screen.height);
    }

    /** What the instrument still draws when nobody wears it any more: a few last beats and then a line. */
    @Override
    public void under(GuiGraphicsExtractor g, Screen screen) {
        if (!(screen instanceof DeathScreen)) return;
        int middle = 66, stops = screen.width / 3, edge = FalloutStyle.thin(FalloutStyle.AMBER, 0.75);
        g.fill(0, 47, screen.width, 81, ClientUiTheme.withAlpha(FalloutStyle.GLASS, 0xD8));
        FalloutStyle.scan(g, 0, 47, screen.width, 34);
        g.fill(0, 46, screen.width, 47, edge);
        g.fill(0, 81, screen.width, 82, edge);
        FalloutStyle.draw(g, Piece.SCALE, 0, 47, screen.width, 5, FalloutStyle.thin(FalloutStyle.AMBER, 0.45));
        int words = Minecraft.getInstance().font.width(screen.getTitle()) + 14, last = middle;
        for (int x = 0; x < screen.width; x++) {
            int now = middle - (x < stops ? Math.round(Pulse.at(x / (float) stops * 2.6f) * 14 * (1 - x / (float) stops * 0.5f)) : 0);
            if (Math.abs(x - screen.width / 2) > words) g.fill(x, Math.min(now, last), x + 1, Math.max(now, last) + 1, FalloutStyle.thin(FalloutStyle.AMBER, 0.8));
            last = now;
        }
    }

    /** The plate of the set, screwed on where there is room for it at the bottom left. The client's own windows take all the room there is. */
    @Override
    public void stamp(GuiGraphicsExtractor g, Screen screen, String name, List<Box> taken) {
        if (screen instanceof TitleScreen || screen instanceof DeathScreen || screen instanceof ClientScreen) return;
        var font = screen.getFont();
        Box plate = new Box(5, screen.height - 25, font.width(SET) + 34, 20);
        for (Box other : taken) if (other.x() < plate.right() + 3 && other.right() > plate.x() && other.y() < plate.bottom() && other.bottom() > plate.y() - 3) return;
        FalloutStyle.draw(g, Piece.PLATE, plate.x(), plate.y(), plate.width(), plate.height(), 0xFFFFFFFF);
        g.fill(plate.x() + 9, plate.y() + 5, plate.right() - 9, plate.bottom() - 5, FalloutStyle.GLASS);
        FalloutStyle.draw(g, Piece.LAMP, plate.x() + 11, plate.y() + 7, 6, 6, FalloutStyle.AMBER);
        g.text(font, SET, plate.x() + 20, plate.y() + 6, FalloutStyle.PALE, false);
    }
}
