package dev.nooktech.fishing;

import org.jspecify.annotations.Nullable;

import dev.nooktech.enchanting.EnchantmentExtractorBlock;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;

/**
 * See {@link FishingMachineBlockEntity}. Set down, it faces whoever set it, as every machine does: its screen and lamp to
 * them, its rod at the back - so one set at the water's edge by a player on the shore fishes the water behind it.
 */
public class FishingMachineBlock extends TecMachineBlock {
    /**
     * Whether a rod stands in its socket: the rod, its line and the bobber are drawn only then, so a machine with none
     * (or whose rod has worn out) shows it from outside.
     */
    public static final BooleanProperty ROD = BooleanProperty.create("rod");
    /** How far its line hangs: {@link #LINE_SHORT} over no water, down to the water's top at the machine's own level, or
     * at the level below. */
    public static final IntegerProperty LINE = IntegerProperty.create("line", 0, 2);
    public static final int LINE_SHORT = 0;
    public static final int LINE_LEVEL = 1;
    public static final int LINE_BELOW = 2;

    public FishingMachineBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(ROD, false).setValue(LINE, LINE_SHORT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROD, LINE);
    }

    /** Its reel clicking now and then while it fishes. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.FISHING_MACHINE_RUN.get() : null;
    }

    /**
     * While it fishes with its line in the water, now and then a ripple round its bobber, as vanilla's wake round a
     * player's - a bobber sitting dead still between catches looked switched off. Where tools/gen_models.py floats it
     * (the water's top, 14.2 pixels up its block, at the machine's level or the one below), behind it; the client's alone.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        int line = state.getValue(LINE);
        if (!state.getValue(MachineBlockEntity.RUNNING) || !state.getValue(ROD) || line == LINE_SHORT || random.nextInt(14) != 0) {
            return;
        }
        double water = line == LINE_LEVEL ? 14.2 : 14.2 - 16;
        Vec3 ripple = EnchantmentExtractorBlock.at(pos, front(state),
                new Vec3(8 + (random.nextDouble() - 0.5) * 3, water + 0.2, -6.4 + (random.nextDouble() - 0.5) * 3));
        level.addParticle(ParticleTypes.FISHING, ripple.x, ripple.y, ripple.z, 0.0, 0.0, 0.0);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FishingMachineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, TecBlockEntities.FISHING_MACHINE.get(), FishingMachineBlockEntity::serverTick);
    }
}
