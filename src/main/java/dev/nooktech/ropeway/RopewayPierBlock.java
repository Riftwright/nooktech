package dev.nooktech.ropeway;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ropeway Station Pier: a steel trestle a Ropeway Station is stood on, stacked a block at a time, so a station can be set
 * high enough for its line to run downhill from it without a cliff under it (a gondola docks with its floor less than
 * half a block over the station's foot, and the ground beside a station on the ground is in its way at once; the user,
 * 2026-11-04, chose this of three ways). Four corner posts with girts round three sides, open at its front; down its back
 * a cargo chute, a ladder on the chute's face (#minecraft:climbable: climbed from inside, as a ladder is). What the
 * station takes and gives is had at any pier under it - a hopper or a belt at its foot loads the station, a hopper under
 * it takes what the station received, a cable at any of them powers it (TecCapabilities, {@link #stationOver}); and a
 * rider let off at a raised station with nowhere to stand beside it is set down at the pier's foot (Gondola#landing).
 * Stands on solid ground or on another pier; one with nothing under it comes down, and those over it with it.
 */
public class RopewayPierBlock extends HorizontalDirectionalBlock {
    /** The tallest stack of piers looked down or up through: a station 32 blocks up is far past any line's need. */
    public static final int MOST = 32;
    /** Posts at the corners, girts on the sides and back (as a wall: no squeezing through), the chute down the back; the
     * front open, and room inside to climb (12 pixels across). Its front to the south, turned by its facing. */
    private static final VoxelShape[] SHAPES = new VoxelShape[4];

    static {
        VoxelShape south = Shapes.or(Block.box(0, 0, 0, 16, 16, 2), Block.box(0, 0, 0, 2, 16, 16), Block.box(14, 0, 0, 16, 16, 16),
                Block.box(5, 0, 2, 11, 16, 6));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            SHAPES[facing.get2DDataValue()] = turn(south, facing);
        }
    }

    public RopewayPierBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Its open front to the player who sets it; on another pier, turned as that one is, so a stack climbs straight. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
        Direction facing = below.is(this) ? below.getValue(FACING) : context.getHorizontalDirection().getOpposite();
        BlockState state = this.defaultBlockState().setValue(FACING, facing);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) || below.isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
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

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }

    /** It answers pipes for the station over it and has no block entity: set into a stack or taken out, it says so itself. */
    @Override
    protected void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            level.invalidateCapabilities(pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        level.invalidateCapabilities(pos);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** The foot of the Ropeway Station standing on the stack of piers {@code pos} is one of; null if none stands on it. */
    public static @Nullable BlockPos stationOver(BlockGetter level, BlockPos pos) {
        BlockPos.MutableBlockPos at = pos.mutable();
        for (int i = 0; i < MOST && level.getBlockState(at).getBlock() instanceof RopewayPierBlock; i++) {
            at.move(Direction.UP);
        }
        BlockState over = level.getBlockState(at);
        return over.getBlock() instanceof RopewayStationBlock && RopewayStationBlock.footOf(over, at).equals(at) ? at.immutable() : null;
    }

    /** The lowest pier of the stack under {@code above} (a station's foot, or a pier); {@code above} itself if none is under it. */
    public static BlockPos footOfStack(BlockGetter level, BlockPos above) {
        BlockPos.MutableBlockPos at = above.mutable();
        for (int i = 0; i < MOST && level.getBlockState(at.below()).getBlock() instanceof RopewayPierBlock; i++) {
            at.move(Direction.DOWN);
        }
        return at.immutable();
    }

    private static VoxelShape turn(VoxelShape south, Direction facing) {
        VoxelShape[] out = {Shapes.empty()};
        south.forAllBoxes((x0, y0, z0, x1, y1, z1) -> out[0] = Shapes.or(out[0], switch (facing) {
            case NORTH -> Shapes.box(1 - x1, y0, 1 - z1, 1 - x0, y1, 1 - z0);
            case EAST -> Shapes.box(z0, y0, 1 - x1, z1, y1, 1 - x0);
            case WEST -> Shapes.box(1 - z1, y0, x0, 1 - z0, y1, x1);
            default -> Shapes.box(x0, y0, z0, x1, y1, z1);
        }));
        return out[0];
    }
}
