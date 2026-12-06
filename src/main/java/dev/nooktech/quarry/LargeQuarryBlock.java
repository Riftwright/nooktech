package dev.nooktech.quarry;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * See {@link LargeQuarryBlockEntity}. A keeper, as the batteries are: what it dug and held for want of room goes in its
 * item when it is broken, so no explosion breaks it and a bare hand takes it up.
 */
public class LargeQuarryBlock extends TecMachineBlock {
    public LargeQuarryBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** The Quarry's drill grinding, now and then while it digs. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.QUARRY_RUN.get() : null;
    }

    /**
     * Broken by a creative player, whose breaking drops nothing by the loot table: while it holds what it dug, its item is
     * given all the same with all of it, as a shulker box with things in it is - else what it held was gone.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && player.preventsBlockDrops() && level.getBlockEntity(pos) instanceof LargeQuarryBlockEntity quarry
                && quarry.heldCount() > 0 && !dev.nooktech.machine.TecRecovery.recovering()) {
            ItemStack stack = new ItemStack(this);
            stack.applyComponents(quarry.collectComponents());
            ItemEntity dropped = new ItemEntity(server, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            dropped.setDefaultPickUpDelay();
            server.addFreshEntity(dropped);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeQuarryBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.LARGE_QUARRY.get(), LargeQuarryBlockEntity::serverTick);
    }
}
