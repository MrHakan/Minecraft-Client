package me.mrhakan.agalarhack.skin;

import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.ui.Backdrop;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientScreen;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.EldenStyle;
import me.mrhakan.agalarhack.ui.EldenStyle.Piece;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Dark glass, old gold and mist, with a land under a tree of light behind the menus. */
final class EldenSkin implements Skin {
    static final EldenSkin INSTANCE = new EldenSkin();
    /** What the game writes the titles of containers in, on a panel that is pale in every other skin. */
    private static final int TITLES = 0xFF404040;
    private static final int LIT = 0xFFF2D4;
    /** Where the middle of the game's name is on the first screen, and how large the ring behind it is. */
    private static final int NAME_Y = 53, RING = 190;

    /** Everything out there is a little heavier: what walks at night most of all, then doors, armour and stone. */
    private static final SoundMood MOOD = new SoundMood()
            .change("^entity\\.(zombie|husk|drowned|zombie_villager|skeleton|stray|bogged|parched|wither|wither_skeleton|creeper|spider|cave_spider|enderman|witch|vindicator|evoker|pillager|ravager|warden|ghast|blaze|piglin|hoglin|zoglin|iron_golem|phantom|guardian|elder_guardian|creaking|ender_dragon)", 0.84f, 1)
            .change("^item\\.(armor|mace|trident|crossbow|axe)", 0.86f, 1)
            .change("^block\\.(chest|ender_chest|wooden_door|iron_door|wooden_trapdoor|iron_trapdoor|fence_gate|barrel|anvil|grindstone|smithing_table|chain|metal|iron|lever)", 0.86f, 1)
            .change("^block\\.(stone|deepslate|deepslate_bricks|deepslate_tiles|nether_bricks|basalt|tuff|tuff_bricks|netherrack|blackstone|polished_deepslate|dripstone_block|calcite)\\.", 0.88f, 1)
            .change("^block\\.(wood|grass|gravel|sand|rooted_dirt|mud|wet_grass|bamboo_wood|cherry_wood|nether_wood)\\.", 0.94f, 0.95f)
            .change("^entity\\.lightning_bolt|^weather\\.rain", 0.90f, 1);

    private EldenSkin() { }

    @Override public String folder() { return "elden"; }
    @Override public String title() { return "ELDEN RING"; }
    @Override public Recolour paint() { return Recolour.GLASS; }
    @Override public HudParts hud() { return EldenHud.INSTANCE; }
    @Override public WorldPaint world() { return EldenWorld.PAINT; }
    @Override public boolean lights() { return true; }
    @Override public SoundMood sounds() { return MOOD; }
    @Override public int ink(int colour) { return colour == TITLES ? 0xFFD9CFAF : colour; }
    @Override public float askew(AbstractWidget widget, boolean ours) { return 0; }

    @Override
    public Component label(AbstractWidget widget, Component message, boolean lit) {
        if (!lit) return message;
        MutableComponent written = Component.empty();
        message.visitWithoutResult((style, text) -> {
            written.append(Component.literal(text).withStyle(style.getColor() == null ? style.withColor(LIT) : style));
            return Optional.empty();
        }, Style.EMPTY);
        return written;
    }

    @Override
    public void ground(GuiGraphicsExtractor g, StringWidget text, Screen screen) {
        EldenStyle.plate(g, text.getX() - 12, text.getY() + text.getHeight() / 2 - 8, text.getWidth() + 24, 16, 255);
    }

    @Override
    public void backdrop(GuiGraphicsExtractor g, Screen screen, boolean still) {
        boolean first = screen instanceof TitleScreen;
        Backdrop picture = first ? EldenStyle.TITLE : screen instanceof ClientScreen || screen.getClass().getName().contains(".options.") ? EldenStyle.SETTINGS : EldenStyle.WORLDS;
        picture.draw(g, screen.width, screen.height, still);
        if (first) EldenStyle.draw(g, Piece.RING, screen.width / 2 - RING / 2, NAME_Y - RING / 2, RING, RING, ClientUiTheme.withAlpha(0xBE8C3C, 0xE0));
    }

    @Override public void veil(GuiGraphicsExtractor g, Screen screen) { EldenStyle.PAUSED.draw(g, screen.width, screen.height, true); }

    /** The band that big words stand on in that game: here the two there are when somebody has died. */
    @Override
    public void under(GuiGraphicsExtractor g, Screen screen) {
        if (!(screen instanceof DeathScreen)) return;
        int wide = Math.min(screen.width, 460), x = (screen.width - wide) / 2;
        EldenStyle.draw(g, Piece.BAND, x, 50, wide, 33, 0xE0000000);
        EldenStyle.draw(g, Piece.HAIRLINE, x, 49, wide, 2, 0xC08A1A14);
        EldenStyle.draw(g, Piece.HAIRLINE, x, 82, wide, 2, 0xC08A1A14);
    }

    /** Nothing: the screens of that game carry no mark. */
    @Override public void stamp(GuiGraphicsExtractor g, Screen screen, String name, List<Box> taken) { }
}
