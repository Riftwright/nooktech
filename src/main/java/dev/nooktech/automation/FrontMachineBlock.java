package dev.nooktech.automation;

import dev.nooktech.machine.TecMachineBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A machine that works on the block in front of it - the Block Breaker, the Block Placer - and so points all six ways, as
 * vanilla's dispenser and Nookworks' Motor do; Nookworks' Wrench turns it round them all.
 */
public abstract class FrontMachineBlock extends TecMachineBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    protected FrontMachineBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public EnumProperty<Direction> facing() {
        return FACING;
    }

    /** Which way it faces set down by {@code context}: the Breaker at the block it is set against, the Placer away from its player. */
    protected abstract Direction placedFacing(BlockPlaceContext context);

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, this.placedFacing(context));
    }
}
