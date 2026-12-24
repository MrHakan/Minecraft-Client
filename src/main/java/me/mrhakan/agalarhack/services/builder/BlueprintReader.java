package me.mrhakan.agalarhack.services.builder;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

/** Reads the three kinds of file builds are passed around in: Sponge's .schem, Litematica's .litematic, and the game's own .nbt. */
public final class BlueprintReader {
    private BlueprintReader() { }

    /** A file from somebody else may claim to unpack to anything. */
    private static final long MOST_MEMORY = 512L << 20;

    public static Blueprint read(Path file) throws IOException {
        CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.create(MOST_MEMORY));
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        try {
            if (name.endsWith(".litematic")) return litematica(root);
            if (name.endsWith(".nbt")) return structure(root);
            if (name.endsWith(".schem")) return sponge(root);
        } catch (IllegalArgumentException | IndexOutOfBoundsException broken) {
            throw new IOException("not a readable schematic: " + broken.getMessage(), broken);
        }
        throw new IOException("only .schem, .litematic and .nbt can be read");
    }

    /** Versions 2 and 3. The third puts everything one level further in. */
    static Blueprint sponge(CompoundTag root) {
        CompoundTag schematic = root.getCompound("Schematic").orElse(root), blocks = schematic.getCompound("Blocks").orElse(schematic);
        int width = schematic.getShortOr("Width", (short) 0) & 0xffff, height = schematic.getShortOr("Height", (short) 0) & 0xffff, length = schematic.getShortOr("Length", (short) 0) & 0xffff;
        CompoundTag names = blocks.getCompoundOrEmpty("Palette");
        String[] palette = new String[names.size()];
        for (String state : names.keySet()) palette[names.getIntOr(state, -1)] = state;
        byte[] data = blocks.getByteArray("Data").or(() -> blocks.getByteArray("BlockData")).orElseThrow(() -> new IllegalArgumentException("no blocks in it"));
        check(width, height, length);
        int[] cells = new int[width * height * length];
        int at = 0;
        for (int i = 0; i < cells.length; i++) {
            int value = 0, shift = 0;
            byte next;
            do { next = data[at++]; value |= (next & 0x7f) << shift; shift += 7; } while ((next & 0x80) != 0 && shift < 32);
            cells[i] = value;
        }
        return new Blueprint(width, height, length, Arrays.asList(palette), cells, schematic.getIntOr("DataVersion", 0));
    }

    /** All regions of it, put together where they belong. */
    static Blueprint litematica(CompoundTag root) {
        CompoundTag regions = root.getCompoundOrEmpty("Regions");
        if (regions.isEmpty()) throw new IllegalArgumentException("no regions in it");
        record Region(int x, int y, int z, int w, int h, int l, List<String> palette, long[] data) { }
        List<Region> all = new ArrayList<>();
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (String name : regions.keySet()) {
            CompoundTag region = regions.getCompoundOrEmpty(name), size = region.getCompoundOrEmpty("Size"), position = region.getCompoundOrEmpty("Position");
            // A negative size reaches back from the position rather than on from it.
            int w = size.getIntOr("x", 0), h = size.getIntOr("y", 0), l = size.getIntOr("z", 0);
            int x = position.getIntOr("x", 0) + (w < 0 ? w + 1 : 0), y = position.getIntOr("y", 0) + (h < 0 ? h + 1 : 0), z = position.getIntOr("z", 0) + (l < 0 ? l + 1 : 0);
            w = Math.abs(w); h = Math.abs(h); l = Math.abs(l);
            check(w, h, l);
            all.add(new Region(x, y, z, w, h, l, states(region.getListOrEmpty("BlockStatePalette")), region.getLongArray("BlockStates").orElseThrow(() -> new IllegalArgumentException("a region without blocks"))));
            x0 = Math.min(x0, x); y0 = Math.min(y0, y); z0 = Math.min(z0, z); x1 = Math.max(x1, x + w); y1 = Math.max(y1, y + h); z1 = Math.max(z1, z + l);
        }
        int width = x1 - x0, height = y1 - y0, length = z1 - z0;
        check(width, height, length);
        List<String> palette = new ArrayList<>(List.of("minecraft:air"));
        int[] cells = new int[width * height * length];
        for (Region region : all) {
            int first = palette.size(), bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(region.palette.size() - 1));
            palette.addAll(region.palette);
            for (int y = 0, i = 0; y < region.h; y++) for (int z = 0; z < region.l; z++) for (int x = 0; x < region.w; x++, i++) {
                int value = packed(region.data, i, bits);
                if (!region.palette.get(value).equals("minecraft:air")) cells[((y + region.y - y0) * length + z + region.z - z0) * width + x + region.x - x0] = first + value;
            }
        }
        return new Blueprint(width, height, length, palette, cells, root.getIntOr("MinecraftDataVersion", 0));
    }

    /** Values that run on from one long into the next, which the game itself has not done since 1.16. */
    static int packed(long[] data, int index, int bits) {
        long bit = (long) index * bits;
        int word = (int) (bit >> 6), from = (int) (bit & 63);
        long value = data[word] >>> from;
        if (from + bits > 64) value |= data[word + 1] << 64 - from;
        return (int) (value & (1L << bits) - 1);
    }

    static Blueprint structure(CompoundTag root) {
        ListTag size = root.getListOrEmpty("size"), blocks = root.getListOrEmpty("blocks");
        int width = size.getIntOr(0, 0), height = size.getIntOr(1, 0), length = size.getIntOr(2, 0);
        check(width, height, length);
        List<String> palette = new ArrayList<>(List.of("minecraft:air"));
        palette.addAll(states(root.getListOrEmpty("palette")));
        int[] cells = new int[width * height * length];
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompoundOrEmpty(i);
            ListTag pos = block.getListOrEmpty("pos");
            cells[(pos.getIntOr(1, 0) * length + pos.getIntOr(2, 0)) * width + pos.getIntOr(0, 0)] = 1 + block.getIntOr("state", 0);
        }
        return new Blueprint(width, height, length, palette, cells, root.getIntOr("DataVersion", 0));
    }

    /** A name and its properties the way a command would write it, the properties in order. */
    private static List<String> states(ListTag palette) {
        List<String> states = new ArrayList<>();
        for (int i = 0; i < palette.size(); i++) {
            // 26.4 writes these in lower case and calls the name an id.
            CompoundTag entry = palette.getCompoundOrEmpty(i), properties = entry.getCompound("properties").orElseGet(() -> entry.getCompoundOrEmpty("Properties"));
            var sorted = new TreeMap<String, String>();
            for (String property : properties.keySet()) sorted.put(property, properties.getStringOr(property, ""));
            StringBuilder state = new StringBuilder(entry.getStringOr("id", entry.getStringOr("Name", "minecraft:air")));
            if (!sorted.isEmpty()) {
                List<String> parts = new ArrayList<>();
                sorted.forEach((property, value) -> parts.add(property + "=" + value));
                state.append('[').append(String.join(",", parts)).append(']');
            }
            states.add(state.toString());
        }
        if (states.isEmpty()) throw new IllegalArgumentException("no palette in it");
        return states;
    }

    private static void check(int width, int height, int length) {
        if (width <= 0 || height <= 0 || length <= 0 || (long) width * height * length > Blueprint.MOST) throw new IllegalArgumentException(width + " by " + height + " by " + length + " blocks");
    }
}
