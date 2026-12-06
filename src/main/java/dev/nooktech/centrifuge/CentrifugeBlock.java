package dev.nooktech.centrifuge;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * See {@link CentrifugeBlockEntity}. On its lower cabinet a steel bowl, and in it the rotor - a hub and four swing-out
 * buckets on their arms - drawn by CentrifugeRenderer, spinning up while it works and running down after. Its vegetable
 * oil goes out of its sides into a pipe or tank; a click with an empty bucket or bottle draws none (the rule of
 * 2026-11-08: nothing drawn by a click on a machine) but opens its screen, whose Liquid tab draws it.
 */
public class CentrifugeBlock extends TecMachineBlock {
    /** On its lower cabinet, its frame carried up under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    public CentrifugeBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Its rotor whirring at speed, now and then while it spins. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.CENTRIFUGE_RUN.get() : null;
    }

    /** A motor's whirr keeps its pitch, as Nookworks' Motor's does. */
    @Override
    protected boolean steadyPitch() {
        return true;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CentrifugeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? createTickerHelper(type, TecBlockEntities.CENTRIFUGE.get(), CentrifugeBlockEntity::clientTick)
                : createTickerHelper(type, TecBlockEntities.CENTRIFUGE.get(), CentrifugeBlockEntity::serverTick);
    }
}
