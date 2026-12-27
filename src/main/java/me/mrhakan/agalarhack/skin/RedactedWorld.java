package me.mrhakan.agalarhack.skin;

/** The world of the REDACTED theme: a comic. Few colours, laid on flat, bone-white ground, foliage in faded purple, and ink around everything. */
final class RedactedWorld {
    private static final int INK = 0x0D0B11;
    private static final int[] GREY = { 0x18171C, 0x47464C, 0x85848A, 0xBDBCB8, 0xECEADF }, COAL = { 0x0C0B10, 0x232229, 0x3E3C46, 0x63606C, 0xA09CA6 }, BONE = { 0x3A3540, 0x8D8890, 0xC6C3B9, 0xDFDCCF, 0xF5F3E8 },
            PURPLE = { 0x140F1C, 0x3E3352, 0x74648C, 0xA698BC, 0xDCD4E6 }, PLUM = { 0x0E0B14, 0x2E2540, 0x54456A, 0x867698, 0xC8BCD2 }, CLAY = { 0x1B161F, 0x4C4450, 0x86798A, 0xB9AEB4, 0xE4DCD6 },
            RED = { 0x1C070C, 0x651822, 0xB83642, 0xDE686C, 0xF7C6BC }, YELLOW = { 0x1E1604, 0x7A5C06, 0xE4B40E, 0xF8D848, 0xFFF6C8 }, BLUE = { 0x061420, 0x0E4A66, 0x1E92B8, 0x46BFE0, 0xC8F0FA }, STEEL = { 0x101015, 0x3A3B44, 0x74767F, 0xB6B8BC, 0xF4F3EE };

    static final WorldPaint PAINT = new WorldPaint(new Tone(BONE, 1, 1, 0, 1.30f, 0), new Tone(PURPLE, 1, 1, 0, 1.25f, 0),
            new Tone(BLUE, 1, 1, 0, 1.35f, 0), 0xFFB9ACCB, 0xFF6E5E88)
            .of(Matter.PARTICLE, 0, 0, new Tone(BONE, 0.4f, 0.1f, 1.1f, 1, 0.1f))
            .of(Matter.PAINTING, 0, 0, new Tone(GREY, 0.7f, 0.35f, 1, 1, 0.3f))
            .of(Matter.WATER, 0, 0, new Tone(BONE, 0.6f, 0.6f, 0.4f, 1, 0.1f))
            .of(Matter.FIRE, 0, 0, new Tone(YELLOW, 0.5f, 0.45f, 1.1f, 1, 0.2f))
            .of(Matter.SOUL_FIRE, 0, 0, new Tone(BLUE, 0.6f, 0.6f, 1.1f, 1, 0.2f))
            .of(Matter.TURF_TOP, 0, 0, new Tone(BONE, 0.9f, 0.9f, 0.1f, 1.12f, 0))
            .of(Matter.TURF, 0, 0, new Tone(CLAY, 1, 0.95f, 0.2f, 1.05f, 0.1f))
            .of(Matter.BLOSSOM, 0, 0, new Tone(RED, 0.9f, 0.85f, 0.8f, 1, 0.2f))
            .of(Matter.FIXED_LEAVES, 0, 0, new Tone(BONE, 0.9f, 0.9f, 0.1f, 1.1f, 0.15f))
            .of(Matter.LEAVES, 0, 0, new Tone(BONE, 0.85f, 0.85f, 0.1f, 1.08f, 0.15f))
            .of(Matter.WEEDS, 0, 0, new Tone(BONE, 0.85f, 0.85f, 0.1f, 0.98f, 0.15f))
            .of(Matter.YELLOW_FLOWERS, 0, 0, new Tone(YELLOW, 0.7f, 0.8f, 1, 1.05f, 0.1f))
            .of(Matter.PLANTS, 0, 0, new Tone(PLUM, 0.7f, 0.25f, 1.05f, 1, 0.15f))
            .of(Matter.ORE, 0, 0, new Tone(GREY, 1, 0, 1.2f, 1, 0.1f))
            .of(Matter.GOLD, 0, 0, new Tone(YELLOW, 0.9f, 0.85f, 1.05f, 1, 0.1f))
            .of(Matter.GEM, 0, 0, new Tone(STEEL, 0.6f, 0.05f, 1.15f, 1, 0.2f))
            .of(Matter.RED, 0, 0, new Tone(RED, 0.9f, 0.85f, 1, 1.02f, 0.15f))
            .of(Matter.COPPER, 0, 0, new Tone(CLAY, 0.6f, 0.4f, 0.8f, 1, 0.2f))
            .of(Matter.METAL, 0, 0, new Tone(STEEL, 0.95f, 0.5f, 0.7f, 1, 0.2f))
            .of(Matter.PALE_STONE, 0, 0, new Tone(BONE, 1, 0.9f, 0.3f, 0.98f, 0.1f))
            .of(Matter.SAND, 0, 0, new Tone(BONE, 0.95f, 0.9f, 0.3f, 0.96f, 0.05f))
            .of(Matter.SOIL, 0, 0, new Tone(CLAY, 1, 0.95f, 0.2f, 1.05f, 0.1f))
            .of(Matter.SNOW, 0, 0, new Tone(new int[] { 0x55606C, 0x98A4AE, 0xC6CED2, 0xE4E8E6, 0xFCFBF6 }, 0.95f, 0.9f, 0.3f, 1, 0))
            .of(Matter.GLASS, 0, 0, new Tone(BLUE, 0.7f, 0.4f, 1, 1.05f, 0.1f))
            .of(Matter.BOARDS, 0, 0, new Tone(PLUM, 0.95f, 0.88f, 0.4f, 1.08f, 0.15f))
            .of(Matter.WOOD, 0, 0, new Tone(PLUM, 0.95f, 0.9f, 0.4f, 0.98f, 0.15f))
            .of(Matter.CLOTH, 0, 0, new Tone(BONE, 0.75f, 0.12f, 1.05f, 0.98f, 0.1f))
            .of(Matter.DARK_STONE, 0, 0, new Tone(COAL, 1, 0.9f, 0.3f, 1.05f, 0.1f))
            .of(Matter.STONE, 0, 0, new Tone(GREY, 1, 0.55f, 0.9f, 1, 0.15f))
            .of(Matter.THING, 0, 0, new Tone(GREY, 0.7f, 0.15f, 1.1f, 1.05f, 0.25f))
            .of(Matter.CREATURE, 0, 0, new Tone(GREY, 0.75f, 0.28f, 1, 1.02f, 0.3f))
            .finish(RedactedWorld::inked);

    private RedactedWorld() { }

    /** How many shades there are between black and white. A comic has a few and no more. */
    private static final int SHADES = 4;

    private static void inked(int[] pixels, int w, int h, Matter matter, boolean tiles, String name) {
        if (matter == Matter.PARTICLE || matter == Matter.WATER) return;
        int seed = name.hashCode(), size = Math.max(1, w / 64);
        boolean soft = matter == Matter.TURF_TOP || matter == Matter.SAND || matter == Matter.SNOW, thing = matter == Matter.THING || matter == Matter.CREATURE;
        // Not on what the ground is full of: the same strokes on every block are a pattern and no longer somebody's.
        boolean scratched = tiles && SCRATCHED.matcher(name).find(), alive = matter == Matter.CREATURE;
        float[] bright = new float[pixels.length];
        for (int i = 0; i < pixels.length; i++) bright[i] = pixels[i] >>> 24 == 0 ? -1 : Relief.bright(pixels[i]);
        int[] from = pixels.clone();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int at = y * w + x;
            if (bright[at] < 0) continue;
            float self = bright[at];
            // Laid on flat: every point goes to the nearest of a few shades and keeps its colour.
            float wanted = (Math.round(self * SHADES + 0.12f * Relief.noise(x, y, w, h, 6, seed + 80)) + 0.15f) / (SHADES + 0.15f);
            int colour = self < 0.02f ? from[at] : Pigment.lit(from[at], Math.clamp(wanted / self, 0.6f, 1.7f));
            // Where one shape ends and another begins, a line. Heavier around things than within the ground.
            int right = y * w + Math.min(w - 1, x + size), below = Math.min(h - 1, y + size) * w + x;
            float edge = Math.max(bright[right] < 0 ? thing ? 1 : 0 : Math.abs(self - bright[right]), bright[below] < 0 ? thing ? 1 : 0 : Math.abs(self - bright[below]));
            float line = Pigment.step(edge, alive ? 0.15f : soft ? 0.16f : 0.075f, alive || soft ? 0.30f : 0.16f) * (soft ? 0.45f : 0.85f);
            if (thing) for (int side = 0; side < 4 && line < 1; side++) {
                int nx = x + (side == 0 ? size : side == 1 ? -size : 0), ny = y + (side == 2 ? size : side == 3 ? -size : 0);
                if (matter == Matter.THING && (nx < 0 || ny < 0 || nx >= w || ny >= h || bright[ny * w + nx] < 0)) line = 1;
            }
            // Blocks have their edges drawn in, by hand: the line is there, only not everywhere equally thick.
            if (tiles) {
                float wobble = 0.8f + 0.9f * (0.5f + 0.5f * Relief.noise(x, y, w, h, 13, seed + 81));
                if (x < wobble * size || y < wobble * size) line = Math.max(line, soft ? 0.38f : 0.9f);
                if (scratched) line = Math.max(line, marks(x, y, w, h, seed) * 0.8f);
            }
            // The darkest there is, apart from black, is made of dots.
            if (!soft && !alive && self < 0.30f && self > 0.05f && Math.hypot((x % (4 * size)) - 1.5 * size, (y % (4 * size)) - 1.5 * size) < 1.3 * size) line = Math.max(line, 0.7f);
            pixels[at] = Pigment.mix(colour, INK, line);
        }
    }

    private static final java.util.regex.Pattern SCRATCHED = java.util.regex.Pattern.compile("cracked|cobble|chiseled|andesite|tuff|deepslate|iron_block|furnace");

    /** A few short strokes, as somebody left them who was counting days. */
    private static float marks(int x, int y, int w, int h, int seed) {
        float[] near = Relief.strewn(x, y, w, h, 32, seed + 82);
        if ((int) near[2] % 4 != 0) return 0;
        float far = near[0] * 32;
        return far < 7 && Math.floorMod(x * 2 + y / 3, 7) == 0 ? 1 : 0;
    }
}
