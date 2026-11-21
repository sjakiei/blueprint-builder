package com.blueprintbuilder.blueprint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The captured shell of a room.
 * <p>
 * Only the cells of the shell are stored (see {@link ShellShape}), in its canonical order, as indices into a palette of
 * block states. Palette index 0 is always air. The indices are bit-packed like vanilla chunk sections, so a 64x64x64
 * shell of 1 thick is roughly 24k cells and a few dozen KB of NBT.
 */
public final class Blueprint {
    private static final int FORMAT = 1;

    private final String name;
    private final ShellShape shape;
    private final List<BlockState> palette;
    private final int[] cells;
    private final int blockCount;

    private Blueprint(String name, ShellShape shape, List<BlockState> palette, int[] cells) {
        this.name = name;
        this.shape = shape;
        this.palette = palette;
        this.cells = cells;
        int count = 0;
        for (int cell : cells) {
            if (cell != 0) {
                count++;
            }
        }
        this.blockCount = count;
    }

    /** Builds a blueprint by asking {@code stateAt} for the state of every shell cell (relative position). */
    public static Blueprint capture(String name, ShellShape shape, Function<BlockPos, BlockState> stateAt) {
        List<BlockState> palette = new ArrayList<>();
        palette.add(Blocks.AIR.defaultBlockState());
        java.util.Map<BlockState, Integer> index = new java.util.HashMap<>();
        index.put(palette.get(0), 0);

        int[] cells = new int[shape.cellCount()];
        int[] i = {0};
        shape.forEachCell(pos -> {
            BlockState state = stateAt.apply(pos);
            cells[i[0]++] = index.computeIfAbsent(state, s -> {
                palette.add(s);
                return palette.size() - 1;
            });
        });
        return new Blueprint(name, shape, palette, cells);
    }

    public String name() {
        return name;
    }

    public ShellShape shape() {
        return shape;
    }

    public int blockCount() {
        return blockCount;
    }

    /** Calls {@code action} for every non-air cell with its relative position and state, in canonical order. */
    public void forEachBlock(java.util.function.BiConsumer<BlockPos, BlockState> action) {
        int[] i = {0};
        shape.forEachCell(pos -> {
            int cell = cells[i[0]++];
            if (cell != 0) {
                action.accept(pos, palette.get(cell));
            }
        });
    }

    // --- NBT ---------------------------------------------------------------------------------------------------

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Format", FORMAT);
        tag.putString("Name", name);
        tag.putIntArray("Size", new int[]{shape.sizeX(), shape.sizeY(), shape.sizeZ()});
        tag.putIntArray("Shell", new int[]{shape.wall(), shape.floor(), shape.ceiling()});
        tag.putInt("Blocks", blockCount);

        ListTag paletteTag = new ListTag();
        for (BlockState state : palette) {
            paletteTag.add(NbtUtils.writeBlockState(state));
        }
        tag.put("Palette", paletteTag);

        int bits = bitsFor(palette.size());
        SimpleBitStorage storage = new SimpleBitStorage(bits, cells.length);
        for (int c = 0; c < cells.length; c++) {
            storage.set(c, cells[c]);
        }
        tag.putInt("Bits", bits);
        tag.putLongArray("Data", storage.getRaw());
        return tag;
    }

    /** Returns null if the tag is missing or broken. Blocks from removed mods become air. */
    public static Blueprint load(CompoundTag tag) {
        if (tag == null || !tag.contains("Palette", Tag.TAG_LIST)) {
            return null;
        }
        try {
            int[] size = tag.getIntArray("Size");
            int[] shell = tag.getIntArray("Shell");
            ShellShape shape = new ShellShape(size[0], size[1], size[2], shell[0], shell[1], shell[2]);

            ListTag paletteTag = tag.getList("Palette", Tag.TAG_COMPOUND);
            List<BlockState> palette = new ArrayList<>(paletteTag.size());
            for (int p = 0; p < paletteTag.size(); p++) {
                palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), paletteTag.getCompound(p)));
            }

            int cellCount = shape.cellCount();
            SimpleBitStorage storage = new SimpleBitStorage(tag.getInt("Bits"), cellCount, tag.getLongArray("Data"));
            int[] cells = new int[cellCount];
            for (int c = 0; c < cellCount; c++) {
                int value = storage.get(c);
                cells[c] = value < palette.size() ? value : 0;
            }
            return new Blueprint(tag.getString("Name"), shape, palette, cells);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static int bitsFor(int paletteSize) {
        return Math.max(1, Mth.ceillog2(paletteSize));
    }
}
