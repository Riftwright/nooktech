package dev.nooktech.automation;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * See {@link BlockBreakerBlockEntity}. A framed cabinet whose front carries a hardened cutter head in a brass collar; set
 * down, its front is to the block it was set against, as Nookworks' Motor's shaft is.
 */
public class BlockBreakerBlock extends FrontMachineBlock {
    public BlockBreakerBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected Direction placedFacing(BlockPlaceContext context) {
        return context.getClickedFace().getOpposite();
    }

    /** Its cutter biting, now and then while it breaks. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.BLOCK_BREAKER_RUN.get() : null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockBreakerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.BLOCK_BREAKER.get(), BlockBreakerBlockEntity::serverTick);
    }
}
