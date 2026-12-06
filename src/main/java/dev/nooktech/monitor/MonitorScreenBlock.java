package dev.nooktech.monitor;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Monitor Screen (モニタースクリーン) panel: as thin as a painting, hung flat against the block behind it and facing out
 * (the user, 2026-10-28: 絵画くらいの厚さで、プロジェクタースクリーンみたいな見た目). Off, it is a plain matte white screen.
 * Panels side by side facing the same way join into one screen: each knows which of its four sides another panel
 * continues ({@link #UP}, {@link #DOWN}, {@link #LEFT}, {@link #RIGHT}; left and right as one looking at it sees them),
 * and its model draws the slim dark frame only on the sides that do not join, so a joined screen is framed once, round
 * its whole edge. What it shows is drawn by the Monitor Controller under its bottom-right corner (MonitorLayout).
 * <p>
 * Set down against a wall it faces out from it; against another panel, the way that panel faces.
 */
public class MonitorScreenBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    /** The panel: its back against the wall, a pixel deep, as a painting hangs; facing north, the wall to the south. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.boxZ(16.0, 15.0, 16.0));

    public MonitorScreenBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(UP, false).setValue(DOWN, false)
                .setValue(LEFT, false).setValue(RIGHT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, UP, DOWN, LEFT, RIGHT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockState against = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        Direction facing;
        if (against.getBlock() instanceof MonitorScreenBlock && face.getAxis() != against.getValue(FACING).getAxis()) {
            facing = against.getValue(FACING); // beside or over another panel: one screen with it
        } else if (face.getAxis().isHorizontal()) {
            facing = face; // on a wall: facing out of it
        } else {
            facing = context.getHorizontalDirection().getOpposite();
        }
        return joined(this.defaultBlockState().setValue(FACING, facing), context.getLevel(), context.getClickedPos());
    }

    /** {@code state} with its sides joined to the panels beside it in {@code level}. */
    public static BlockState joined(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        Direction left = MonitorLayout.left(facing);
        return state.setValue(UP, joins(level.getBlockState(pos.above()), facing))
                .setValue(DOWN, joins(level.getBlockState(pos.below()), facing))
                .setValue(LEFT, joins(level.getBlockState(pos.relative(left)), facing))
                .setValue(RIGHT, joins(level.getBlockState(pos.relative(left.getOpposite())), facing));
    }

    private static boolean joins(BlockState neighbour, Direction facing) {
        return MonitorLayout.isPanel(neighbour, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction toNeighbour,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        Direction facing = state.getValue(FACING);
        if (toNeighbour.getAxis() == facing.getAxis()) {
            return state;
        }
        boolean joins = joins(neighbour, facing);
        Direction left = MonitorLayout.left(facing);
        if (toNeighbour == Direction.UP) {
            return state.setValue(UP, joins);
        }
        if (toNeighbour == Direction.DOWN) {
            return state.setValue(DOWN, joins);
        }
        return state.setValue(toNeighbour == left ? LEFT : RIGHT, joins);
    }

    /**
     * The panel over a controller opens the controller's screen on a click: the controller's box stands a little over
     * the screen's lower edge, and a click on that part of it lands on this panel.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos below = pos.below();
        if (MonitorLayout.isController(level.getBlockState(below), state.getValue(FACING))) {
            if (!level.isClientSide() && level.getBlockEntity(below) instanceof MonitorControllerBlockEntity controller) {
                controller.openScreen(player);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** Mirrored, it turns, and what was its left is its right. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state.rotate(mirror.getRotation(state.getValue(FACING)));
        return mirror == Mirror.NONE ? turned : turned.setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }
}
