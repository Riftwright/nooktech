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
 * See {@link BlockPlacerBlockEntity}. A framed cabinet whose front is a brass-lipped mouth with the ram's plate in it;
 * set down, its mouth is toward the player who set it, as a dispenser's is - it sets blocks where they stood.
 */
public class BlockPlacerBlock extends FrontMachineBlock {
    public BlockPlacerBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected Direction placedFacing(BlockPlaceContext context) {
        return context.getNearestLookingDirection().getOpposite();
    }

    /** Its ram pushing a block out, now and then while it sets them. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.BLOCK_PLACER_RUN.get() : null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockPlacerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.BLOCK_PLACER.get(), BlockPlacerBlockEntity::serverTick);
    }
}
