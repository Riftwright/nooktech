package dev.nooktech.hopper;

import java.util.EnumMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nookworks.block.PipeSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Long Hopper's outlet, made of its intake by Nookworks' Wrench: a spout with a flap, facing what it fills (its
 * {@link #FACING}), its back to a pipe or an intake. Made, it finds its way round by what is beside it
 * (LongHopperRoles#outletFacing); a sneak-use of the Wrench turns it after. Its screen sets its priority and redstone mode, and says what keeps items from it
 * (LongHopperOutletBlockEntity). Its line comes in at its back, or - none there - at a side ({@link #FEED}): set at a
 * line's end over a chest, it points down into it and the line bends into its spout (the user, 2026-10-26: an L, not a
 * T). No flap swings: the open flap drawn while items came through flickered over a busy outlet (the user, 2026-10-26).
 */
public class LongHopperOutletBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /**
     * The side its line comes in at: its back (whichever way it faces - one set down by a command or a template is fed
     * there), or a side across it where its back has no line.
     */
    public static final EnumProperty<Feed> FEED = EnumProperty.create("feed", Feed.class);
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);
    /** Its shape fed from a side, by facing then feed: the spout, and the line's arm from that side bent into it. */
    private static final Map<Direction, Map<Direction, VoxelShape>> SIDE_FED = new EnumMap<>(Direction.class);

    static {
        // drawn facing north, as tools/gen_models.py draws it: the collar at the back (south), the pipe, the spout flaring
        // out in two steps to its brass lip at the north face
        VoxelShape spout = Shapes.or(Block.box(4, 4, 7, 12, 12, 10), Block.box(3, 3, 2, 13, 13, 7), Block.box(2, 2, 0, 14, 14, 2));
        VoxelShape north = Shapes.or(Block.box(4, 4, 14, 12, 12, 16), Block.box(5, 5, 10, 11, 11, 14), spout);
        for (Direction facing : Direction.values()) {
            SHAPES.put(facing, rotated(north, facing));
            Map<Direction, VoxelShape> fed = new EnumMap<>(Direction.class);
            for (Direction feed : Direction.values()) {
                if (feed.getAxis() != facing.getAxis()) {
                    // the arm drawn on the north side, across the middle to the pipe's far wall, turned to the feed's side
                    VoxelShape arm = rotated(Shapes.or(Block.box(4, 4, 0, 12, 12, 2), Block.box(5, 5, 0, 11, 11, 11)), feed);
                    fed.put(feed, Shapes.or(rotated(spout, facing), arm));
                }
            }
            SIDE_FED.put(facing, fed);
        }
    }

    /** Where an outlet's line comes in: at its back, or at the side named. */
    public enum Feed implements StringRepresentable {
        BACK(null), NORTH(Direction.NORTH), EAST(Direction.EAST), SOUTH(Direction.SOUTH), WEST(Direction.WEST), UP(Direction.UP),
        DOWN(Direction.DOWN);

        final @Nullable Direction side;

        Feed(@Nullable Direction side) {
            this.side = side;
        }

        static Feed of(Direction side) {
            return switch (side) {
                case NORTH -> NORTH;
                case EAST -> EAST;
                case SOUTH -> SOUTH;
                case WEST -> WEST;
                case UP -> UP;
                case DOWN -> DOWN;
            };
        }

        /** This feed with its side turned as a structure turns the block; its back stays its back. */
        Feed turned(java.util.function.UnaryOperator<Direction> turn) {
            return this.side == null ? BACK : of(turn.apply(this.side));
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public LongHopperOutletBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FEED, Feed.BACK));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FEED);
    }

    /** Set down by a command or a structure, it finds its way round as one the Wrench makes (LongHopperRoles#outletFacing). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withFeed(context.getLevel(), context.getClickedPos(), this.defaultBlockState().setValue(FACING,
                LongHopperRoles.outletFacing(context.getLevel(), context.getClickedPos(), context.getClickedFace())));
    }

    /**
     * {@code state} at {@code pos} with its feed worked out from what is round it: its back where its line is there, else
     * the side its line came in at while that still has one, else the first side across it that has a line; its back
     * where none has.
     */
    public static BlockState withFeed(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        Feed feed = Feed.BACK;
        if (!lineOn(level, pos, facing.getOpposite())) {
            Direction was = state.getValue(FEED).side;
            if (was != null && was.getAxis() != facing.getAxis() && lineOn(level, pos, was)) {
                feed = state.getValue(FEED);
            } else {
                for (Direction side : Direction.values()) {
                    if (side.getAxis() != facing.getAxis() && lineOn(level, pos, side)) {
                        feed = Feed.of(side);
                        break;
                    }
                }
            }
        }
        return state.setValue(FEED, feed);
    }

    /**
     * Whether what is on {@code side} of an outlet at {@code pos} is a line it could be fed by: a Long Hopper Pipe not
     * turned off toward it, or an intake beside or over it (not the intake it stands on, whose funnel is no line).
     */
    public static boolean lineOn(BlockGetter level, BlockPos pos, Direction side) {
        BlockState there = level.getBlockState(pos.relative(side));
        return there.getBlock() instanceof LongHopperPipeBlock && !PipeSides.isOff(there, side.getOpposite())
                || there.getBlock() instanceof LongHopperIntakeBlock && side != Direction.DOWN;
    }

    /** Whether {@code state} is an outlet fed from its {@code side}: what stands there joins it, its line going on into it. */
    public static boolean fedFrom(BlockState state, Direction side) {
        return state.getBlock() instanceof LongHopperOutletBlock && feedSide(state) == side;
    }

    /** The side of {@code state}, an outlet, its line comes in at. */
    public static Direction feedSide(BlockState state) {
        Direction side = state.getValue(FEED).side;
        return side != null ? side : state.getValue(FACING).getOpposite();
    }

    /** Whether {@code state}, an outlet, is fed from a side across it rather than its back. */
    public static boolean sideFed(BlockState state) {
        return feedSide(state).getAxis() != state.getValue(FACING).getAxis();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        return sideFed(state) ? SIDE_FED.get(facing).get(feedSide(state)) : SHAPES.get(facing);
    }

    /** The block before its nozzle changed: what it hands into is looked up anew (LongHopperOutletBlockEntity#frontChanged). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (dir == state.getValue(FACING) && level.getBlockEntity(pos) instanceof LongHopperOutletBlockEntity outlet) {
            outlet.frontChanged();
        }
        return withFeed(level, pos, state);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LongHopperOutletBlockEntity(pos, state);
    }

    /**
     * The Long Hopper in hand is set down against it, a pipe laid on without crouching (the user, 2026-10-24); any other
     * block in hand opens it (the user, 2026-11-29), set against it crouching, as against any machine. A wrench makes it a
     * pipe again, or sneaking turns it to its next way (LongHopperRoles); anything else opens it, as a hopper opens
     * whatever is in hand.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        InteractionResult wrenched = LongHopperRoles.used(stack, state, level, pos, player, hand, hit);
        if (wrenched != null) {
            return wrenched;
        }
        return stack.getItem() instanceof LongHopperItem ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof LongHopperOutletBlockEntity outlet) {
            player.openMenu(outlet);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock()) || oldState.getValue(FACING) != state.getValue(FACING) || oldState.getValue(FEED) != state.getValue(FEED)) {
            HopperNetworks.changed(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        HopperNetworks.changed(level, pos);
    }

    /** A nozzle on a pipe: no way through for a mob, as a hopper is none. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING))).setValue(FEED, state.getValue(FEED).turned(rotation::rotate));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(FEED, state.getValue(FEED).turned(mirror::mirror));
    }

    /** {@code north}, drawn facing north, turned to face {@code facing}. */
    static VoxelShape rotated(VoxelShape north, Direction facing) {
        VoxelShape[] out = {Shapes.empty()};
        north.forAllBoxes((x1, y1, z1, x2, y2, z2) -> {
            double[] a = turn(x1, y1, z1, facing);
            double[] b = turn(x2, y2, z2, facing);
            out[0] = Shapes.or(out[0], Shapes.box(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]),
                    Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2])));
        });
        return out[0];
    }

    /** A point of a shape drawn facing north, as it stands facing {@code facing}. */
    private static double[] turn(double x, double y, double z, Direction facing) {
        return switch (facing) {
            case NORTH -> new double[] {x, y, z};
            case SOUTH -> new double[] {1 - x, y, 1 - z};
            case WEST -> new double[] {z, y, 1 - x};
            case EAST -> new double[] {1 - z, y, x};
            case UP -> new double[] {x, 1 - z, y};
            case DOWN -> new double[] {x, z, 1 - y};
        };
    }
}
