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
 * lights while it has power, a plug socket on each side for the Storage Cable. It makes no sound (the user,
 * 2026-12-26, of its screen's hum: 「これも音要るか？」).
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
}
