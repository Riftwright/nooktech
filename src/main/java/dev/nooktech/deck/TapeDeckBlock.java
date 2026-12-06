package dev.nooktech.deck;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** See {@link TapeDeckBlockEntity}. Two reels on a lower cabinet, turning while it plays. */
public class TapeDeckBlock extends TecMachineBlock {
    public TapeDeckBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** It has no sound of its own at work: what is heard is the song. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TapeDeckBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.TAPE_DECK.get(), TapeDeckBlockEntity::serverTick);
    }
}
