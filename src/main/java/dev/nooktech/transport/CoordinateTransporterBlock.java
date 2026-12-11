package dev.nooktech.transport;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * See {@link CoordinateTransporterBlockEntity}. A machine cabinet with a warp lens in its front: a click opens its screen;
 * Nookworks' Wrench, sneaking, starts and ends the setting of its coordinates by clicking block faces
 * ({@link TransporterLinking}).
 */
public class CoordinateTransporterBlock extends TecMachineBlock {
    public CoordinateTransporterBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** A low hum now and then while it sends (a prototype's: vanilla's beacon, till a sound of its own is made). */
    @Override
    public net.minecraft.sounds.@Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(dev.nookworks.machine.MachineBlockEntity.RUNNING) ? net.minecraft.sounds.SoundEvents.BEACON_AMBIENT : null;
    }

    @Override
    protected boolean steadyPitch() {
        return true;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoordinateTransporterBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, TecBlockEntities.COORDINATE_TRANSPORTER.get(), CoordinateTransporterBlockEntity::serverTick);
    }
}
