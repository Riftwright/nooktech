package dev.nooktech.drawing;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * See {@link WireDrawerBlockEntity}. On its lid its two capstans stand behind a guard of bars, the die block before them at
 * the front; the wire it is drawing is wound on the capstans in its own metal ({@link #WOUND}), and they turn while it works.
 */
public class WireDrawerBlock extends TecMachineBlock {
    /** On its lower cabinet, its frame carried up under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    /** The wire wound on its capstans: of what is in it to draw, or none - its drums bare while it is empty. */
    public static final EnumProperty<Wound> WOUND = EnumProperty.create("wound", Wound.class);

    public WireDrawerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(WOUND, Wound.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WOUND);
    }

    /** Its capstans hauling the wire through the die, now and then while it draws. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.WIRE_DRAWER_RUN.get() : null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WireDrawerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.WIRE_DRAWER.get(), WireDrawerBlockEntity::serverTick);
    }

    /**
     * What is wound on the capstans: copper wire, iron wire (steel's grey as iron's), or nothing. A drawing of a datapack's that makes neither
     * shows copper's colour, as most wire is drawn of a soft metal.
     */
    public enum Wound implements StringRepresentable {
        NONE, COPPER, IRON;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}
