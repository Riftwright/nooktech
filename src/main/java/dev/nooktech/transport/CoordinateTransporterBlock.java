package dev.nooktech.transport;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * See {@link CoordinateTransporterBlockEntity}. A machine cabinet with a warp lens in its front: a click opens its screen;
 * Nookworks' Wrench, sneaking, starts and ends the setting of its coordinates by clicking block faces
 * ({@link TransporterLinking}). Set down, it faces away from its setter, its first coordinate just before its front.
 */
public class CoordinateTransporterBlock extends TecMachineBlock {
    public CoordinateTransporterBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /**
     * Set down facing away from the one who sets it, not toward them as a furnace: what it sends goes on the way they look
     * (the user, 2026-12-11: 「普通前側に転送したいと思うから、前向いてほしい」).
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(FACING, context.getHorizontalDirection());
    }

    /**
     * One set down gets its first coordinate, the cell just before its front
     * ({@link CoordinateTransporterBlockEntity#setFirstCoordinate}) - a Wrench's recovered one too, whose item keeps its
     * power and liquid but not its coordinates; one set down from a stack that keeps its block's data (a creative copy
     * with it) keeps its own.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && !stack.has(DataComponents.BLOCK_ENTITY_DATA)
                && level.getBlockEntity(pos) instanceof CoordinateTransporterBlockEntity transporter) {
            transporter.setFirstCoordinate();
        }
    }

    /** A low hum now and then while it sends (a prototype's: vanilla's beacon, till a sound of its own is made). */
    @Override
    public net.minecraft.sounds.@Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(dev.nookworks.machine.MachineBlockEntity.RUNNING) ? net.minecraft.sounds.SoundEvents.BEACON_AMBIENT : null;
    }

    @Override
    protected boolean steadyPitch() {
        return true;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoordinateTransporterBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, TecBlockEntities.COORDINATE_TRANSPORTER.get(), CoordinateTransporterBlockEntity::serverTick);
    }
}
