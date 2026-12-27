package me.mrhakan.agalarhack.skin;

import java.util.EnumMap;
import java.util.Map;
import me.mrhakan.agalarhack.skin.Relief.Cut;

/**
 * What a skin makes of the pictures of the world: blocks, things and creatures. For everything the game's pictures show it says
 * in what colours it comes and how rough it is.
 */
final class WorldPaint {
    private record Look(float depth, float rough, Tone tone) { }

    /** A picture that was painted. */
    record Painted(int[] pixels, int width, int height) { }

    /** What a skin does to a picture when it is otherwise done: rust, lines of ink, light. One frame, and it may change it in place. */
    interface Finish { void over(int[] pixels, int width, int height, Matter matter, boolean tiles, String name); }

    private final Map<Matter, Look> looks = new EnumMap<>(Matter.class);
    private Finish finish = (pixels, width, height, matter, tiles, name) -> { };
    /** What becomes of the colours of grass, leaves and water that a biome brings, and the leaves that have one colour everywhere. */
    final Tone grass, leaves, water;
    final int birch, spruce;

    WorldPaint(Tone grass, Tone leaves, Tone water, int birch, int spruce) { this.grass = grass; this.leaves = leaves; this.water = water; this.birch = birch; this.spruce = spruce; }

    /** @param depth how much the light makes of what stands out, @param rough how much grain there is, both about 0 to 1 */
    WorldPaint of(Matter matter, float depth, float rough, Tone tone) { looks.put(matter, new Look(depth, rough, tone)); return this; }

    WorldPaint finish(Finish finish) { this.finish = finish; return this; }

    /** Everything there is and this has no look for. */
    java.util.List<Matter> forgotten() { return java.util.Arrays.stream(Matter.values()).filter(matter -> matter != Matter.LEFT && !looks.containsKey(matter)).toList(); }

    /** Whether there is anything to be done to this one. */
    boolean paints(String name) { return name.startsWith("colormap/") || looks.containsKey(Matter.of(name)); }

    /** @param name the path below {@code textures/}, without the ending. @return null when the picture stays as it is */
    Painted paint(String name, int[] pixels, int width, int height) {
        if (name.startsWith("colormap/")) {
            Tone tone = name.contains("foliage") ? leaves : grass;
            return new Painted(java.util.Arrays.stream(pixels).map(tone::of).toArray(), width, height);
        }
        Matter matter = Matter.of(name);
        Look look = matter == null ? null : looks.get(matter);
        return look == null ? null : painted(matter, look, name, pixels, width, height);
    }

    private Painted painted(Matter matter, Look look, String name, int[] pixels, int width, int height) {
        boolean block = name.startsWith("block/");
        int scale = !block && !name.startsWith("item/") ? width <= 64 ? 4 : width <= 128 ? 2 : 1 : width <= 16 ? 4 : width <= 32 ? 2 : 1;
        // What moves is a strip of square frames, and each of them is a picture of its own.
        int frame = (block || name.startsWith("item/")) && height > width && height % width == 0 ? width : height;
        boolean tiles = block && opaque(pixels, width, frame);
        Cut cut = new Cut(matter.grain, scale, look.depth, look.rough, tiles);
        int seed = name.hashCode();
        int[] out = new int[width * scale * height * scale];
        for (int top = 0; top < height; top += frame) {
            int[] part = new int[width * frame];
            for (int i = 0; i < part.length; i++) part[i] = look.tone.of(pixels[top * width + i]);
            int[] made = Relief.redraw(part, width, frame, cut, seed);
            finish.over(made, width * scale, frame * scale, matter, tiles, name);
            System.arraycopy(made, 0, out, top * scale * width * scale, made.length);
        }
        return new Painted(out, width * scale, height * scale);
    }

    private static boolean opaque(int[] pixels, int width, int height) {
        for (int i = 0; i < width * height; i++) if (pixels[i] >>> 24 != 255) return false;
        return true;
    }
}
