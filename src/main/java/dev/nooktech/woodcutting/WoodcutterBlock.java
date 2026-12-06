package dev.nooktech.woodcutting;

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
 * See {@link WoodcutterBlockEntity}. A saw bench: its blade stands up through the table, under a guard. With a Loading
 * Arm on it, a steel hood closes over the table up to the arm (the user, 2026-11-23: the arm and its funnel stood in the
 * air over the low bench, and "how does it cut wood from there?"): its top a hopper's mouth the arm drops into, its front
 * open on the blade ({@link TecMachineBlock#ARMED}).
 */
public class WoodcutterBlock extends TecMachineBlock {
    public WoodcutterBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Its hood closed over the table under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    /** Its blade through wood, now and then while it cuts. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.WOODCUTTER_RUN.get() : null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WoodcutterBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.WOODCUTTER.get(), WoodcutterBlockEntity::serverTick);
    }
}
