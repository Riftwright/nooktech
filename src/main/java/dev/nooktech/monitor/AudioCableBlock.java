package dev.nooktech.monitor;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Audio Cable (音声ケーブル): a thin line carrying what a jukebox or a note block sounds to a Monitor Controller, for
 * its visualizer page (the user, 2026-11-20: a jukebox and a note block alike are joined by touching the controller or
 * by a line, nothing is picked up by range). Nothing is seen moving along it - it only joins (VisualizerSources walks
 * it). Each side is drawn as it meets what is there: a run to another cable or into a controller, a small jack against a
 * jukebox or a note block, nothing elsewhere. It carries no items and no power, and joins nothing else.
 */
public class AudioCableBlock extends Block implements SimpleWaterloggedBlock {
    /** What a side of the cable meets. */
    public enum Side implements StringRepresentable {
        /** Nothing it joins. */
        NONE,
        /** Another cable, or a Monitor Controller, which draws it on into itself: the run carries on. */
        CABLE,
        /** A jukebox or a note block: a jack against it. */
        PLUG;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public boolean joined() {
            return this != NONE;
        }
    }

    public static final Map<Direction, EnumProperty<Side>> SIDES = new EnumMap<>(Direction.class);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    static {
        for (Direction dir : Direction.values()) {
            SIDES.put(dir, EnumProperty.create(dir.getSerializedName(), Side.class));
        }
    }

    // thinner than the Storage Cable: the core a junction four pixels across, each run two, a jack six across and a pixel
    // thick at the face - but outlined a pixel wider all round, so so thin a line can be aimed at
    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> ARM = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> PLUG = new EnumMap<>(Direction.class);

    static {
        for (Direction dir : Direction.values()) {
            ARM.put(dir, toward(dir, 6, 10, 0, 5));
            PLUG.put(dir, Shapes.or(toward(dir, 6, 10, 0, 5), toward(dir, 5, 11, 0, 1)));
        }
    }

    private final Function<BlockState, VoxelShape> shapes;

    public AudioCableBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(WATERLOGGED, false);
        for (EnumProperty<Side> side : SIDES.values()) {
            state = state.setValue(side, Side.NONE);
        }
        this.registerDefaultState(state);
        this.shapes = this.getShapeForEachState(AudioCableBlock::shapeOf, WATERLOGGED);
    }

    /** A box reaching from the face toward {@code dir}: {@code a..b} across, {@code near..far} pixels in from that face. */
    private static VoxelShape toward(Direction dir, double a, double b, double near, double far) {
        return switch (dir) {
            case NORTH -> Block.box(a, a, near, b, b, far);
            case SOUTH -> Block.box(a, a, 16 - far, b, b, 16 - near);
            case WEST -> Block.box(near, a, a, far, b, b);
            case EAST -> Block.box(16 - far, a, a, 16 - near, b, b);
            case DOWN -> Block.box(a, near, a, b, far, b);
            case UP -> Block.box(a, 16 - far, a, b, 16 - near, b);
        };
    }

    private static VoxelShape shapeOf(BlockState state) {
        VoxelShape shape = CORE;
        for (Direction dir : Direction.values()) {
            Side side = state.getValue(SIDES.get(dir));
            if (side == Side.PLUG) {
                shape = Shapes.or(shape, PLUG.get(dir));
            } else if (side == Side.CABLE) {
                shape = Shapes.or(shape, ARM.get(dir));
            }
        }
        return shape;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDES.values().toArray(new EnumProperty[0]));
        builder.add(WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.apply(state);
    }

    /** Whether {@code state} sounds something a visualizer shows: a jukebox, a note block, the add-on's Tape Deck. */
    public static boolean isSource(BlockState state) {
        return state.getBlock() instanceof JukeboxBlock || state.getBlock() instanceof NoteBlock || isDeck(state);
    }

    /** Whether {@code state} is the Tape Deck, which plays records as a jukebox does. */
    public static boolean isDeck(BlockState state) {
        return state.getBlock() instanceof dev.nooktech.deck.TapeDeckBlock;
    }

    /** Whether the cable {@code state} is joined toward {@code dir}. */
    public static boolean openTowards(BlockState state, Direction dir) {
        return state.getBlock() instanceof AudioCableBlock && state.getValue(SIDES.get(dir)).joined();
    }

    /** What the cable at {@code pos} meets on its {@code dir} side. */
    static Side sideFor(LevelReader level, BlockPos pos, Direction dir) {
        BlockState there = level.getBlockState(pos.relative(dir));
        if (there.getBlock() instanceof AudioCableBlock || there.getBlock() instanceof MonitorControllerBlock) {
            return Side.CABLE;
        }
        return isSource(there) ? Side.PLUG : Side.NONE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).isSourceOfType(Fluids.WATER));
        for (Direction dir : Direction.values()) {
            state = state.setValue(SIDES.get(dir), sideFor(context.getLevel(), context.getClickedPos(), dir));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return state.setValue(SIDES.get(dir), sideFor(level, pos, dir));
    }

    /** Laid or taken up: a controller it leads to looks for its sources again at once (VisualizerSources). */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock())) {
            VisualizerSources.changedAt(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        VisualizerSources.changedAt(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
            net.minecraft.world.level.redstone.@Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        BlockState now = state;
        for (Direction dir : Direction.values()) {
            now = now.setValue(SIDES.get(dir), sideFor(level, pos, dir));
        }
        if (now != state) {
            level.setBlock(pos, now, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /** A cable: no way through for a mob. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror::mirror);
    }

    private static BlockState turned(BlockState state, Function<Direction, Direction> turn) {
        BlockState out = state;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            out = out.setValue(SIDES.get(turn.apply(dir)), state.getValue(SIDES.get(dir)));
        }
        return out;
    }
}
