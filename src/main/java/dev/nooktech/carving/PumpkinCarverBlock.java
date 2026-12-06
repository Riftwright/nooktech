package dev.nooktech.carving;

import org.jspecify.annotations.Nullable;

import dev.nooktech.enchanting.EnchantmentExtractorBlock;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;

/**
 * See {@link PumpkinCarverBlockEntity}. On its lid a turntable before its knife; a pumpkin stands on the table while one
 * is in ({@link #LOADED}), drawn turning and carved by PumpkinCarverRenderer. While it carves, seeds and bits of the
 * pumpkin's flesh fly now and then from where the knife works.
 */
public class PumpkinCarverBlock extends TecMachineBlock {
    /** On its lower cabinet, its frame carried up under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    /** A pumpkin on its table: one waits in its input. */
    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");

    public PumpkinCarverBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(LOADED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LOADED);
    }

    /**
     * While it carves, now and then a seed, or a bit of the pumpkin, flies off the back of the pumpkin where the knife
     * cuts - up and out to a side, falling back onto the lid. The client's alone, from its block state.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (!state.getValue(MachineBlockEntity.RUNNING) || !state.getValue(LOADED) || random.nextInt(3) != 0) {
            return;
        }
        // the pumpkin's back, where the knife at the back of the lid cuts (the model's north)
        Vec3 at = EnchantmentExtractorBlock.at(pos, front(state), new Vec3(7 + random.nextDouble() * 2, 12 + random.nextDouble() * 3, 5.2));
        Vec3 out = EnchantmentExtractorBlock.at(pos, front(state), new Vec3(random.nextBoolean() ? 3 : 13, 16, 4.5)).subtract(at);
        Item bit = random.nextInt(3) == 0 ? Items.PUMPKIN : Items.PUMPKIN_SEEDS;
        level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, bit), at.x, at.y, at.z, out.x * 0.12, 0.08 + random.nextDouble() * 0.04,
                out.z * 0.12);
    }

    /** Its knife scraping the pumpkin out, while it carves. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.PUMPKIN_CARVER_RUN.get() : null;
    }

    /**
     * A pumpkin played through on its table has its knife's three cuts heard as they go in (PumpkinCarverBlockEntity#
     * clientTick); a fast gear's, spun through, is heard now and then.
     */
    @Override
    protected boolean soundsAtRandom(BlockState state, Level level, BlockPos pos) {
        return !(level.getBlockEntity(pos) instanceof PumpkinCarverBlockEntity carver) || carver.carveTicks() < PumpkinCarverBlockEntity.SHOWN;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PumpkinCarverBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? createTickerHelper(type, TecBlockEntities.PUMPKIN_CARVER.get(), PumpkinCarverBlockEntity::clientTick)
                : createTickerHelper(type, TecBlockEntities.PUMPKIN_CARVER.get(), PumpkinCarverBlockEntity::serverTick);
    }
}
