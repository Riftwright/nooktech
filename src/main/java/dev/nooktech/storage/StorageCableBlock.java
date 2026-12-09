package dev.nooktech.storage;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import org.jspecify.annotations.Nullable;

import dev.nookworks.feature.Permission;
import dev.nookworks.block.PipeSides;
import dev.nookworks.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * The Storage Cable (倉庫ケーブル): a thin cable joining Storage Terminals and the containers round it into one network
 * (StorageNetwork). Nothing is seen moving along it - it only joins. Each side is drawn as it meets what is there: a run
 * of cable to another cable, a plug with its flange to a container or a terminal, nothing elsewhere. Sneak-using a
 * wrench (Nookworks', or any in #c:tools/wrench) on a side cuts it, as Nookworks' pipes are cut - the cable passes by the
 * chest there without joining it - and again joins it; a cable on the other side is cut with it.
 */
public class StorageCableBlock extends Block implements SimpleWaterloggedBlock {
    /** What a side of the cable meets. */
    public enum Side implements StringRepresentable {
        /** Nothing it joins. */
        NONE,
        /** Another cable: the run carries on. */
        CABLE,
        /** A container or a terminal: a plug, flanged against it. */
        PLUG,
        /** Cut with a wrench: joins nothing, whatever is set there, till it is joined again. */
        CUT;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public boolean joined() {
            return this == CABLE || this == PLUG;
        }
    }

    public static final Map<Direction, EnumProperty<Side>> SIDES = new EnumMap<>(Direction.class);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    static {
        for (Direction dir : Direction.values()) {
            SIDES.put(dir, EnumProperty.create(dir.getSerializedName(), Side.class));
        }
    }

    // the core a junction six pixels across, each run four, a plug's flange ten across and a pixel thick at the face - or,
    // drawn sunk past the face into a chest (plugSink), as many pixels out in the chest's block, its run lengthened to it
    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> ARM = new EnumMap<>(Direction.class);
    /** A plug toward each side, its flange and the run behind it: by how many pixels it is sunk, none to MOST_PLUG_SINK. */
    private static final List<Map<Direction, VoxelShape>> PLUGS = new ArrayList<>();

    static {
        for (Direction dir : Direction.values()) {
            ARM.put(dir, toward(dir, 6, 10, 0, 5));
        }
        for (int sink = 0; sink <= StorageCableBlock.MOST_PLUG_SINK; sink++) { // (declared with plugSink, below)
            Map<Direction, VoxelShape> plugs = new EnumMap<>(Direction.class);
            for (Direction dir : Direction.values()) {
                plugs.put(dir, Shapes.or(toward(dir, 6, 10, Math.min(0, 1.5 - sink), 5), toward(dir, 3, 13, -sink, 1.5 - sink)));
            }
            PLUGS.add(plugs);
        }
    }

    private final Function<BlockState, VoxelShape> shapes;

    public StorageCableBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(WATERLOGGED, false);
        for (EnumProperty<Side> side : SIDES.values()) {
            state = state.setValue(side, Side.NONE);
        }
        this.registerDefaultState(state);
        this.shapes = this.getShapeForEachState(StorageCableBlock::shapeOf, WATERLOGGED);
    }

    /** A box reaching from the face toward {@code dir}: {@code a..b} across, {@code near..far} pixels in from that face (below nought, out past it). */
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
        return shapeOf(state, dir -> 0);
    }

    /** The shape of {@code state} with the plug toward each side sunk {@code sink} pixels past the cable's face. */
    private static VoxelShape shapeOf(BlockState state, ToIntFunction<Direction> sink) {
        VoxelShape shape = CORE;
        for (Direction dir : Direction.values()) {
            Side side = state.getValue(SIDES.get(dir));
            if (side == Side.PLUG) {
                shape = Shapes.or(shape, PLUGS.get(sink.applyAsInt(dir)).get(dir));
            } else if (side.joined()) {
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

    /**
     * Its outline, and what a look at it hits: a plug drawn sunk into a chest ({@link #plugSink}) outlined where it is
     * drawn, out in the chest's block. What stops a body is the cable's own block ({@link #getCollisionShape}).
     */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int[] sinks = new int[Direction.values().length];
        boolean sunk = false;
        for (Direction dir : Direction.values()) {
            if (state.getValue(SIDES.get(dir)) == Side.PLUG) {
                sinks[dir.ordinal()] = plugSink(level, pos, dir);
                sunk |= sinks[dir.ordinal()] > 0;
            }
        }
        return sunk ? shapeOf(state, dir -> sinks[dir.ordinal()]) : this.shapes.apply(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.apply(state);
    }

    /** Whether the network passes from the cable or terminal {@code state} toward {@code dir}: a terminal every way. */
    public static boolean openTowards(BlockState state, Direction dir) {
        if (state.getBlock() instanceof StorageCableBlock) {
            return state.getValue(SIDES.get(dir)).joined();
        }
        return state.getBlock() instanceof StorageTerminalBlock;
    }

    /** The deepest a plug is drawn sunk past the cable's face: a chest's lid, two pixels under its block's top. */
    public static final int MOST_PLUG_SINK = 2;

    /**
     * How many pixels the plug on the cable's {@code side} is drawn sunk past the cable's face to meet the container there
     * (client.storage.StorageCablePlugModel): for a chest - vanilla's AbstractChestBlock, so the chests, trapped and
     * copper chests and the Ender Chest, and another mod's built on it - as far as its shape stands back from its block
     * there, at most {@link #MOST_PLUG_SINK} (its sides one pixel, its lid two, its bottom none); for anything else none,
     * its face taken to be its block's. Read on the client as the chunk is meshed, and for the cable's outline
     * ({@link #getShape}).
     */
    public static int plugSink(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        BlockState there = level.getBlockState(next);
        if (!(there.getBlock() instanceof AbstractChestBlock<?>)) {
            return 0;
        }
        VoxelShape shape = there.getShape(level, next);
        if (shape.isEmpty()) {
            return 0;
        }
        // its face toward the cable: its low bound on that axis when it stands on the cable's positive side, else its high
        double back = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.min(side.getAxis()) : 1 - shape.max(side.getAxis());
        return Math.clamp(Math.round(back * 16), 0, MOST_PLUG_SINK);
    }

    /** What the cable at {@code pos} meets on its {@code dir} side, unless that side is cut. */
    static Side sideFor(LevelReader level, BlockPos pos, Direction dir) {
        BlockPos next = pos.relative(dir);
        BlockState there = level.getBlockState(next);
        if (there.getBlock() instanceof StorageCableBlock) {
            return there.getValue(SIDES.get(dir.getOpposite())) == Side.CUT ? Side.NONE : Side.CABLE;
        }
        if (there.getBlock() instanceof StorageTerminalBlock) {
            return Side.PLUG;
        }
        // a reader of the network - a Stock Sensor set on it, a Monitor Controller beside it - plugged into as a terminal is
        if (there.getBlock() instanceof StorageReader reader && reader.readsFrom(there, dir.getOpposite())) {
            // one that draws its own socket (the Monitor Controller) taken in as a run, carried on by it to its box
            return reader.socketed(there) ? Side.CABLE : Side.PLUG;
        }
        if (level instanceof Level world && StorageNetwork.isStorage(world, next, there, dir.getOpposite())) {
            return Side.PLUG;
        }
        return Side.NONE;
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
        if (state.getValue(SIDES.get(dir)) == Side.CUT) {
            return state;
        }
        return state.setValue(SIDES.get(dir), sideFor(level, pos, dir));
    }

    /**
     * A side worked out again on a neighbour's change that sends no shape update: a container's block entity set after its
     * block (another mod's), or a chest becoming a large one beside it.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
            net.minecraft.world.level.redstone.@Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        BlockState now = state;
        for (Direction dir : Direction.values()) {
            if (now.getValue(SIDES.get(dir)) != Side.CUT) {
                now = now.setValue(SIDES.get(dir), sideFor(level, pos, dir));
            }
        }
        if (now != state) {
            level.setBlock(pos, now, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /**
     * Sneaking with a wrench, the side used is cut, or joined again: a click on a run means that run, on the core the face
     * clicked (so a cut side, which has no run, is found again), as on Nookworks' pipes - asked as they are (claims and
     * adventure mode, and of the cable it joins, which is switched with it), saying what it did in their words and sounds
     * and wearing the Wrench a point. It asked nothing, said nothing and wore nothing (r21 review, X08-3, D02-7, D13-7).
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || !player.isSecondaryUseActive()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        Direction side = PipeSides.sideFromHit(pos, hit.getLocation(), hit.getDirection());
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), stack)) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            BlockPos next = pos.relative(side);
            if (server.getBlockState(next).getBlock() instanceof StorageCableBlock && !Permission.mayPlace(server, next, side, player)) {
                return InteractionResult.FAIL;
            }
            boolean cutting = state.getValue(SIDES.get(side)) != Side.CUT;
            cut(level, pos, side, cutting);
            // the Wrench's own turn, low for a side cut and high for one joined, as on Nookworks' pipes (the sound check of 2026-11-14)
            level.playSound(null, pos, ModSounds.WRENCH_TURN.get(), SoundSource.BLOCKS, 0.6F, cutting ? 0.85F : 1.12F);
            player.sendOverlayMessage(Component.translatable(cutting ? "message.nookworks.wrench.side_off" : "message.nookworks.wrench.side_on",
                    Component.translatable("direction.nookworks." + side.getSerializedName())));
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    /** Cuts the cable at {@code pos} on its {@code dir} side, or joins it again, and a cable beside it there with it. */
    public static void cut(Level level, BlockPos pos, Direction dir, boolean cut) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof StorageCableBlock)) {
            return;
        }
        level.setBlock(pos, state.setValue(SIDES.get(dir), cut ? Side.CUT : sideFor(level, pos, dir)), Block.UPDATE_ALL);
        BlockPos next = pos.relative(dir);
        BlockState there = level.getBlockState(next);
        if (there.getBlock() instanceof StorageCableBlock) {
            level.setBlock(next, there.setValue(SIDES.get(dir.getOpposite()), cut ? Side.CUT : sideFor(level, next, dir.getOpposite())),
                    Block.UPDATE_ALL);
            // joined again, each side is worked out now the other is no longer cut
            if (!cut) {
                BlockState mine = level.getBlockState(pos);
                level.setBlock(pos, mine.setValue(SIDES.get(dir), sideFor(level, pos, dir)), Block.UPDATE_ALL);
            }
        }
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
