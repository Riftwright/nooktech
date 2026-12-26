package dev.nooktech.lava;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nookworks.block.Clicks;
import dev.nookworks.experience.Move;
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
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The Lava Tank (LavaTankBlockEntity; the user, 2026-12-26: 「溶岩用のパイプとタンク」): a steel vessel lined with
 * firebrick, a tall window in each side showing the lava's level ({@link #LEVEL}, its own tank's) and glowing with it,
 * its rims dropped where another stands on it or under it so a stack reads as one vessel ({@link #UP}, {@link #DOWN};
 * tools/gen_models_lava.py) - made as the Large Experience Tank is. A Lava Bucket fills it, an empty bucket draws from
 * it - the column's; a comparator reads the column. A keeper, as every tank: it drops to any tool, keeping what it
 * holds, and no explosion breaks it. Holding lava it gives light ({@link #GLOW}), and for a moment after it is emptied,
 * so that lava only passing through does not blink it.
 */
public class LavaTankBlock extends BaseEntityBlock {
    /** How high the lava stands in a window: ten steps, its ten pixels. */
    public static final int STEPS = 10;
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, STEPS);
    /** Whether another Lava Tank stands on it, or it on another: then its rim there is not drawn. */
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    /** A bucket, in mB. */
    public static final int BUCKET = 1_000;
    /** The light a tank holding lava gives through its windows: under the open lava's own. */
    public static final int GLOW = 12;

    public LavaTankBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LEVEL, 0).setValue(UP, false).setValue(DOWN, false));
    }

    /** The light {@code state} gives: {@link #GLOW} with any lava showing in its windows. */
    public static int light(BlockState state) {
        return state.getValue(LEVEL) > 0 ? GLOW : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return this.defaultBlockState().setValue(UP, level.getBlockState(pos.above()).getBlock() instanceof LavaTankBlock)
                .setValue(DOWN, level.getBlockState(pos.below()).getBlock() instanceof LavaTankBlock);
    }

    /** A tank set on it or taken from under it: its rim there drawn or dropped. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        BlockState updated = super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
        if (side == Direction.UP) {
            return updated.setValue(UP, neighbourState.getBlock() instanceof LavaTankBlock);
        }
        if (side == Direction.DOWN) {
            return updated.setValue(DOWN, neighbourState.getBlock() instanceof LavaTankBlock);
        }
        return updated;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LavaTankBlockEntity(pos, state);
    }

    /** A while after it was emptied: its windows go dark, unless lava came by again (LavaTankBlockEntity#darken). */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof LavaTankBlockEntity tank) {
            tank.darken(level);
        }
    }

    /**
     * A bucket: an empty one drawn from the column, a Lava Bucket poured into it - all of it or none, so the bucket in
     * hand is only swapped when the whole bucket moved, as at the Large Experience Tank.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        boolean taking = stack.is(Items.BUCKET);
        if (!taking && !stack.is(Items.LAVA_BUCKET) || !(level.getBlockEntity(pos) instanceof LavaTankBlockEntity tank)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level.isClientSide()) {
            // the client does not know what the column holds; the click ends here whatever the server finds, so the
            // client never uses the item itself next (a Lava Bucket it would pour out in front of the tank)
            return InteractionResult.SUCCESS;
        }
        LavaTankColumn column = LavaTankColumn.following(tank);
        boolean done = taking ? takeExactly(column, BUCKET) : Move.insertExactly(column, FluidResource.of(Fluids.LAVA), BUCKET);
        if (!done) {
            player.sendOverlayMessage(Component.translatable(taking ? "message.nooktech.lava_tank.too_little"
                    : "message.nooktech.lava_tank.no_room", TecText.number(column.amount()), TecText.number(column.capacity())));
            return Clicks.REFUSED;
        }
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(taking ? Items.LAVA_BUCKET : Items.BUCKET)));
        level.playSound(null, pos, taking ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 1.0F, 1.0F);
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
        LavaTankColumn.comparatorsAlong(level, pos);
        LavaTankColumn.neighboursAskAgain(level, pos);
    }

    /**
     * Set down on or under other tanks: the comparators at the column it joins read again
     * ({@link LavaTankColumn#comparatorsAlong}). One at a full column read 15 still with an empty tank more on it,
     * until lava next moved - and where it held off what fills the column, none did (the self-review of 2026-12-27).
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this)) {
            LavaTankColumn.comparatorsAlong(level, pos);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof LavaTankBlockEntity tank ? tank.comparatorSignal() : 0;
    }
}
