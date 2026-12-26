package dev.nooktech.tank;

import org.jspecify.annotations.Nullable;

import dev.nookworks.block.Clicks;
import dev.nookworks.experience.ExperienceBottling;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.experience.Move;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The Large Experience Tank (LargeExperienceTankBlockEntity): a steel vessel, a tall window in each side showing the
 * liquid's level ({@link #LEVEL}, its own tank's), its rims dropped where another stands on it or under it so a stack
 * reads as one vessel ({@link #UP}, {@link #DOWN}; tools/gen_models_xp.py). A bucket or a bottle of liquid experience
 * fills it, an empty one draws from it - the column's, as Nookworks' Experience Tank takes and gives its own; a
 * comparator reads the column. A keeper, as Nookworks' tanks: it drops to any tool, keeping what it holds, and no
 * explosion breaks it.
 */
public class LargeExperienceTankBlock extends BaseEntityBlock {
    /** Set down on or under another, the two are one tank: the quest book's reservoir, for whoever set it. */
    @Override
    public void setPlacedBy(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, BlockState state,
            net.minecraft.world.entity.@org.jspecify.annotations.Nullable LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof net.minecraft.world.entity.player.Player player
                && level.getBlockEntity(pos) instanceof LargeExperienceTankBlockEntity tank
                && LargeExperienceTankColumn.following(tank).tanks().size() >= 2) {
            dev.nooktech.advancement.TecTriggers.did(player, dev.nooktech.advancement.TecTriggers.XP_TANK_STACKED);
        }
    }

    /** How high the liquid stands in a window: ten steps, its ten pixels. */
    public static final int STEPS = 10;
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, STEPS);
    /** Whether another Large Experience Tank stands on it, or it on another: then its rim there is not drawn. */
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    public static final int BUCKET = ExperienceBottling.BUCKET;

    public LargeExperienceTankBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LEVEL, 0).setValue(UP, false).setValue(DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return this.defaultBlockState().setValue(UP, level.getBlockState(pos.above()).getBlock() instanceof LargeExperienceTankBlock)
                .setValue(DOWN, level.getBlockState(pos.below()).getBlock() instanceof LargeExperienceTankBlock);
    }

    /** A tank set on it or taken from under it: its rim there drawn or dropped. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        BlockState updated = super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
        if (side == Direction.UP) {
            return updated.setValue(UP, neighbourState.getBlock() instanceof LargeExperienceTankBlock);
        }
        if (side == Direction.DOWN) {
            return updated.setValue(DOWN, neighbourState.getBlock() instanceof LargeExperienceTankBlock);
        }
        return updated;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeExperienceTankBlockEntity(pos, state);
    }

    /**
     * A bucket or a bottle: an empty one drawn from the column, a full one poured into it - all of it or none, so the
     * bucket in hand is only swapped when the whole bucket moved, as at Nookworks' tank.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        boolean bucket = stack.is(Items.BUCKET) || stack.is(ModItems.EXPERIENCE_BUCKET.get());
        boolean bottle = stack.is(Items.GLASS_BOTTLE) || stack.is(ModItems.LIQUID_EXPERIENCE_BOTTLE.get());
        if (!bucket && !bottle || !(level.getBlockEntity(pos) instanceof LargeExperienceTankBlockEntity tank)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level.isClientSide()) {
            // the client does not know what the column holds; the click ends here whatever the server finds, so the
            // client never uses the item itself next (a bucket it pours out in front of the tank)
            return InteractionResult.SUCCESS;
        }
        LargeExperienceTankColumn column = LargeExperienceTankColumn.following(tank);
        int amount = bucket ? BUCKET : ExperienceBottling.BOTTLE;
        boolean taking = stack.is(Items.BUCKET) || stack.is(Items.GLASS_BOTTLE);
        boolean done = taking ? takeExactly(column, amount) : Move.insertExactly(column, FluidResource.of(ExperienceFluids.SOURCE.get()), amount);
        if (!done) {
            player.sendOverlayMessage(Component.translatable(taking ? "message.nooktech.large_experience_tank.too_little"
                    : "message.nooktech.large_experience_tank.no_room", dev.nooktech.machine.TecText.number(column.amount()), dev.nooktech.machine.TecText.number(column.capacity())));
            return Clicks.REFUSED;
        }
        ItemStack result = taking
                ? new ItemStack(bucket ? ModItems.EXPERIENCE_BUCKET.get() : ModItems.LIQUID_EXPERIENCE_BOTTLE.get())
                : new ItemStack(bucket ? Items.BUCKET : Items.GLASS_BOTTLE);
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, result));
        level.playSound(null, pos, taking ? (bucket ? SoundEvents.BUCKET_FILL : SoundEvents.BOTTLE_FILL)
                : (bucket ? SoundEvents.BUCKET_EMPTY : SoundEvents.BOTTLE_EMPTY), SoundSource.BLOCKS, 1.0F, 1.2F);
        return InteractionResult.SUCCESS;
    }

    /** Draws {@code amount} of what {@code handler} holds, all of it or none. */
    private static boolean takeExactly(ResourceHandler<FluidResource> handler, int amount) {
        FluidResource held = handler.getResource(0);
        return !held.isEmpty() && Move.extractExactly(handler, held, amount);
    }

    /**
     * Gone: comparators reading it through a block hear so, as with vanilla's containers, and those at every tank of the
     * run it stood in - their columns have changed - and pipes at the tanks over and under it ask again.
     */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        Containers.updateNeighboursAfterDestroy(state, level, pos);
        LargeExperienceTankColumn.comparatorsAlong(level, pos);
        LargeExperienceTankColumn.neighboursAskAgain(level, pos);
    }

    /**
     * Set down on or under other tanks: the comparators at the column it joins read again
     * ({@link LargeExperienceTankColumn#comparatorsAlong}). One at a full column read 15 still with an empty tank more on it,
     * until liquid next moved - and where it held off what fills the column, none did (the self-review of 2026-12-27).
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this)) {
            LargeExperienceTankColumn.comparatorsAlong(level, pos);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof LargeExperienceTankBlockEntity tank ? tank.comparatorSignal() : 0;
    }
}
