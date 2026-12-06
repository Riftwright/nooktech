package dev.nooktech.storage;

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
 * See {@link StorageTerminalBlockEntity}. A cabinet of Nookworks' dark steel, its front a screen in a brass bezel that
 * lights while it has power, a plug socket on each side for the Storage Cable.
 */
public class StorageTerminalBlock extends TecMachineBlock {
    public StorageTerminalBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageTerminalBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, TecBlockEntities.STORAGE_TERMINAL.get(), StorageTerminalBlockEntity::serverTick);
    }

    /** Its screen's faint hum, now and then, while it is powered and joined. */
    @Override
    public net.minecraft.sounds.@org.jspecify.annotations.Nullable SoundEvent workSound(
            net.minecraft.world.level.block.state.BlockState state) {
        return state.getValue(dev.nookworks.machine.MachineBlockEntity.RUNNING) ? dev.nooktech.registry.TecSounds.STORAGE_TERMINAL_RUN.get() : null;
    }
}
