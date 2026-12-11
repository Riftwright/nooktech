package dev.nooktech.zipline;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Zipline Anchor: a dark steel post three blocks high, in Nookworks' steel - a foot plate bolted down, gussets braced
 * against the post, a brass band at each joint, a cap at the top and on it the eye the cable is tied to - high enough
 * that a rider hanging from the cable by a handle held over their head lifts their feet off the ground the post stands
 * on. Its cables are kept in the foot (part 0); broken anywhere, the whole post comes down, giving back a Wire Rope
 * for each - and the anchor itself only to a pickaxe, wherever it is struck (as a door's lower half drops it only to the
 * hand that may harvest it). It stands in water as a fence post does, every block of it.
 */
public class ZiplineAnchorBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final int HEIGHT = 3;
    /** Which block of the post this is, from the foot (0) to the top (2). */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, HEIGHT - 1);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** Its shapes as drawn (tools/gen_models.py's zipline_anchor): the foot plate, the post, the cap and its eye. */
    private static final VoxelShape FOOT = Shapes.or(Block.box(2, 0, 2, 14, 2, 14), Block.box(6, 2, 6, 10, 16, 10));
    private static final VoxelShape POST = Block.box(6, 0, 6, 10, 16, 10);
    private static final VoxelShape TOP = Shapes.or(Block.box(6, 0, 6, 10, 11, 10), Block.box(4, 11, 4, 12, 14, 12),
            Block.box(6, 14, 6, 10, 16, 10));

    public ZiplineAnchorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PART, 0).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, WATERLOGGED);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        for (int up = 1; up < HEIGHT; up++) {
            if (pos.getY() + up > level.getMaxY() || !level.getBlockState(pos.above(up)).canBeReplaced(context)) {
                return null;
            }
        }
        return this.defaultBlockState().setValue(WATERLOGGED, inWater(level, pos));
    }

    /** Whether {@code pos} holds still water: a part set down there stands in it. */
    private static boolean inWater(LevelReader level, BlockPos pos) {
        return level.getFluidState(pos).isSourceOfType(Fluids.WATER);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        for (int up = 1; up < HEIGHT; up++) {
            BlockPos at = pos.above(up);
            level.setBlock(at, state.setValue(PART, up).setValue(WATERLOGGED, inWater(level, at)), Block.UPDATE_ALL);
        }
    }

    /** Each block stands on the one under it and holds up the one over it: one gone, the rest go too (leaving their water). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        int part = state.getValue(PART);
        if (dir == Direction.DOWN && part > 0 || dir == Direction.UP && part < HEIGHT - 1) {
            int want = part + (dir == Direction.UP ? 1 : -1);
            if (!neighbourState.is(this) || neighbourState.getValue(PART) != want) {
                if (part == 0) {
                    // the foot is broken properly a tick later, dropping the anchor - whatever took the post over it. Turned
                    // straight into its water, a foot standing in water dropped nothing (r21 review, T03-2)
                    ticks.scheduleTick(pos, this, 1);
                    return state;
                }
                return state.getFluidState().createLegacyBlock();
            }
        }
        return state;
    }

    /** A foot left without the post over it (broken by a machine or an explosion, not a player) comes down with its drop. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != 0) {
            return;
        }
        BlockState over = level.getBlockState(pos.above());
        if (!over.is(this) || over.getValue(PART) != 1) {
            level.destroyBlock(pos, true);
        }
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /**
     * Broken above the foot in survival, the foot (which keeps the cables, and drops the anchor) goes with it - dropping
     * the anchor only to a hand that could harvest the foot itself (a pickaxe), so the post gives back the same whichever
     * block of it is struck; its cables come down either way.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(PART) > 0) {
            BlockPos foot = footOf(state, pos);
            BlockState there = level.getBlockState(foot);
            if (there.is(this) && there.getValue(PART) == 0) {
                if (player.preventsBlockDrops() || !player.hasCorrectToolForDrops(there, level, foot)) {
                    level.setBlock(foot, there.getFluidState().createLegacyBlock(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                } else {
                    level.destroyBlock(foot, true, player);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** A post: no way through for a mob, as vanilla's lightning rod is none. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int part = state.getValue(PART);
        return part == 0 ? FOOT : part == HEIGHT - 1 ? TOP : POST;
    }

    /** The foot of the anchor at {@code pos}, where its cables are kept. */
    public static BlockPos footOf(BlockState state, BlockPos pos) {
        return pos.below(state.getValue(PART));
    }

    /** The foot's is the anchor's; its upper parts' hold nothing (UpperPartBlockEntity). */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new ZiplineAnchorBlockEntity(pos, state) : dev.nooktech.machine.UpperPartBlockEntity.of(pos, state);
    }

    /** The foot, on the server: now and then it looks along its cables for one left dangling (ZiplineAnchorBlockEntity). */
    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || state.getValue(PART) != 0 ? null
                : createTickerHelper(type, TecBlockEntities.ZIPLINE_ANCHOR.get(), ZiplineAnchorBlockEntity::serverTick);
    }

    /** Broken: its cables come down, a Wire Rope each (none twice: ZiplineAnchorBlockEntity.cut). */
    public static void dropCables(ServerLevel level, BlockPos pos, ZiplineAnchorBlockEntity anchor) {
        int cables = anchor.disconnectAll(level);
        if (cables > 0) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, new ItemStack(TecItems.ZIPLINE_CABLE.get(), cables));
        }
    }
}
