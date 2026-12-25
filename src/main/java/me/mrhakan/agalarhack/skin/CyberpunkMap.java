package me.mrhakan.agalarhack.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.Translations;
import me.mrhakan.agalarhack.services.WorldClock;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import me.mrhakan.agalarhack.ui.CyberpunkStyle;
import me.mrhakan.agalarhack.ui.CyberpunkStyle.Piece;
import me.mrhakan.agalarhack.ui.hud.HudRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.scores.DisplaySlot;

/**
 * A square map in the upper corner that turns with the player: navy ground, teal water, and a thin line
 * wherever the ground is higher on one side than on the other.
 *
 * <p>It shows the surface and nothing under it, and nobody who is about. A few rows of it are looked at
 * anew every twentieth of a second, and the picture is handed over when all of them have been.
 */
final class CyberpunkMap {
    private static final int SIZE = 54, CELLS = 96, ROWS = 12, PERIOD = 50;
    private static final Identifier PICTURE = Identifier.fromNamespaceAndPath("agalarhack", "cyberpunk/map");
    private static final int NOWHERE = 0xFF0A0A16;

    private final int[] heights = new int[CELLS * CELLS], ground = new int[CELLS * CELLS];
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    private NativeImage pixels;
    private TextureResources texture;
    private ClientLevel seen;
    private int row, fromX, fromZ, shownX, shownZ;
    private boolean ready;
    private long lookedAt;

    /** Where the table of scores begins, which has the older right to that side of the screen. */
    private int scores = Integer.MAX_VALUE;
    private int minute = -1;
    private String language = "";
    private String clock = "";
    private Holder<Biome> biome;
    private String place = "";

    void draw(GuiGraphicsExtractor g, Player player) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || g.guiWidth() < 360 || g.guiHeight() < 200) return;
        look(client.level, player);
        if (!ready) return;
        int x = g.guiWidth() - SIZE - 8, y = 6;
        for (MobEffectInstance effect : player.getActiveEffects()) if (effect.showIcon()) y = Math.max(y, effect.getEffect().value().isBeneficial() ? 30 : 56);
        // The list of modules starts in the same corner. A short one goes on top, and beside a long one there is room.
        var list = ClientServices.registry().find(HudRegistry.class).map(registry -> registry.get("modules")).orElse(null);
        var place = AgalarHackClient.HUD_LAYOUT.get("modules");
        var options = AgalarHackClient.moduleManager.getModule("ModuleList");
        if (list != null && place.visible && place.anchor == Anchor.TOP_RIGHT && options != null && options.isToggled()) {
            int width = list.width().getAsInt(), height = list.height().getAsInt(), listY = AgalarHackClient.HUD_LAYOUT.resolveY("modules", g.guiHeight(), height);
            if (listY + height + 6 <= g.guiHeight() / 4) y = Math.max(y, listY + height + 6);
            else if (listY < y + SIZE + 14) x = Math.min(x, AgalarHackClient.HUD_LAYOUT.resolveX("modules", g.guiWidth(), width) - SIZE - 12);
        }
        if (y + SIZE + 22 < scores) draw(g, client.level, player, x, y);
    }

    private void draw(GuiGraphicsExtractor g, ClientLevel level, Player player, int x, int y) {
        float part = g.deltaTracker().getGameTimeDeltaPartialTick(true), yaw = player.getViewYRot(part);
        double overX = Mth.lerp(part, player.xo, player.getX()) - shownX, overZ = Mth.lerp(part, player.zo, player.getZ()) - shownZ;
        g.fill(x, y, x + SIZE, y + SIZE, NOWHERE);
        g.enableScissor(x, y, x + SIZE, y + SIZE);
        g.pose().pushMatrix();
        g.pose().translate(x + SIZE / 2f, y + SIZE / 2f).rotate((float) Math.toRadians(-yaw - 180)).translate((float) -overX, (float) -overZ);
        g.blit(PICTURE, 0, 0, CELLS, CELLS, 0, 1, 0, 1);
        g.pose().popMatrix();
        g.disableScissor();
        CyberpunkStyle.draw(g, Piece.CHART, x - 1, y - 1, SIZE + 2, SIZE + 2, CyberpunkStyle.CYAN);
        CyberpunkStyle.draw(g, Piece.ARROW, x + SIZE / 2 - 4, y + SIZE / 2 - 5, 8, 8, CyberpunkStyle.CYAN);
        north(g, x + SIZE / 2, y + SIZE / 2, yaw);

        long time = level.getOverworldClockTime();
        int now = WorldClock.hour(time) * 60 + WorldClock.minute(time);
        if (now != minute) clock = (now / 60 < 10 ? "0" : "") + now / 60 + (now % 60 < 10 ? ":0" : ":") + now % 60;
        minute = now;
        Holder<Biome> here = level.getBiome(player.blockPosition());
        String spoken = Minecraft.getInstance().getLanguageManager().getSelected();
        if (here != biome || !spoken.equals(language)) place = here.unwrapKey().map(key -> Translations.capitals(net.minecraft.network.chat.Component.translatable(key.identifier().toLanguageKey("biome")).getString())).orElse("");
        biome = here;
        language = spoken;
        label(g, x - 1, y + SIZE + 3, clock, CyberpunkStyle.CYAN, false);
        label(g, x + SIZE + 1, y + SIZE + 3, place, CyberpunkStyle.YELLOW, true);
    }

    /** @param right whether it ends at {@code x} */
    private static void label(GuiGraphicsExtractor g, int x, int y, String text, int colour, boolean right) {
        if (text.isEmpty()) return;
        var font = Minecraft.getInstance().font;
        int width = Mth.ceil(font.width(text) * 0.72f) + 5, left = right ? x - width : x, top = right && width > SIZE - 22 ? y + 9 : y;
        g.fill(left, top, left + width, top + 8, ClientUiTheme.withAlpha(CyberpunkStyle.NIGHT, 0xB4));
        g.pose().pushMatrix();
        g.pose().translate(left + 3, top + 1.4f).scale(0.72f, 0.72f);
        g.text(font, text, 0, 0, colour, false);
        g.pose().popMatrix();
    }

    /** The letter on the edge where north is. */
    private static void north(GuiGraphicsExtractor g, int cx, int cy, float yaw) {
        double angle = Math.toRadians(-yaw - 180), across = Math.sin(angle), up = -Math.cos(angle), out = (SIZE / 2 - 4) / Math.max(Math.abs(across), Math.abs(up));
        int x = cx + (int) Math.round(across * out), y = cy + (int) Math.round(up * out);
        g.fill(x - 3, y - 4, x + 4, y + 4, CyberpunkStyle.NIGHT);
        g.pose().pushMatrix();
        g.pose().translate(x - 1.6f, y - 2.6f).scale(0.72f, 0.72f);
        g.text(Minecraft.getInstance().font, "N", 0, 0, CyberpunkStyle.RED, false);
        g.pose().popMatrix();
    }

    // ------------------------------------------------------------------------------------- looking

    private void look(ClientLevel level, Player player) {
        if (level != seen) {
            seen = level;
            ready = false;
            row = 0;
        }
        long now = HudDrawing.now();
        // The first time all at once, so that nobody looks at a map that is only half there.
        if (ready && now - lookedAt < PERIOD) return;
        lookedAt = now;
        var sidebar = level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        int lines = sidebar == null ? 0 : Math.min(15, level.getScoreboard().listPlayerScores(sidebar).size()), middle = Minecraft.getInstance().getWindow().getGuiScaledHeight() / 2;
        scores = lines == 0 ? Integer.MAX_VALUE : middle - lines * 6 - 10;
        for (int end = ready ? Math.min(CELLS, row + ROWS) : CELLS; row < end; row++) {
            if (row == 0) {
                fromX = player.getBlockX() - CELLS / 2;
                fromZ = player.getBlockZ() - CELLS / 2;
            }
            survey(level, player, row);
        }
        if (row < CELLS) return;
        row = 0;
        show(level);
    }

    private void survey(ClientLevel level, Player player, int line) {
        int z = fromZ + line;
        LevelChunk chunk = null;
        // Under a roof over the whole world its surface says nothing, so there it is what one could step on nearby.
        boolean roofed = level.dimensionType().hasCeiling();
        for (int i = 0; i < CELLS; i++) {
            int x = fromX + i;
            if (i == 0 || (x & 15) == 0) chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
            int cell = line * CELLS + i;
            if (chunk == null) {
                heights[cell] = Integer.MIN_VALUE;
                continue;
            }
            int y;
            if (roofed) {
                y = player.getBlockY() + 2;
                for (int down = 0; down < 14 && chunk.getBlockState(at.set(x, y, z)).isAir(); down++) y--;
            } else y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            BlockState state = chunk.getBlockState(at.set(x, y, z));
            MapColor colour = state.getMapColor(level, at);
            heights[cell] = y;
            ground[cell] = colour == MapColor.WATER || colour == MapColor.ICE ? 1 : colour == MapColor.FIRE ? 2 : colour == MapColor.WOOD || colour == MapColor.STONE ? 3 : 0;
        }
    }

    private void show(ClientLevel level) {
        if (texture == null) {
            var device = RenderSystem.getDevice();
            var made = device.createTexture(() -> "Cyberpunk map", 5, GpuFormat.RGBA8_UNORM, CELLS, CELLS, 1, 1);
            texture = new TextureResources(made, device.createTextureView(made), RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST));
            Minecraft.getInstance().getTextureManager().registerProvider(PICTURE, new ExternalTextureProvider(texture));
            pixels = new NativeImage(CELLS, CELLS, false);
        }
        int sea = level.getSeaLevel();
        for (int z = 0; z < CELLS; z++) for (int x = 0; x < CELLS; x++) pixels.setPixel(x, z, shade(x, z, sea));
        pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
        shownX = fromX;
        shownZ = fromZ;
        ready = true;
    }

    private int shade(int x, int z, int sea) {
        int cell = z * CELLS + x, height = heights[cell];
        if (height == Integer.MIN_VALUE) return NOWHERE;
        int west = x == 0 ? height : heights[cell - 1], north = z == 0 ? height : heights[cell - CELLS];
        boolean step = west != Integer.MIN_VALUE && Math.abs(west - height) > 1 || north != Integer.MIN_VALUE && Math.abs(north - height) > 1;
        int base = switch (ground[cell]) { case 1 -> 0xFF1F6A70; case 2 -> 0xFFC8572A; case 3 -> 0xFF26264C; default -> 0xFF15183A; };
        if (step) return ClientUiTheme.mix(base, 0xFF6FB4C8, 0.42);
        // Where nothing else is to be seen, the lines between the chunks show that one is moving.
        if ((fromX + x & 15) == 0 || (fromZ + z & 15) == 0) base = ClientUiTheme.mix(base, 0xFF6FB4C8, 0.13);
        return ground[cell] == 0 ? ClientUiTheme.mix(base, 0xFF3C4A86, Math.clamp((height - sea) / 90.0, 0, 0.6)) : base;
    }
}
