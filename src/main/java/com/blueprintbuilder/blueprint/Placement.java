package com.blueprintbuilder.blueprint;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How a blueprint is turned before it is placed: optionally mirrored along X, then rotated around Y.
 * Positions are mapped so the transformed box again starts at (0, 0, 0); states use vanilla mirror/rotate so stairs,
 * logs, doors etc. face the right way.
 */
public record Placement(Rotation rotation, boolean mirrored) {
    public static final Placement NONE = new Placement(Rotation.NONE, false);

    public boolean swapsAxes() {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
    }

    /** Size along world X after transforming a box of {@code sizeX * sizeZ}. */
    public int width(int sizeX, int sizeZ) {
        return swapsAxes() ? sizeZ : sizeX;
    }

    /** Size along world Z after transforming a box of {@code sizeX * sizeZ}. */
    public int depth(int sizeX, int sizeZ) {
        return swapsAxes() ? sizeX : sizeZ;
    }

    public BlockPos transform(BlockPos local, int sizeX, int sizeZ) {
        int x = mirrored ? sizeX - 1 - local.getX() : local.getX();
        int z = local.getZ();
        return switch (rotation) {
            case NONE -> new BlockPos(x, local.getY(), z);
            case CLOCKWISE_90 -> new BlockPos(sizeZ - 1 - z, local.getY(), x);
            case CLOCKWISE_180 -> new BlockPos(sizeX - 1 - x, local.getY(), sizeZ - 1 - z);
            case COUNTERCLOCKWISE_90 -> new BlockPos(z, local.getY(), sizeX - 1 - x);
        };
    }

    @SuppressWarnings("deprecation")
    public BlockState transform(BlockState state) {
        if (mirrored) {
            state = state.mirror(Mirror.FRONT_BACK);
        }
        return state.rotate(rotation);
    }

    public Placement rotatedClockwise() {
        return new Placement(rotation.getRotated(Rotation.CLOCKWISE_90), mirrored);
    }

    public Placement toggledMirror() {
        return new Placement(rotation, !mirrored);
    }
}
