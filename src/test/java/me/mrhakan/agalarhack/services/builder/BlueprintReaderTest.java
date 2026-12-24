package me.mrhakan.agalarhack.services.builder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class BlueprintReaderTest {
    @TempDir Path folder;

    private Blueprint written(String name, CompoundTag root) throws IOException {
        Path file = folder.resolve(name);
        NbtIo.writeCompressed(root, file);
        return BlueprintReader.read(file);
    }

    private static CompoundTag state(String name, String... properties) {
        CompoundTag state = new CompoundTag(), all = new CompoundTag();
        state.putString("Name", name);
        for (int i = 0; i < properties.length; i += 2) all.putString(properties[i], properties[i + 1]);
        if (properties.length > 0) state.put("Properties", all);
        return state;
    }

    private static CompoundTag xyz(int x, int y, int z) { CompoundTag tag = new CompoundTag(); tag.putInt("x", x); tag.putInt("y", y); tag.putInt("z", z); return tag; }
    private static ListTag list(int... values) { ListTag list = new ListTag(); for (int value : values) list.add(IntTag.valueOf(value)); return list; }

    private static CompoundTag sponge(boolean third) {
        CompoundTag schematic = new CompoundTag(), palette = new CompoundTag();
        schematic.putInt("Version", third ? 3 : 2);
        schematic.putShort("Width", (short) 2); schematic.putShort("Height", (short) 1); schematic.putShort("Length", (short) 2);
        palette.putInt("minecraft:air", 0); palette.putInt("minecraft:stone", 1); palette.putInt("minecraft:oak_log[axis=x]", 130);
        for (int i = 2; i < 130; i++) palette.putInt("minecraft:filler" + i, i);
        // 130 takes two bytes: 0x82 and then 0x01.
        byte[] data = { 1, (byte) 0x82, 1, 0, 1 };
        if (!third) { schematic.put("Palette", palette); schematic.putByteArray("BlockData", data); return schematic; }
        CompoundTag blocks = new CompoundTag(), root = new CompoundTag();
        blocks.put("Palette", palette); blocks.putByteArray("Data", data);
        schematic.put("Blocks", blocks);
        root.put("Schematic", schematic);
        return root;
    }

    @Test void bothVersionsOfSponge() throws IOException {
        for (boolean third : new boolean[] { false, true }) {
            Blueprint print = written("a.schem", sponge(third));
            assertEquals("minecraft:stone", print.at(0, 0, 0));
            assertEquals("minecraft:oak_log[axis=x]", print.at(1, 0, 0));
            assertEquals("minecraft:air", print.at(0, 0, 1));
            assertEquals("minecraft:stone", print.at(1, 0, 1));
        }
    }

    @Test void litematicaRegionsThatReachBackwards() throws IOException {
        CompoundTag root = new CompoundTag(), regions = new CompoundTag(), one = new CompoundTag(), two = new CompoundTag();
        ListTag palette = new ListTag();
        palette.add(state("minecraft:air")); palette.add(state("minecraft:stone")); palette.add(state("minecraft:oak_stairs", "half", "bottom", "facing", "east"));
        // Three states in two bits each: stone, stairs, air.
        one.put("Position", xyz(0, 0, 0)); one.put("Size", xyz(3, 1, 1)); one.put("BlockStatePalette", palette); one.putLongArray("BlockStates", new long[] { 1 | 2 << 2 });
        two.put("Position", xyz(0, 2, 0)); two.put("Size", xyz(1, -2, 1)); two.put("BlockStatePalette", palette.copy()); two.putLongArray("BlockStates", new long[] { 1 | 1 << 2 });
        regions.put("floor", one); regions.put("post", two);
        root.put("Regions", regions);
        Blueprint print = written("b.litematic", root);
        assertEquals(3, print.width()); assertEquals(3, print.height()); assertEquals(1, print.length());
        assertEquals("minecraft:oak_stairs[facing=east,half=bottom]", print.at(1, 0, 0));
        assertEquals("minecraft:air", print.at(2, 0, 0));
        assertEquals("minecraft:stone", print.at(0, 1, 0));
        assertEquals("minecraft:stone", print.at(0, 2, 0));
    }

    @Test void valuesThatRunOnIntoTheNextLong() {
        long[] data = new long[3];
        int bits = 5;
        for (int i = 0; i < 38; i++) {
            long value = (i * 7 + 3) & 31;
            int bit = i * bits;
            data[bit >> 6] |= value << (bit & 63);
            if ((bit & 63) + bits > 64) data[(bit >> 6) + 1] |= value >>> 64 - (bit & 63);
        }
        for (int i = 0; i < 38; i++) assertEquals((i * 7 + 3) & 31, BlueprintReader.packed(data, i, bits), "value " + i);
    }

    @Test void theGamesOwnFormat() throws IOException {
        CompoundTag root = new CompoundTag(), block = new CompoundTag();
        ListTag palette = new ListTag(), blocks = new ListTag();
        palette.add(state("minecraft:gold_block"));
        block.put("pos", list(1, 2, 3)); block.putInt("state", 0);
        blocks.add(block);
        root.put("size", list(2, 3, 4)); root.put("palette", palette); root.put("blocks", blocks);
        Blueprint print = written("c.nbt", root);
        assertEquals("minecraft:gold_block", print.at(1, 2, 3));
        assertEquals("minecraft:air", print.at(0, 0, 0));
    }

    @Test void theNamesTheGameUsesNow() throws IOException {
        CompoundTag root = new CompoundTag(), log = new CompoundTag(), axis = new CompoundTag(), block = new CompoundTag();
        ListTag palette = new ListTag(), blocks = new ListTag();
        axis.putString("axis", "x");
        log.putString("id", "minecraft:oak_log"); log.put("properties", axis);
        palette.add(log);
        block.put("pos", list(0, 0, 0)); block.putInt("state", 0);
        blocks.add(block);
        root.put("size", list(1, 1, 1)); root.put("palette", palette); root.put("blocks", blocks); root.putInt("DataVersion", 5141);
        Blueprint print = written("d.nbt", root);
        assertEquals("minecraft:oak_log[axis=x]", print.at(0, 0, 0));
        assertEquals(5141, print.version());
    }

    @Test void whatIsBrokenIsRefusedAndNotGuessedAt() throws IOException {
        CompoundTag huge = sponge(false);
        huge.putShort("Width", (short) -1); huge.putShort("Height", (short) -1); huge.putShort("Length", (short) -1);
        assertThrows(IOException.class, () -> written("huge.schem", huge));
        CompoundTag cut = sponge(false);
        cut.putByteArray("BlockData", new byte[] { 1 });
        assertThrows(IOException.class, () -> written("cut.schem", cut));
        assertThrows(IOException.class, () -> written("empty.litematic", new CompoundTag()));
        assertThrows(IOException.class, () -> written("what.txt", sponge(false)));
        Files.writeString(folder.resolve("text.schem"), "not one of these");
        assertThrows(IOException.class, () -> BlueprintReader.read(folder.resolve("text.schem")));
    }
}
