package me.mrhakan.agalarhack.skin;

/** The world of the FALLOUT theme, long after the end of it: stained concrete, rust, dead straw, bare trees, and water nobody should drink. */
final class FalloutWorld {
    private static final int[] CONCRETE = { 0x14150F, 0x3B3C31, 0x6B6A56, 0x979377, 0xCEC7A2 }, SLAG = { 0x0C0D0A, 0x272820, 0x49483A, 0x716D57, 0xA9A384 }, ASH = { 0x14110B, 0x382F20, 0x645538, 0x8C7A54, 0xBFAE80 },
            DRIFTWOOD = { 0x12100C, 0x39342A, 0x665D4A, 0x93876B, 0xC6B992 }, DUST = { 0x2E281A, 0x655A3D, 0x9A8B62, 0xC4B588, 0xE7DCB4 }, IRON = { 0x10110E, 0x3B3D37, 0x6E7067, 0xA3A392, 0xDBD8BF },
            BRASS = { 0x1B1606, 0x54471A, 0x93803A, 0xC6B262, 0xEFE3A8 }, STRAW = { 0x1E190F, 0x453B24, 0x73643F, 0xA39166, 0xD2C298 }, DEAD = { 0x1C160C, 0x4B3B1E, 0x7C6433, 0xA98B4C, 0xD3B877 },
            PALE = { 0x1A1812, 0x625E4C, 0xA8A282, 0xDDD5B0, 0xF6F0D4 }, SICK = { 0x13130D, 0x3F3F30, 0x747259, 0xA8A382, 0xDDD6B4 }, BRICK = { 0x140907, 0x43241A, 0x77463A, 0xA5725C, 0xD6AE92 },
            GLOW = { 0x0F2408, 0x2E6B1C, 0x6FC23C, 0xB6F26A, 0xEFFFC0 };
    private static final int RUST = 0x7A3E1C, OLD_RUST = 0x4A2412, GRIME = 0x24231A, LICHEN = 0x6F7A3A;

    static final WorldPaint PAINT = new WorldPaint(new Tone(STRAW, 0.7f, 0.78f, 0.62f, 1.02f, 0), new Tone(DEAD, 0.75f, 0.85f, 0.7f, 1.12f, 0),
            new Tone(new int[] { 0x0A1406, 0x1F3A16, 0x46702A, 0x86B94A, 0xCDEB8A }, 0.8f, 0.85f, 0.7f, 1, 0), 0xFFB49A5C, 0xFF7E7040)
            .of(Matter.PARTICLE, 0, 0, new Tone(PALE, 0.35f, 0.2f, 0.9f, 1, 0))
            .of(Matter.PAINTING, 0.35f, 0.5f, new Tone(DRIFTWOOD, 0.5f, 0.45f, 0.6f, 0.88f, 0.2f))
            .of(Matter.WATER, 0, 0, new Tone(PALE, 0.3f, 0.3f, 0.7f, 0.95f, 0))
            .of(Matter.FIRE, 0.25f, 0, new Tone(BRASS, 0.2f, 0.18f, 1, 1, 0.1f))
            .of(Matter.SOUL_FIRE, 0, 0, new Tone(GLOW, 0.7f, 0.75f, 1, 1, 0.1f))
            .of(Matter.TURF_TOP, 0.5f, 0.7f, new Tone(PALE, 0.45f, 0.35f, 0.7f, 1.02f, 0.05f))
            .of(Matter.TURF, 0.75f, 0.9f, new Tone(ASH, 0.72f, 0.66f, 0.7f, 0.98f, 0.12f))
            .of(Matter.BLOSSOM, 0.7f, 0.9f, new Tone(DEAD, 0.85f, 0.82f, 0.8f, 0.95f, 0.15f))
            .of(Matter.FIXED_LEAVES, 0.7f, 0.9f, new Tone(PALE, 0.6f, 0.5f, 0.8f, 1.05f, 0.2f))
            .of(Matter.LEAVES, 0.7f, 0.9f, new Tone(PALE, 0.5f, 0.45f, 0.7f, 1.02f, 0.2f))
            .of(Matter.WEEDS, 0.45f, 0.7f, new Tone(PALE, 0.5f, 0.45f, 0.65f, 1, 0.2f))
            .of(Matter.YELLOW_FLOWERS, 0.45f, 0.4f, new Tone(BRASS, 0.5f, 0.4f, 0.8f, 1, 0.1f))
            .of(Matter.PLANTS, 0.45f, 0.6f, new Tone(STRAW, 0.55f, 0.45f, 0.7f, 0.95f, 0.15f))
            .of(Matter.ORE, 0.85f, 0.8f, new Tone(CONCRETE, 0.78f, 0.08f, 1.05f, 0.98f, 0.18f))
            .of(Matter.GOLD, 0.7f, 0.6f, new Tone(BRASS, 0.6f, 0.52f, 0.75f, 0.98f, 0.22f))
            .of(Matter.GEM, 0.7f, 0.5f, new Tone(IRON, 0.4f, 0.24f, 0.8f, 0.95f, 0.25f))
            .of(Matter.RED, 0.7f, 0.7f, new Tone(BRICK, 0.55f, 0.45f, 0.85f, 0.95f, 0.2f))
            .of(Matter.COPPER, 0.7f, 0.7f, new Tone(ASH, 0.35f, 0.3f, 0.7f, 0.92f, 0.2f))
            .of(Matter.METAL, 0.8f, 0.7f, new Tone(IRON, 0.65f, 0.4f, 0.65f, 0.92f, 0.28f))
            .of(Matter.PALE_STONE, 0.8f, 0.7f, new Tone(DUST, 0.75f, 0.6f, 0.65f, 0.94f, 0.12f))
            .of(Matter.SAND, 0.55f, 0.7f, new Tone(DUST, 0.65f, 0.55f, 0.65f, 0.92f, 0.08f))
            .of(Matter.SOIL, 0.8f, 0.9f, new Tone(ASH, 0.75f, 0.65f, 0.7f, 0.98f, 0.12f))
            .of(Matter.SNOW, 0.4f, 0.4f, new Tone(new int[] { 0x3A3C36, 0x70726A, 0xA3A498, 0xCFCEBE, 0xEFECDC }, 0.7f, 0.55f, 0.6f, 0.98f, 0.05f))
            .of(Matter.GLASS, 0.3f, 0, new Tone(new int[] { 0x101A10, 0x34483A, 0x6B8468, 0xA8BE98, 0xE4F0CC }, 0.6f, 0.35f, 0.7f, 0.98f, 0.1f))
            .of(Matter.BOARDS, 0.75f, 0.9f, new Tone(DRIFTWOOD, 0.75f, 0.6f, 0.6f, 0.96f, 0.2f))
            .of(Matter.WOOD, 0.8f, 0.9f, new Tone(DRIFTWOOD, 0.75f, 0.6f, 0.6f, 0.96f, 0.2f))
            .of(Matter.CLOTH, 0.45f, 0.6f, new Tone(SICK, 0.5f, 0.32f, 0.6f, 0.88f, 0.18f))
            .of(Matter.DARK_STONE, 0.9f, 0.7f, new Tone(SLAG, 0.75f, 0.6f, 0.65f, 1.02f, 0.18f))
            .of(Matter.STONE, 0.9f, 0.7f, new Tone(CONCRETE, 0.8f, 0.52f, 0.68f, 0.98f, 0.18f))
            .of(Matter.THING, 0.55f, 0.4f, new Tone(SICK, 0.45f, 0.25f, 0.75f, 0.95f, 0.2f))
            .of(Matter.CREATURE, 0.55f, 0.6f, new Tone(SICK, 0.5f, 0.5f, 0.55f, 0.9f, 0.22f))
            .finish(FalloutWorld::weathered);

    private FalloutWorld() { }

    /** Two hundred years of rain: rust in patches and in streaks below them, grime in the low parts, something growing on stone. */
    private static void weathered(int[] pixels, int w, int h, Matter matter, boolean tiles, String name) {
        float rust = switch (matter) { case METAL -> 0.85f; case COPPER -> 0.35f; case GOLD -> 0.30f; case ORE, STONE, DARK_STONE, PALE_STONE -> 0.10f; case BOARDS -> 0.16f; case THING -> 0.22f; default -> 0; };
        float grime = switch (matter) { case STONE, PALE_STONE, BOARDS, WOOD, CLOTH, METAL -> 0.55f; case CREATURE, THING, SNOW, GLASS -> 0.30f; default -> 0; };
        float lichen = matter == Matter.STONE || matter == Matter.PALE_STONE || matter == Matter.WOOD ? 0.30f : 0;
        if (rust + grime + lichen == 0) return;
        int seed = name.hashCode();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int at = y * w + x;
            if (pixels[at] >>> 24 == 0) continue;
            float patch = 0.65f * Relief.noise(x, y, w, h, 14, seed + 40) + 0.45f * Relief.noise(x, y, w, h, 5, seed + 41) + 0.2f * Relief.noise(x, y, w, h, 2, seed + 42);
            float streak = Relief.noise(x * 8, y, w * 8, h, 26, seed + 43);
            float dirt = 0.6f * Relief.noise(x, y, w, h, 20, seed + 44) + 0.5f * streak;
            float much = rust * Pigment.step(patch + 0.35f * streak, 0.10f, 0.62f), fine = 0.5f + 0.5f * Relief.noise(x, y, w, h, 3, seed + 45);
            // What tells ores and tools apart is their colour, so that is what rust goes round.
            much *= 1 - 0.75f * Pigment.step(Pigment.rich(pixels[at]), 0.35f, 0.7f);
            int colour = Pigment.mix(pixels[at], Pigment.mix(0xFF000000 | RUST, OLD_RUST, fine), much * (0.75f + 0.25f * fine));
            colour = Pigment.mix(colour, GRIME, grime * Pigment.step(dirt, 0.12f, 0.75f) * 0.55f);
            pixels[at] = Pigment.mix(colour, LICHEN, lichen * Pigment.step(Relief.noise(x, y, w, h, 11, seed + 46) + 0.5f * Relief.noise(x, y, w, h, 3, seed + 47), 0.55f, 0.95f));
        }
    }
}
