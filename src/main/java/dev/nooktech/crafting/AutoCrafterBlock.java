package dev.nooktech.crafting;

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
 * See {@link AutoCrafterBlockEntity}. On its lid a fixture plate of nine pockets, and over it, on a column at the back, the
 * arm whose ram comes down on the plate for each thing it makes (drawn by AutoCrafterRenderer, moving).
 */
public class AutoCrafterBlock extends TecMachineBlock {
    /** On its lower cabinet, its frame carried up under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    public AutoCrafterBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Its arm coming down on the pieces under it, while it works. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.AUTO_CRAFTER_RUN.get() : null;
    }

    /** Heard as each stroke lands on the plate (AutoCrafterBlockEntity#clientTick), never at a moment between. */
    @Override
    protected boolean soundsAtRandom(BlockState state, Level level, BlockPos pos) {
        return false;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AutoCrafterBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? createTickerHelper(type, TecBlockEntities.AUTO_CRAFTER.get(), AutoCrafterBlockEntity::clientTick)
                : createTickerHelper(type, TecBlockEntities.AUTO_CRAFTER.get(), AutoCrafterBlockEntity::serverTick);
    }
}
