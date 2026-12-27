package me.mrhakan.agalarhack.skin;

import net.minecraft.client.color.block.BlockTintSource;

/** The colours that are not in any picture: what the game multiplies grass, leaves and water with. Asked for while the world is being built, from any thread. */
public final class WorldTint {
    /** The game's own colours, and which one of the skin's takes their place. */
    public static final BlockTintSource BIRCH = state -> on() ? worn().birch : 0xFF80A755, SPRUCE = state -> on() ? worn().spruce : 0xFF619961;

    private WorldTint() { }

    private static WorldPaint worn() { return GameSkin.world(); }

    public static boolean on() { return worn() != null; }
    public static int grass(int colour) { return worn() == null ? colour : worn().grass.of(colour | 0xFF000000); }
    public static int leaves(int colour) { return worn() == null ? colour : worn().leaves.of(colour | 0xFF000000); }
    public static int water(int colour) { return worn() == null ? colour : worn().water.of(colour | 0xFF000000); }
}
