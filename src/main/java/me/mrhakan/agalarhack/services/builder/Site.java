package me.mrhakan.agalarhack.services.builder;

import com.mojang.serialization.Dynamic;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

/** A blueprint that has been given a place in the world, and what of it is there already. */
public final class Site {
    /** What a cell of the plan asks for: nothing at all, to be empty, a block to put down, or one that nobody can put down. */
    private enum Kind { ANYTHING, EMPTY, BLOCK, NOT_BY_HAND }

    /** How a cell compares with the plan. KEPT is in the way and stays: a chest, or bedrock. */
    public enum Cell { DONE, MISSING, WRONG, KEPT }

    public final String name;
    public final BlockPos origin;
    public final int width, height, length;
    private final BlockState[] palette;
    private final Kind[] kinds;
    private final int[] cells;
    private final Map<String, Integer> left;

    private Site(String name, BlockPos origin, int width, int height, int length, BlockState[] palette, Kind[] kinds, int[] cells, Map<String, Integer> left) {
        this.name = name; this.origin = origin; this.width = width; this.height = height; this.length = length;
        this.palette = palette; this.kinds = kinds; this.cells = cells; this.left = left;
    }

    public static Site of(String name, Blueprint print, BlockPos origin, Rotation turn) {
        int count = print.palette().size(), w = print.width(), l = print.length();
        BlockState[] palette = new BlockState[count];
        Kind[] kinds = new Kind[count];
        String[] names = new String[count];
        for (int i = 0; i < count; i++) {
            String said = print.palette().get(i) == null ? "minecraft:air" : print.palette().get(i);
            BlockState state = state(said, print.version());
            names[i] = said.replaceFirst("\\[.*", "");
            palette[i] = state == null ? Blocks.AIR.defaultBlockState() : state.rotate(turn);
            kinds[i] = state == null ? Kind.ANYTHING : kind(state);
        }
        boolean across = turn == Rotation.CLOCKWISE_90 || turn == Rotation.COUNTERCLOCKWISE_90;
        int width = across ? l : w, length = across ? w : l;
        int[] cells = new int[print.cells().length];
        Map<String, Integer> left = new LinkedHashMap<>();
        for (int y = 0, i = 0; y < print.height(); y++) for (int z = 0; z < l; z++) for (int x = 0; x < w; x++, i++) {
            int tx = switch (turn) { case NONE -> x; case CLOCKWISE_90 -> l - 1 - z; case CLOCKWISE_180 -> w - 1 - x; case COUNTERCLOCKWISE_90 -> z; };
            int tz = switch (turn) { case NONE -> z; case CLOCKWISE_90 -> x; case CLOCKWISE_180 -> l - 1 - z; case COUNTERCLOCKWISE_90 -> w - 1 - x; };
            int state = print.cells()[i];
            cells[(y * length + tz) * width + tx] = state;
            boolean half = kinds[state] == Kind.NOT_BY_HAND && comesAlong(palette[state]);
            if (!half && (kinds[state] == Kind.NOT_BY_HAND || kinds[state] == Kind.ANYTHING && !names[state].equals("minecraft:structure_void"))) left.merge(names[state], 1, Integer::sum);
        }
        return new Site(name, origin.immutable(), width, print.height(), length, palette, kinds, cells, left);
    }

    /** The state a file means, brought up to date first when the file is older than the game. Null when there is no such block. */
    static BlockState state(String said, int version) {
        CompoundTag tag = new CompoundTag();
        int bracket = said.indexOf('[');
        // Under both names it has had, so that the updates for either find it.
        String block = bracket < 0 ? said : said.substring(0, bracket);
        tag.putString("Name", block);
        tag.putString("id", block);
        if (bracket >= 0) {
            CompoundTag properties = new CompoundTag();
            for (String part : said.substring(bracket + 1, said.endsWith("]") ? said.length() - 1 : said.length()).split(",")) {
                int equals = part.indexOf('=');
                if (equals > 0) properties.putString(part.substring(0, equals).trim(), part.substring(equals + 1).trim());
            }
            tag.put("Properties", properties);
            tag.put("properties", properties.copy());
        }
        int now = SharedConstants.getCurrentVersion().dataVersion().version();
        if (version > 0 && version < now && DataFixers.getDataFixer().update(References.BLOCK_STATE, new Dynamic<>(NbtOps.INSTANCE, tag), version, now).getValue() instanceof CompoundTag fixed) tag = fixed;
        Identifier id = Identifier.tryParse(tag.getStringOr("id", ""));
        return id == null || !BuiltInRegistries.BLOCK.containsKey(id) ? null : NbtUtils.readBlockState(BuiltInRegistries.BLOCK, tag);
    }

    private static Kind kind(BlockState state) {
        if (state.is(Blocks.STRUCTURE_VOID)) return Kind.ANYTHING;
        if (state.isAir()) return Kind.EMPTY;
        return state.liquid() || comesAlong(state) || state.getBlock().asItem() == Items.AIR ? Kind.NOT_BY_HAND : Kind.BLOCK;
    }

    /** The other half of a door, a bed or a tall flower, which is there as soon as the first half is. */
    private static boolean comesAlong(BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                || state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD;
    }

    /** What is in the file and will not be built, by name: water, blocks without an item, blocks this version does not have. */
    public Map<String, Integer> left() { return left; }

    public int size() { return cells.length; }
    public BlockPos cell(int index) { return origin.offset(index % width, index / (width * length), index / width % length); }

    private int index(BlockPos pos) {
        int x = pos.getX() - origin.getX(), y = pos.getY() - origin.getY(), z = pos.getZ() - origin.getZ();
        return x < 0 || y < 0 || z < 0 || x >= width || y >= height || z >= length ? -1 : (y * length + z) * width + x;
    }

    public boolean contains(BlockPos pos) { return index(pos) >= 0; }

    /** The block that belongs here, or null where the plan has none that could be put down. */
    public BlockState wanted(BlockPos pos) {
        int index = index(pos);
        return index < 0 || kinds[cells[index]] != Kind.BLOCK ? null : palette[cells[index]];
    }

    /** Whether something belongs here and is here, so that nobody digs it up again on the way past. */
    public boolean built(ClientLevel level, BlockPos pos) { return wanted(pos) != null && compare(level, pos) == Cell.DONE; }

    public Cell compare(ClientLevel level, BlockPos pos) {
        int index = index(pos);
        if (index < 0 || kinds[cells[index]] == Kind.ANYTHING) return Cell.DONE;
        BlockState wanted = palette[cells[index]], there = level.getBlockState(pos);
        Kind kind = kinds[cells[index]];
        if (kind == Kind.BLOCK ? same(wanted, there) : there.canBeReplaced() || there.liquid() || kind == Kind.NOT_BY_HAND && there.getBlock() == wanted.getBlock()) return Cell.DONE;
        if (kind == Kind.BLOCK && (there.canBeReplaced() || half(wanted, there))) return Cell.MISSING;
        return there.hasBlockEntity() || there.getDestroySpeed(level, pos) < 0 ? Cell.KEPT : Cell.WRONG;
    }

    private static boolean same(BlockState wanted, BlockState there) { return Placing.matches(wanted, there) || soil(wanted.getBlock()) && soil(there.getBlock()); }

    /** Grass grows over dirt and dies under blocks, so which of them it is right now says nothing. */
    static boolean soil(Block block) { return block == Blocks.DIRT || block == Blocks.GRASS_BLOCK || block == Blocks.PODZOL || block == Blocks.MYCELIUM; }

    private static boolean half(BlockState wanted, BlockState there) {
        return wanted.getBlock() == there.getBlock() && wanted.hasProperty(BlockStateProperties.SLAB_TYPE) && wanted.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE;
    }

    /** The items a block can be put down with, best first, and the state each of them gives. */
    static List<Map.Entry<Item, BlockState>> ways(BlockState wanted) {
        List<Map.Entry<Item, BlockState>> ways = new ArrayList<>();
        ways.add(Map.entry(wanted.getBlock().asItem(), wanted));
        if (soil(wanted.getBlock()) && wanted.getBlock() != Blocks.DIRT) ways.add(Map.entry(Items.DIRT, Blocks.DIRT.defaultBlockState()));
        return ways;
    }

    /** What is still needed, in the order it will be, from one layer up. Two for a double slab. */
    public Map<Item, Integer> materials(ClientLevel level, int fromLayer) {
        Map<Item, Integer> needed = new LinkedHashMap<>();
        for (int i = Math.max(0, fromLayer) * width * length; i < cells.length; i++) {
            if (kinds[cells[i]] != Kind.BLOCK) continue;
            BlockPos pos = cell(i);
            Cell state = compare(level, pos);
            if (state != Cell.MISSING && state != Cell.WRONG) continue;
            BlockState wanted = palette[cells[i]];
            boolean two = wanted.hasProperty(BlockStateProperties.SLAB_TYPE) && wanted.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE && level.getBlockState(pos).getBlock() != wanted.getBlock();
            needed.merge(wanted.getBlock().asItem(), two ? 2 : 1, Integer::sum);
        }
        return needed;
    }
}
