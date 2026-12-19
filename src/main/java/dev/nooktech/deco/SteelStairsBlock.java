package dev.nooktech.deco;

import java.util.Map;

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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Steel Stairs (鋼鉄の階段): a flight in the catwalk's make (the user, 2026-11-03) - four grating treads, each four pixels
 * up and four on, between two black iron stringers, a handrail along each open side capped in brass as the catwalk's
 * posts are. Set down facing the way it climbs, as vanilla's stairs; always the right way up and always straight (a
 * grating flight takes no corners, nor hangs upside down), so its {@link #HALF} and {@link #SHAPE} stay bottom and straight.
 * A vanilla stair beside it still reads it as stairs. Walked as a stair is: its body four steps up to a full block.
 * <p>
 * A catwalk takes it for a way on and off (CatwalkBlock#railed: a stair beside it, or one coming up from the walk
 * below): set a catwalk at its foot and another a block up at its head, and both open their rails to it, their corner
 * posts standing where its rails meet them - its rails run from a catwalk's rail height at its foot to the same height
 * on the catwalk at its head. A flight set a block up and on from another, facing the same way, carries it on: their
 * stringers and rails run on as one, and its foot and head stand no post. Where a flight ends at neither (the ground,
 * a floor) a post ends its rails ({@link #FOOT}, {@link #HEAD}).
 * <p>
 * Its rails go up of themselves, as the catwalk's do: along each side but against a wall (a solid face) or a flight
 * beside it facing the same way, so two set side by side make one wide stair railed only at its outer sides.
 * <p>
 * Set as its item says (SteelStairsItem, the user, 2026-12-18): a stair clicked with another carries its flight on, up
 * or down it or beside it; its outline is kept to its block, the rails' tops standing over it left out of it.
 */
public class SteelStairsBlock extends StairBlock {
    /** A handrail along its left side, walking up it. */
    public static final BooleanProperty LEFT = BooleanProperty.create("left_rail");
    /** A handrail along its right side, walking up it. */
    public static final BooleanProperty RIGHT = BooleanProperty.create("right_rail");
    /** Its foot meets no catwalk and no flight below it: a post ends each of its rails there. */
    public static final BooleanProperty FOOT = BooleanProperty.create("foot_post");
    /** Its head meets no catwalk and no flight above it: a post ends each of its rails there. */
    public static final BooleanProperty HEAD = BooleanProperty.create("head_post");
    /** A tread's rise and going, in pixels: four treads a block. */
    public static final int RISE = 4;
    /** Its outline and body, by facing then rails ({@link #index}); a rail's body stands as far over each tread as the catwalk's over its deck. */
    private static final VoxelShape[] OUTLINES = new VoxelShape[16];
    private static final VoxelShape[] BODIES = new VoxelShape[16];

    static {
        for (int rails = 0; rails < 4; rails++) {
            // the outline kept to its block (the user, 2026-12-18): a rail's top standing over it took a click aimed at the
            // place above, setting a stair a step low or aside; the body keeps the rails' full height, not to be stepped over
            Map<Direction, VoxelShape> outline = Shapes.rotateHorizontal(shape((rails & 1) != 0, (rails & 2) != 0, 15, 16));
            Map<Direction, VoxelShape> body = Shapes.rotateHorizontal(shape((rails & 1) != 0, (rails & 2) != 0, 22, 38));
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                OUTLINES[facing.get2DDataValue() * 4 + rails] = outline.get(facing);
                BODIES[facing.get2DDataValue() * 4 + rails] = body.get(facing);
            }
        }
    }

    public SteelStairsBlock(BlockBehaviour.Properties properties) {
        super(Blocks.IRON_BLOCK.defaultBlockState(), properties);
        this.registerDefaultState(this.defaultBlockState().setValue(LEFT, true).setValue(RIGHT, true).setValue(FOOT, false)
                .setValue(HEAD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LEFT, RIGHT, FOOT, HEAD);
    }

    /**
     * Its treads, climbing north (rotated to its facing), as a solid flight of four steps, and a rail along each railed
     * side - west the left, east the right - {@code over} pixels over each tread, or up to {@code top} pixels where that
     * is lower.
     */
    private static VoxelShape shape(boolean left, boolean right, double over, double top) {
        VoxelShape shape = Shapes.empty();
        for (int i = 0; i < 16 / RISE; i++) {
            double tread = RISE * (i + 1);
            double z0 = 16 - RISE * (i + 1);
            double z1 = 16 - RISE * i;
            double rail = Math.min(tread + over, top);
            shape = Shapes.or(shape, Block.box(0, 0, z0, 16, tread, z1));
            if (left) {
                shape = Shapes.or(shape, Block.box(0, 0, z0, 1, rail, z1));
            }
            if (right) {
                shape = Shapes.or(shape, Block.box(15, 0, z0, 16, rail, z1));
            }
        }
        return shape.optimize();
    }

    private static int index(BlockState state) {
        return state.getValue(FACING).get2DDataValue() * 4 + (state.getValue(LEFT) ? 1 : 0) + (state.getValue(RIGHT) ? 2 : 0);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[index(state)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BODIES[index(state)];
    }

    /** Mirrored, its left is its right: its rails go with their sides. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = super.mirror(state, mirror).setValue(SHAPE, StairsShape.STRAIGHT);
        return mirror == Mirror.NONE ? turned : turned.setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return false;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    /**
     * Facing as the click settled (SteelStairsItem), else up to the one catwalk a block up beside it, if just one is
     * (the first stair down from a catwalk's edge, set looking away from it), else the way its player looks; sneaking,
     * always that way.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction facing = context instanceof SteelStairsItem.Placed placed ? placed.facing
                : context.isSecondaryUseActive() ? null : toCatwalk(context.getLevel(), context.getClickedPos());
        if (facing != null) {
            state = state.setValue(FACING, facing);
        }
        return fitted(state.setValue(HALF, Half.BOTTOM).setValue(SHAPE, StairsShape.STRAIGHT), context.getLevel(), context.getClickedPos());
    }

    /** The way to the one catwalk a block up and beside {@code pos}; null where there is none, or more than one. */
    static @Nullable Direction toCatwalk(BlockGetter level, BlockPos pos) {
        Direction toward = null;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(direction).above()).getBlock() instanceof CatwalkBlock) {
                if (toward != null) {
                    return null;
                }
                toward = direction;
            }
        }
        return toward;
    }


    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        BlockState updated = super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
        // above and below too: a flight or a catwalk at its head is a block up, one at its foot's flight a block down
        return fitted(updated.setValue(HALF, Half.BOTTOM).setValue(SHAPE, StairsShape.STRAIGHT), level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(this)) {
            refitDiagonals(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        refitDiagonals(level, pos);
    }

    /**
     * Works out again the flights and catwalks a block up or down and one aside of {@code pos}, which a block set or
     * taken away there changes but no neighbour update reaches: a flight's head on the catwalk or the flight a block up
     * and on, its foot's flight a block down, a catwalk's rail open over a stair or a ladder coming up beside it. Called
     * by the catwalk, the stairs and the ladder when one is set down or taken away (vanilla's stairs and ladders, placed
     * after the catwalk, are found by it only when something beside it changes).
     */
    public static void refitDiagonals(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            for (int dy = -1; dy <= 1; dy += 2) {
                BlockPos at = pos.relative(direction).above(dy);
                BlockState there = level.getBlockState(at);
                BlockState fitted = there.getBlock() instanceof SteelStairsBlock ? fitted(there, level, at)
                        : there.getBlock() instanceof CatwalkBlock ? CatwalkBlock.fitted(there, level, at) : there;
                if (fitted != there) {
                    level.setBlock(at, fitted, Block.UPDATE_ALL);
                }
            }
        }
    }

    /** {@code state} with its rails and its end posts as its neighbours have them. */
    static BlockState fitted(BlockState state, BlockGetter level, BlockPos pos) {
        Direction up = state.getValue(FACING);
        BlockPos front = pos.relative(up.getOpposite());
        BlockPos behind = pos.relative(up);
        boolean foot = !(level.getBlockState(front).getBlock() instanceof CatwalkBlock) && !flight(level.getBlockState(front.below()), up);
        boolean head = !(level.getBlockState(behind.above()).getBlock() instanceof CatwalkBlock) && !flight(level.getBlockState(behind.above()), up);
        return state.setValue(LEFT, railed(level, pos, up, up.getCounterClockWise())).setValue(RIGHT, railed(level, pos, up, up.getClockWise()))
                .setValue(FOOT, foot).setValue(HEAD, head);
    }

    /** Whether {@code state} is a flight of Steel Stairs climbing {@code up}. */
    static boolean flight(BlockState state, Direction up) {
        return state.getBlock() instanceof SteelStairsBlock && state.getValue(FACING) == up;
    }

    /** Whether a flight climbing {@code up} at {@code pos} takes a rail along its {@code side}: not against a wall or a flight beside it. */
    static boolean railed(BlockGetter level, BlockPos pos, Direction up, Direction side) {
        BlockPos next = pos.relative(side);
        BlockState there = level.getBlockState(next);
        return !flight(there, up) && !there.isFaceSturdy(level, next, side.getOpposite());
    }
}
