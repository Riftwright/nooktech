package dev.nooktech.chunk;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * See {@link ChunkLoaderBlockEntity}. On its lower cabinet a survey table: a plate etched with the chunks round it, and
 * standing in its middle the anchor - a crystal in a brass cage - that glows while it keeps them.
 */
public class ChunkLoaderBlock extends TecMachineBlock {
    public ChunkLoaderBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Its anchor's low hum, now and then while it keeps chunks. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.CHUNK_LOADER_RUN.get() : null;
    }

    @Override
    protected boolean steadyPitch() {
        return true;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChunkLoaderBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.CHUNK_LOADER.get(), ChunkLoaderBlockEntity::serverTick);
    }
}
