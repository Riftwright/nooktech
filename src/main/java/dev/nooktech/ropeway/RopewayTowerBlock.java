package dev.nooktech.ropeway;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ropeway Tower: a lattice steel tower, stacked a block at a time as high as the ground under a line wants, on solid
 * ground or on another section. Its top section wears a cap, and over it the saddle the cable rests on - a crossarm with a
 * sheave at each end, one rope over each, turned square to the line by RopewayTowerRenderer - and keeps its cables (two:
 * the one coming in, the one going on). A section with nothing under it to stand on comes down, and those above it with
 * it, each given back; the top with them lets its cables go. No section is set on a top already strung: the cable would
 * be through it.
 */
public class RopewayTowerBlock extends BaseEntityBlock {
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    /** The lattice, eight pixels square (tools/gen_models_ropeway.py); the top's cap over it. */
    private static final VoxelShape LATTICE = Block.box(4, 0, 4, 12, 16, 12);
    private static final VoxelShape CAPPED = Shapes.or(Block.box(4, 0, 4, 12, 12, 12), Block.box(3, 12, 3, 13, 14, 13));

    public RopewayTowerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(TOP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TOP);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.getBlockEntity(pos.below()) instanceof RopewayTowerBlockEntity below && !below.links().isEmpty()) {
            return null; // a strung top: its cable runs through where this would stand
        }
        BlockState state = this.defaultBlockState().setValue(TOP, !level.getBlockState(pos.above()).is(this));
        return state.canSurvive(level, pos) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) || below.isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** The section over it decides whether it is the top; the one under it holds it up (gone, it comes down next tick). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (dir == Direction.UP) {
            return state.setValue(TOP, !neighbourState.is(this));
        }
        if (dir == Direction.DOWN && !state.canSurvive(level, pos)) {
            ticks.scheduleTick(pos, this, 1);
        }
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    /** A tower: no way through for a mob. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(TOP) ? CAPPED : LATTICE;
    }

    /** The top of the tower {@code pos} is a section of: where its cables are kept. */
    public static BlockPos topOf(LevelReader level, BlockPos pos) {
        BlockPos.MutableBlockPos at = pos.mutable();
        while (at.getY() < level.getMaxY() && level.getBlockState(at.above()).getBlock() instanceof RopewayTowerBlock) {
            at.move(Direction.UP);
        }
        return at.immutable();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RopewayTowerBlockEntity(pos, state);
    }
}
