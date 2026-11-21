package com.blueprintbuilder.blueprint;

import com.blueprintbuilder.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

import javax.annotation.Nullable;

/** Rules for which blocks are captured, what they cost and where their second half goes. */
public final class BlockRules {
    private BlockRules() {
    }

    /**
     * The state stored in a blueprint for a block found in the world: air for things that can't be built from an
     * item (fluids, fire, portals) and for the "second half" of two-block blocks (placed together with the first).
     */
    public static BlockState normalizeForCapture(BlockState state) {
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        if (state.isAir() || state.getBlock() instanceof LiquidBlock || state.getBlock().asItem() == Items.AIR) {
            return air;
        }
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            return air;
        }
        if (state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) {
            return air;
        }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            state = state.setValue(BlockStateProperties.WATERLOGGED, false);
        }
        return state;
    }

    public static Item item(BlockState state) {
        return state.getBlock().asItem();
    }

    /** How many items one placement of this state uses. */
    public static int cost(BlockState state) {
        if (state.hasProperty(BlockStateProperties.SLAB_TYPE) && state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE) {
            return 2;
        }
        if (state.hasProperty(BlockStateProperties.CANDLES)) {
            return state.getValue(BlockStateProperties.CANDLES);
        }
        if (state.hasProperty(BlockStateProperties.PICKLES)) {
            return state.getValue(BlockStateProperties.PICKLES);
        }
        if (state.hasProperty(BlockStateProperties.EGGS)) {
            return state.getValue(BlockStateProperties.EGGS);
        }
        if (state.hasProperty(BlockStateProperties.LAYERS)) {
            return state.getValue(BlockStateProperties.LAYERS);
        }
        return 1;
    }

    /** Position of the second half of a two-block block (door, tall flower, bed), or null. */
    @Nullable
    public static BlockPos partnerPos(BlockPos pos, BlockState state) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return pos.above();
        }
        if (state.hasProperty(BlockStateProperties.BED_PART)) {
            Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return pos.relative(facing);
        }
        return null;
    }

    /** State of the second half that belongs to {@code state}; only valid when {@link #partnerPos} is not null. */
    public static BlockState partnerState(BlockState state) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        }
        return state.setValue(BlockStateProperties.BED_PART, BedPart.HEAD);
    }

    /** The builder may place a block here: air, or a block in the {@code blueprintbuilder:free_to_replace} tag. */
    public static boolean isFree(BlockState current) {
        return current.isAir() || current.is(ModRegistry.FREE_TO_REPLACE);
    }
}
