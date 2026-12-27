package me.mrhakan.agalarhack.skin;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import me.mrhakan.agalarhack.skin.Relief.Cut;
import me.mrhakan.agalarhack.skin.Relief.Grain;

/**
 * What a skin makes of the pictures of the world: blocks, things and creatures. For every picture of the game it says what
 * the thing is made of and in what colours it comes, by the first rule its name fits.
 */
final class WorldPaint {
    /** @param tone null to leave the picture out of it altogether */
    private record Rule(Pattern names, Grain grain, float depth, float rough, Tone tone) { }

    /** A picture that was painted. */
    record Painted(int[] pixels, int width, int height) { }

    private final List<Rule> rules = new ArrayList<>();
    /** What becomes of the colours of grass, leaves and water that a biome brings, and the leaves that have one colour everywhere. */
    final Tone grass, leaves, water;
    final int birch, spruce;

    WorldPaint(Tone grass, Tone leaves, Tone water, int birch, int spruce) {
        this.grass = grass; this.leaves = leaves; this.water = water; this.birch = birch; this.spruce = spruce;
        rule("^colormap/(foliage|dry_foliage)", Grain.SMOOTH, 0, 0, leaves);
        rule("^colormap/", Grain.SMOOTH, 0, 0, grass);
    }

    /** @param names a pattern for some of the path below {@code textures/}, without the ending */
    WorldPaint rule(String names, Grain grain, float depth, float rough, Tone tone) {
        rules.add(new Rule(Pattern.compile(names), grain, depth, rough, tone));
        return this;
    }

    /** Leaves these as they are. */
    WorldPaint leave(String names) { return rule(names, Grain.SMOOTH, 0, 0, null); }

    /** Whether there is anything to be done to this one. */
    boolean paints(String name) {
        for (Rule rule : rules) if (rule.names.matcher(name).find()) return rule.tone != null;
        return false;
    }

    /** @param name the path below {@code textures/}, without the ending. @return null when the picture stays as it is */
    Painted paint(String name, int[] pixels, int width, int height) {
        for (Rule rule : rules) {
            if (!rule.names.matcher(name).find()) continue;
            return rule.tone == null ? null : painted(rule, name, pixels, width, height);
        }
        return null;
    }

    private static Painted painted(Rule rule, String name, int[] pixels, int width, int height) {
        boolean block = name.startsWith("block/");
        int scale = !block && !name.startsWith("item/") ? width <= 64 ? 4 : width <= 128 ? 2 : 1 : width <= 16 ? 4 : width <= 32 ? 2 : 1;
        // What moves is a strip of square frames, and each of them is a picture of its own.
        int frame = (block || name.startsWith("item/")) && height > width && height % width == 0 ? width : height;
        boolean tiles = block && opaque(pixels, width, frame);
        Cut cut = new Cut(rule.grain, scale, rule.depth, rule.rough, tiles);
        int seed = name.hashCode();
        int[] out = new int[width * scale * height * scale];
        for (int top = 0; top < height; top += frame) {
            int[] part = new int[width * frame];
            for (int i = 0; i < part.length; i++) part[i] = rule.tone.of(pixels[top * width + i]);
            System.arraycopy(Relief.redraw(part, width, frame, cut, seed), 0, out, top * scale * width * scale, part.length * scale * scale);
        }
        return new Painted(out, width * scale, height * scale);
    }

    private static boolean opaque(int[] pixels, int width, int height) {
        for (int i = 0; i < width * height; i++) if (pixels[i] >>> 24 != 255) return false;
        return true;
    }
}
