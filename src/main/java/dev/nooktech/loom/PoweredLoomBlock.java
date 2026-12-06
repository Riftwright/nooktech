package dev.nooktech.loom;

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

/** See {@link PoweredLoomBlockEntity}. A small loom's frame on a lower cabinet, its shuttle flying while it weaves. */
public class PoweredLoomBlock extends TecMachineBlock {
    /** On its lower cabinet, its frame carried up under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    public PoweredLoomBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Its shuttle and reed, now and then while it weaves. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.POWERED_LOOM_RUN.get() : null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PoweredLoomBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.POWERED_LOOM.get(), PoweredLoomBlockEntity::serverTick);
    }
}
