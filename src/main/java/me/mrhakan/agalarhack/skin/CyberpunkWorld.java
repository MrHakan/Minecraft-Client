package me.mrhakan.agalarhack.skin;

/** The world of the CYBERPUNK 2077 theme: wet black concrete and steel in panels, plants that glow, and light in the joints of whatever somebody built. */
final class CyberpunkWorld {
    private static final int[] CONCRETE = { 0x07080F, 0x1C1E2C, 0x393D50, 0x646B82, 0xB4C0D8 }, ASPHALT = { 0x05060B, 0x13141F, 0x272A38, 0x464B5C, 0x8890A6 }, MUD = { 0x08060C, 0x201A27, 0x3E3344, 0x64566A, 0xA595AA },
            COMPOSITE = { 0x0B0508, 0x2E141C, 0x5A2834, 0x8C4850, 0xD29896 }, PLASTER = { 0x15151F, 0x3E3F54, 0x70738F, 0xA6ABC6, 0xE4E9FA }, STEEL = { 0x0A0C12, 0x2A3040, 0x5A6578, 0x93A3B5, 0xE4F2FA },
            YELLOW = { 0x241C02, 0x6E5A05, 0xC8A80E, 0xFCE63C, 0xFFFBC0 }, CYAN = { 0x04121C, 0x0B3444, 0x147082, 0x2BB8BE, 0x9CF8EE }, MAGENTA = { 0x16061A, 0x4A1046, 0x961E72, 0xE0429A, 0xFF9AD0 },
            RED = { 0x1A0408, 0x5E0A18, 0xB0182C, 0xFF3B4A, 0xFFA8A0 }, PALE = { 0x14141C, 0x585A6E, 0xA0A4BA, 0xDCE2F2, 0xFFFFFF }, SKIN = { 0x0A0A12, 0x2C2C40, 0x5A5C78, 0x9498B4, 0xE0E6F6 };
    private static final int[] NEON = { 0x2BF0F8, 0xFF3B4A, 0xFCE63C, 0xF23FC0 };

    static final WorldPaint PAINT = new WorldPaint(new Tone(CYAN, 0.8f, 0.88f, 0.9f, 0.72f, 0), new Tone(MAGENTA, 0.8f, 0.92f, 1, 1.12f, 0),
            new Tone(new int[] { 0x05060F, 0x101A3C, 0x1E3A78, 0x3C7CC0, 0x9CE0FF }, 0.8f, 0.85f, 1, 0.95f, 0), 0xFF35C4DC, 0xFF7A44D8)
            .of(Matter.PARTICLE, 0, 0, new Tone(PALE, 0.2f, 0.05f, 1.15f, 1, 0))
            .of(Matter.PAINTING, 0.2f, 0.2f, new Tone(CYAN, 0.35f, 0.25f, 1.1f, 1, 0.2f))
            .of(Matter.WATER, 0, 0, new Tone(PALE, 0.4f, 0.4f, 0.9f, 0.92f, 0.1f))
            .of(Matter.FIRE, 0.25f, 0, new Tone(RED, 0.3f, 0.35f, 1.15f, 1.05f, 0.1f))
            .of(Matter.SOUL_FIRE, 0, 0, new Tone(CYAN, 0.5f, 0.5f, 1.2f, 1.1f, 0.1f))
            .of(Matter.TURF_TOP, 0.45f, 0.5f, new Tone(PALE, 0.4f, 0.3f, 0.9f, 0.98f, 0.15f))
            .of(Matter.TURF, 0.7f, 0.6f, new Tone(MUD, 0.8f, 0.7f, 0.75f, 0.95f, 0.15f))
            .of(Matter.BLOSSOM, 0.7f, 0.7f, new Tone(MAGENTA, 0.6f, 0.45f, 1.25f, 1, 0.2f))
            .of(Matter.FIXED_LEAVES, 0.7f, 0.7f, new Tone(PALE, 0.6f, 0.5f, 1, 1.05f, 0.25f))
            .of(Matter.LEAVES, 0.7f, 0.7f, new Tone(PALE, 0.5f, 0.4f, 1, 1.02f, 0.25f))
            .of(Matter.WEEDS, 0.45f, 0.5f, new Tone(PALE, 0.5f, 0.4f, 1, 1.1f, 0.2f))
            .of(Matter.YELLOW_FLOWERS, 0.4f, 0.3f, new Tone(YELLOW, 0.5f, 0.5f, 1.2f, 1.1f, 0.1f))
            .of(Matter.PLANTS, 0.4f, 0.4f, new Tone(CYAN, 0.45f, 0.18f, 1.25f, 1, 0.15f))
            .of(Matter.ORE, 0.8f, 0.5f, new Tone(CONCRETE, 0.88f, 0.02f, 1.35f, 1.02f, 0.2f))
            .of(Matter.GOLD, 0.6f, 0.3f, new Tone(YELLOW, 0.7f, 0.6f, 1.15f, 1.04f, 0.15f))
            .of(Matter.GEM, 0.6f, 0.4f, new Tone(STEEL, 0.45f, 0.06f, 1.25f, 1.02f, 0.2f))
            .of(Matter.RED, 0.6f, 0.4f, new Tone(RED, 0.65f, 0.55f, 1.15f, 1, 0.2f))
            .of(Matter.COPPER, 0.6f, 0.4f, new Tone(COMPOSITE, 0.45f, 0.35f, 1, 0.95f, 0.25f))
            .of(Matter.METAL, 0.65f, 0.35f, new Tone(STEEL, 0.75f, 0.35f, 0.95f, 0.92f, 0.3f))
            .of(Matter.PALE_STONE, 0.6f, 0.35f, new Tone(PLASTER, 0.85f, 0.7f, 0.7f, 0.88f, 0.2f))
            .of(Matter.SAND, 0.5f, 0.5f, new Tone(PLASTER, 0.78f, 0.66f, 0.7f, 0.80f, 0.15f))
            .of(Matter.SOIL, 0.75f, 0.6f, new Tone(MUD, 0.85f, 0.75f, 0.7f, 0.95f, 0.15f))
            .of(Matter.SNOW, 0.35f, 0.3f, new Tone(new int[] { 0x1C2238, 0x46527A, 0x8290BC, 0xB9C6E8, 0xF0F6FF }, 0.75f, 0.55f, 0.9f, 0.95f, 0.05f))
            .of(Matter.GLASS, 0.3f, 0, new Tone(CYAN, 0.6f, 0.35f, 1.15f, 1.1f, 0.1f))
            .of(Matter.BOARDS, 0.55f, 0.4f, new Tone(COMPOSITE, 0.82f, 0.76f, 0.8f, 0.95f, 0.2f))
            .of(Matter.WOOD, 0.6f, 0.5f, new Tone(COMPOSITE, 0.8f, 0.76f, 0.8f, 0.85f, 0.2f))
            .of(Matter.CLOTH, 0.4f, 0.4f, new Tone(SKIN, 0.55f, 0.12f, 1.2f, 0.95f, 0.2f))
            .of(Matter.DARK_STONE, 0.75f, 0.45f, new Tone(ASPHALT, 0.85f, 0.75f, 0.8f, 1.05f, 0.18f))
            .of(Matter.STONE, 0.75f, 0.45f, new Tone(CONCRETE, 0.88f, 0.66f, 0.85f, 0.95f, 0.18f))
            .of(Matter.THING, 0.5f, 0.2f, new Tone(SKIN, 0.45f, 0.10f, 1.18f, 1.02f, 0.22f))
            .of(Matter.CREATURE, 0.5f, 0.3f, new Tone(SKIN, 0.6f, 0.30f, 1.05f, 0.92f, 0.28f))
            .finish(CyberpunkWorld::wired);

    private CyberpunkWorld() { }

    /** What somebody shaped and set in place on purpose has light in its joints. Rock and mud have not. */
    private static final java.util.regex.Pattern BUILT = java.util.regex.Pattern.compile("^block/(chiseled|polished|smooth|cut|quartz|iron_block|gold_block|diamond_block|netherite_block|emerald_block|lapis_block|purpur|dark_prismarine|crafting|furnace|blast_furnace|smoker|observer|dispenser|dropper|crafter|beacon|respawn|lodestone)");

    private static void wired(int[] pixels, int w, int h, Matter matter, boolean tiles, String name) {
        boolean wall = tiles && switch (matter) { case STONE, DARK_STONE, PALE_STONE, METAL, GOLD, GEM, RED, COPPER, BOARDS -> true; default -> false; };
        boolean grows = switch (matter) { case LEAVES, FIXED_LEAVES, BLOSSOM, WEEDS, TURF_TOP -> true; default -> false; };
        if (!wall && !grows) return;
        int seed = name.hashCode(), neon = NEON[Math.floorMod(seed, NEON.length)], half = w / 2;
        boolean built = BUILT.matcher(name).find();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int at = y * w + x;
            if (pixels[at] >>> 24 == 0) continue;
            if (grows) {
                // Only the points of the leaves, and only some of them.
                float tip = Pigment.step(Relief.bright(pixels[at]), 0.62f, 0.9f) * Pigment.step(Relief.noise(x, y, w, h, 7, seed + 60), 0.1f, 0.6f);
                pixels[at] = Pigment.lit(pixels[at], 0.82f + 0.75f * tip);
                continue;
            }
            // A plate from edge to edge: a dark joint, and light on the edge below it.
            int edge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
            float joint = edge == 0 ? 0.45f : edge == 1 ? (x <= 1 || y <= 1 ? 1.30f : 0.75f) : 1;
            int colour = Pigment.lit(pixels[at], joint);
            // Rain has run down it.
            float wet = Relief.noise(x * 8, y, w * 8, h, 22, seed + 61);
            colour = Pigment.mix(colour, 0x9FC4F0, 0.16f * Pigment.step(wet, 0.45f, 0.95f));
            if (built) {
                int inset = w / 8, corner = Math.min(x, w - 1 - x) + Math.min(y, h - 1 - y);
                // A line that runs along the plate and cuts one corner off, as every frame of this theme does.
                boolean line = edge == inset && corner >= inset * 3 || corner == inset * 3 && edge > inset;
                boolean lights = (Relief.hash(x * 4 / w, y * 4 / h, seed) & 3) != 0;
                if (line && lights) colour = Pigment.mix(colour, neon, 0.92f);
                else if (Math.abs(edge - inset) == 1 && lights && corner >= inset * 3) colour = Pigment.mix(colour, neon, 0.28f);
            }
            pixels[at] = colour;
        }
    }
}
