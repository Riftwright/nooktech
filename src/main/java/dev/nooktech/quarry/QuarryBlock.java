package dev.nooktech.quarry;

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
 * See {@link QuarryBlockEntity}. On its lower cabinet a drilling rig: two dark steel uprights carrying a brass crosshead,
 * its gearbox driving an auger down through a collar in the lid - the auger turning while it digs.
 */
public class QuarryBlock extends TecMachineBlock {
    public QuarryBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Its drill grinding, now and then while it digs. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.QUARRY_RUN.get() : null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new QuarryBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.QUARRY.get(), QuarryBlockEntity::serverTick);
    }
}
