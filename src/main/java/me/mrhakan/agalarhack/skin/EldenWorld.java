package me.mrhakan.agalarhack.skin;

/** The world of the ELDEN RING theme: pale weathered stone, grass gone olive, trees that have turned gold, dark iron and old gilding. */
final class EldenWorld {
    private static final int[] STONE = { 0x17150F, 0x4A4538, 0x847B66, 0xB5AA8C, 0xE6DCBC }, SLATE = { 0x0D0D10, 0x2B2B2D, 0x4F4D4A, 0x7A7362, 0xB4A98C },
            EARTH = { 0x15100A, 0x3E2F1D, 0x6B5333, 0x97794D, 0xCBB080 }, WOOD = { 0x120C07, 0x3B2A1A, 0x6A4F31, 0x99784C, 0xCDB282 }, SAND = { 0x3A3020, 0x7D6C49, 0xB8A374, 0xDCCB9C, 0xF4E9C6 },
            STEEL = { 0x12110E, 0x45443F, 0x82807A, 0xBAB6A8, 0xF4EEDA }, GILT = { 0x1F1404, 0x5D4010, 0xA87A26, 0xDCB45A, 0xFFF0B8 }, OLIVE = { 0x1A1D10, 0x40451F, 0x727538, 0xA39C54, 0xD6CB8C },
            GOLD_LEAF = { 0x2E1E09, 0x744F18, 0xB98227, 0xE2AC40, 0xFBDF8C }, PALE_LEAF = { 0x1E1A12, 0x6E6650, 0xBAAC84, 0xF2E1AC, 0xFFF4CE }, BONE = { 0x120F0B, 0x40382B, 0x7C705A, 0xB6A98A, 0xE8DDBF },
            BLOOD = { 0x140403, 0x470F0B, 0x7F1E16, 0xB04A36, 0xE0A888 };

    static final WorldPaint PAINT = new WorldPaint(new Tone(OLIVE, 0.6f, 0.60f, 0.72f, 0.96f, 0), new Tone(GOLD_LEAF, 0.7f, 0.90f, 0.9f, 1.28f, 0),
            new Tone(new int[] { 0x0E1A1C, 0x24434A, 0x3F6A6C, 0x6E9890, 0xBFD0B8 }, 0.5f, 0.55f, 0.75f, 0.95f, 0), 0xFFEAB548, 0xFFB08F3C)
            .of(Matter.PARTICLE, 0, 0, new Tone(PALE_LEAF, 0.3f, 0.25f, 0.95f, 1, 0))
            .of(Matter.PAINTING, 0.35f, 0.5f, new Tone(WOOD, 0.35f, 0.25f, 0.8f, 0.92f, 0.3f))
            .of(Matter.WATER, 0, 0, new Tone(PALE_LEAF, 0.25f, 0.25f, 0.8f, 0.92f, 0))
            .of(Matter.FIRE, 0.25f, 0, new Tone(GILT, 0.3f, 0.35f, 1, 1, 0.1f))
            .of(Matter.SOUL_FIRE, 0, 0, new Tone(STEEL, 0.2f, 0.1f, 0.9f, 1, 0.1f))
            .of(Matter.TURF_TOP, 0.45f, 0.5f, new Tone(PALE_LEAF, 0.4f, 0.3f, 0.8f, 1.04f, 0))
            .of(Matter.TURF, 0.75f, 0.8f, new Tone(EARTH, 0.6f, 0.5f, 0.85f, 1, 0.15f))
            .of(Matter.BLOSSOM, 0.7f, 0.8f, new Tone(GOLD_LEAF, 0.85f, 0.8f, 0.9f, 0.92f, 0.15f))
            .of(Matter.FIXED_LEAVES, 0.7f, 0.8f, new Tone(PALE_LEAF, 0.6f, 0.5f, 1, 1.15f, 0.2f))
            .of(Matter.LEAVES, 0.7f, 0.8f, new Tone(PALE_LEAF, 0.45f, 0.35f, 0.8f, 1.08f, 0.2f))
            .of(Matter.WEEDS, 0.45f, 0.6f, new Tone(PALE_LEAF, 0.45f, 0.35f, 0.75f, 1.02f, 0.2f))
            .of(Matter.YELLOW_FLOWERS, 0.45f, 0.4f, new Tone(GOLD_LEAF, 0.4f, 0.35f, 1, 1.05f, 0.1f))
            .of(Matter.PLANTS, 0.45f, 0.5f, new Tone(OLIVE, 0.4f, 0.28f, 0.82f, 0.98f, 0.15f))
            .of(Matter.ORE, 0.85f, 0.7f, new Tone(STONE, 0.72f, 0.08f, 1.08f, 1, 0.15f))
            .of(Matter.GOLD, 0.7f, 0.5f, new Tone(GILT, 0.55f, 0.55f, 0.9f, 0.96f, 0.25f))
            .of(Matter.GEM, 0.75f, 0.6f, new Tone(STEEL, 0.35f, 0.18f, 0.88f, 0.98f, 0.25f))
            .of(Matter.RED, 0.7f, 0.6f, new Tone(BLOOD, 0.5f, 0.4f, 0.9f, 0.98f, 0.2f))
            .of(Matter.COPPER, 0.7f, 0.6f, new Tone(EARTH, 0.35f, 0.25f, 0.78f, 0.95f, 0.2f))
            .of(Matter.METAL, 0.8f, 0.6f, new Tone(STEEL, 0.6f, 0.3f, 0.75f, 0.92f, 0.3f))
            .of(Matter.PALE_STONE, 0.8f, 0.6f, new Tone(SAND, 0.7f, 0.45f, 0.8f, 0.98f, 0.15f))
            .of(Matter.SAND, 0.55f, 0.55f, new Tone(SAND, 0.55f, 0.4f, 0.8f, 0.96f, 0.1f))
            .of(Matter.SOIL, 0.8f, 0.8f, new Tone(EARTH, 0.68f, 0.5f, 0.85f, 1, 0.15f))
            .of(Matter.SNOW, 0.4f, 0.35f, new Tone(new int[] { 0x3A4048, 0x6F7A84, 0xA7B0B4, 0xD6DAD4, 0xFBF8EC }, 0.55f, 0.3f, 0.8f, 1, 0.05f))
            .of(Matter.GLASS, 0.3f, 0, new Tone(GILT, 0.35f, 0.15f, 0.9f, 1, 0.1f))
            .of(Matter.BOARDS, 0.7f, 0.7f, new Tone(WOOD, 0.62f, 0.42f, 0.78f, 0.98f, 0.25f))
            .of(Matter.WOOD, 0.8f, 0.8f, new Tone(WOOD, 0.62f, 0.42f, 0.78f, 0.98f, 0.25f))
            .of(Matter.CLOTH, 0.45f, 0.5f, new Tone(BONE, 0.45f, 0.22f, 0.72f, 0.92f, 0.2f))
            .of(Matter.DARK_STONE, 0.9f, 0.6f, new Tone(SLATE, 0.62f, 0.4f, 0.82f, 1.02f, 0.2f))
            .of(Matter.STONE, 0.9f, 0.6f, new Tone(STONE, 0.74f, 0.42f, 0.8f, 1, 0.18f))
            .of(Matter.THING, 0.55f, 0.35f, new Tone(BONE, 0.45f, 0.2f, 0.85f, 0.97f, 0.22f))
            .of(Matter.CREATURE, 0.55f, 0.45f, new Tone(BONE, 0.45f, 0.42f, 0.62f, 0.9f, 0.25f));

    private EldenWorld() { }
}
