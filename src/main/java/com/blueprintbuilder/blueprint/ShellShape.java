package com.blueprintbuilder.blueprint;

import net.minecraft.core.BlockPos;

import java.util.function.Consumer;

/**
 * A box of {@code sizeX * sizeY * sizeZ} of which only the outer layers are used: {@code wall} layers inward from the
 * four sides, {@code floor} layers up from the bottom and {@code ceiling} layers down from the top.
 * Cells are visited bottom to top (y), then z, then x; that order is the storage order of a {@link Blueprint}.
 */
public record ShellShape(int sizeX, int sizeY, int sizeZ, int wall, int floor, int ceiling) {

    public boolean isShell(int x, int y, int z) {
        return x < wall || x >= sizeX - wall
                || z < wall || z >= sizeZ - wall
                || y < floor || y >= sizeY - ceiling;
    }

    public int cellCount() {
        int innerX = Math.max(0, sizeX - 2 * wall);
        int innerZ = Math.max(0, sizeZ - 2 * wall);
        int innerY = Math.max(0, sizeY - floor - ceiling);
        return sizeX * sizeY * sizeZ - innerX * innerY * innerZ;
    }

    public void forEachCell(Consumer<BlockPos> action) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    if (isShell(x, y, z)) {
                        action.accept(pos.set(x, y, z).immutable());
                    }
                }
            }
        }
    }
}
