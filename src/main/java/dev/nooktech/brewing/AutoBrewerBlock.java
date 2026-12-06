package dev.nooktech.brewing;

import org.jspecify.annotations.Nullable;

import dev.nooktech.enchanting.EnchantmentExtractorBlock;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.block.Clicks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * See {@link AutoBrewerBlockEntity}. A brewing stand of brass stands on its lid, a bottle in each of its three places
 * while one is in it - vanilla's brewing stand's own properties, so the two read alike to anything that asks.
 */
public class AutoBrewerBlock extends TecMachineBlock {
    /** On its lower cabinet, its frame carried up under a Loading Arm ({@link TecMachineBlock#ARMED}). */
    @Override
    protected boolean carriesArm() {
        return true;
    }

    /** Whether bottle place 0, 1, 2 holds a bottle: drawn standing in it. */
    public static final BooleanProperty[] HAS_BOTTLE = {BlockStateProperties.HAS_BOTTLE_0, BlockStateProperties.HAS_BOTTLE_1,
            BlockStateProperties.HAS_BOTTLE_2};
    /**
     * Where each bottle place's cork is, in pixels of the model drawn facing south (its bottle's north-west corner, as
     * tools/gen_models.py's BREWER_BOTTLES, a pixel and a half in; the cork's top).
     */
    private static final Vec3[] CORKS = {new Vec3(11.5, 16, 8.5), new Vec3(4.5, 16, 4.5), new Vec3(4.5, 16, 11.5)};

    public AutoBrewerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = this.defaultBlockState();
        for (BooleanProperty bottle : HAS_BOTTLE) {
            state = state.setValue(bottle, false);
        }
        this.registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HAS_BOTTLE);
    }

    /** Its bottles bubbling now and then while it brews. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.AUTO_BREWER_RUN.get() : null;
    }

    /**
     * While it brews, a wisp of vapour rises now and then off each bottle in it, at its cork (the white smoke vanilla's
     * Crafter puffs) - its bottles otherwise stood as still as an idle brewer's. The client's alone, from its block state.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (!state.getValue(MachineBlockEntity.RUNNING)) {
            return;
        }
        Direction facing = front(state);
        for (int i = 0; i < HAS_BOTTLE.length; i++) {
            if (state.getValue(HAS_BOTTLE[i]) && random.nextInt(6) == 0) {
                Vec3 cork = EnchantmentExtractorBlock.at(pos, facing, CORKS[i]);
                level.addParticle(ParticleTypes.WHITE_SMOKE, cork.x, cork.y, cork.z, 0.0, 0.01, 0.0);
            }
        }
    }

    /**
     * A water bucket (or another mod's container of water) pours into its tank, the empty given back; a full tank says
     * so. Anything else opens its screen, as on every machine (ingredients go in there, or by hopper).
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof AutoBrewerBlockEntity brewer)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        FluidStack liquid = FluidUtil.getFirstStackContained(stack);
        if (!liquid.isEmpty() && liquid.is(FluidTags.WATER)) {
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS; // the client does not know how full it is: the server decides
            }
            if (brewer.pourFrom(player, hand)) {
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("message.nooktech.tank_full"));
            return Clicks.REFUSED;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AutoBrewerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.AUTO_BREWER.get(), AutoBrewerBlockEntity::serverTick);
    }
}
