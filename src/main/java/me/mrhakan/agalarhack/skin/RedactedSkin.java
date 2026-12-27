package me.mrhakan.agalarhack.skin;

import java.util.List;
import java.util.Optional;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.ui.Backdrop;
import me.mrhakan.agalarhack.ui.Box;
import me.mrhakan.agalarhack.ui.ClientScreen;
import me.mrhakan.agalarhack.ui.RedactedStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Tape, paper and ink: buttons askew and in capitals, drawings behind the menus, a label on every screen. */
final class RedactedSkin implements Skin {
    static final RedactedSkin INSTANCE = new RedactedSkin();
    private static final int LABEL_INK = 0x0A0A0B, LABEL_RED = 0xC22F38;

    /** Everything a little lower and drier than one expects, as behind a wall. */
    private static final SoundMood MOOD = new SoundMood()
            .change("^entity\\.(zombie|husk|drowned|zombie_villager|skeleton|stray|bogged|parched|wither|wither_skeleton|creeper|spider|cave_spider|enderman|witch|vindicator|evoker|pillager|ravager|warden|ghast|blaze|piglin|hoglin|zoglin|iron_golem|phantom|guardian|elder_guardian|creaking|ender_dragon)", 0.88f, 1)
            .change("^item\\.(armor|mace|trident|crossbow|axe)", 0.74f, 1)
            .change("^block\\.(chest|ender_chest|wooden_door|iron_door|wooden_trapdoor|iron_trapdoor|fence_gate|barrel|anvil|grindstone|smithing_table|chain|metal|iron|lever)", 0.74f, 1)
            .change("^block\\.(stone|deepslate|deepslate_bricks|deepslate_tiles|nether_bricks|basalt|tuff|tuff_bricks|netherrack|blackstone|polished_deepslate|dripstone_block|calcite)\\.", 0.92f, 1)
            .change("^block\\.(wood|grass|gravel|sand|rooted_dirt|mud|wet_grass|bamboo_wood|cherry_wood|nether_wood)\\.", 0.88f, 0.95f)
            .change("^entity\\.lightning_bolt|^weather\\.rain", 0.82f, 1);

    private RedactedSkin() { }

    @Override public String folder() { return "redacted"; }
    @Override public String title() { return "REDACTED"; }
    @Override public Recolour paint() { return Recolour.PAPER; }
    @Override public HudParts hud() { return RedactedHud.INSTANCE; }
    @Override public WorldPaint world() { return RedactedWorld.PAINT; }
    @Override public boolean lights() { return true; }
    @Override public SoundMood sounds() { return MOOD; }
    @Override public int ink(int colour) { return colour; }

    @Override
    public float askew(AbstractWidget widget, boolean ours) {
        // Lines of a list lie against each other, and a list full of crooked ones is only hard to read.
        return ours && widget.getHeight() < 15 ? 0 : RedactedStyle.tilt(widget.getMessage().getString(), widget.getWidth(), widget.getHeight(), ours ? 1 : 1.8);
    }

    /** In capitals, and red where the strip under it is white. */
    @Override
    public Component label(AbstractWidget widget, Component message, boolean lit) {
        // Capitals are wide. A label that would have to scroll for them stays as it was written.
        boolean loud = Minecraft.getInstance().font.width(Translations.capitals(message.getString())) <= widget.getWidth() - 8;
        MutableComponent written = Component.empty();
        message.visitWithoutResult((style, text) -> {
            Style shown = style.withoutShadow();
            if (lit) shown = shown.withColor(style.getColor() == null ? LABEL_RED : LABEL_INK);
            written.append(Component.literal(loud ? Translations.capitals(text) : text).withStyle(shown));
            return Optional.empty();
        }, Style.EMPTY);
        return written;
    }

    @Override
    public void ground(GuiGraphicsExtractor g, StringWidget text, Screen screen) {
        RedactedStyle.tape(g, text.getX() - 7, text.getY() + text.getHeight() / 2 - 8, text.getWidth() + 14, 15, RedactedStyle.INK);
    }

    @Override
    public void backdrop(GuiGraphicsExtractor g, Screen screen, boolean still) {
        Backdrop picture = screen instanceof TitleScreen ? RedactedStyle.TITLE : screen instanceof ClientScreen || screen.getClass().getName().contains(".options.") ? RedactedStyle.SETTINGS : RedactedStyle.WORLDS;
        picture.draw(g, screen.width, screen.height, still);
    }

    @Override public void veil(GuiGraphicsExtractor g, Screen screen) { RedactedStyle.PAUSED.draw(g, screen.width, screen.height, true); }

    @Override
    public void stamp(GuiGraphicsExtractor g, Screen screen, String name, List<Box> taken) {
        // The client says where one is on its tabs, and what is under the label is meant to be read.
        if (!(screen instanceof TitleScreen || screen instanceof ClientScreen)) RedactedStyle.label(g, screen.getFont(), screen.width, screen.height, Translations.capitals(name), taken);
    }
}
